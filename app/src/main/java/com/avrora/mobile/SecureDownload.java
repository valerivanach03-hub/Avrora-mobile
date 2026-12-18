package com.avrora.mobile;

import android.app.DownloadManager;
import android.app.ProgressDialog;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.URL;
import java.util.UUID;

/** Foreground-only checked transport for downloads classified as higher risk. */
final class SecureDownload {
    private static final long LIMIT=512L*1024*1024;
    private final MainActivity a;
    private final DownloadManager manager;
    private final Runnable finished;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean cancelled;
    private volatile HttpsURLConnection connection;
    private ProgressDialog progress;
    private boolean busy;
    SecureDownload(MainActivity activity,DownloadManager manager,Runnable finished){
        a=activity;this.manager=manager;this.finished=finished;
    }
    boolean busy(){return busy;}
    void start(String url,String agent,String name,int approvedRisk){
        if(busy||a.stopped||a.destroying||!DownloadSecurity.validSource(url))return;
        busy=true;cancelled=false;
        progress=new ProgressDialog(a,a.dialogTheme());
        progress.setTitle("Защищённая загрузка");progress.setMessage(name);
        progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);
        progress.setIndeterminate(true);progress.setCanceledOnTouchOutside(false);
        progress.setButton(android.content.DialogInterface.BUTTON_NEGATIVE,"Отмена",(d,w)->cancel());
        progress.setOnCancelListener(d->cancel());progress.show();
        new Thread(()->transfer(url,agent,name,approvedRisk),"avrora-secure-download").start();
    }
    void cancel(){
        cancelled=true;
        HttpsURLConnection active=connection;
        if(active!=null)new Thread(()->{try{active.disconnect();}catch(RuntimeException ignored){}},"avrora-secure-cancel").start();
    }
    void close(){cancel();if(progress!=null){progress.dismiss();progress=null;}}
    private void check()throws IOException{if(cancelled)throw new IOException("Загрузка отменена.");}
    private void transfer(String original,String agent,String name,int approvedRisk){
        File partial=null;String type=null;long size=0;
        String error="Не удалось безопасно скачать файл.";
        try{
            String url=original;
            for(int hops=0;;hops++){
                check();
                if(!DownloadSecurity.validSource(url)){a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);throw new IOException("Подозрительный источник.");}
                HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();connection=c;
                check();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);
                c.setUseCaches(false);c.setRequestProperty("Accept-Encoding","identity");
                if(agent!=null&&agent.length()<1024&&!agent.contains("\r")&&!agent.contains("\n"))c.setRequestProperty("User-Agent",agent);
                int status=c.getResponseCode();
                if(status==301||status==302||status==303||status==307||status==308){
                    String next=DownloadSecurity.checkedRedirectTarget(url,c.getHeaderField("Location"),hops,approvedRisk);
                    c.disconnect();connection=null;
                    if(next==null){a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);error="Небезопасное перенаправление, превышен лимит переходов или изменился тип файла.";throw new IOException();}
                    url=next;continue;
                }
                if(status!=200)throw new IOException();
                type=c.getContentType();String disposition=c.getHeaderField("Content-Disposition");
                if(DownloadSecurity.risk(url,name,disposition,type)>approvedRisk){
                    a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);error="Сервер изменил тип файла на более опасный.";throw new IOException();
                }
                String encoding=c.getContentEncoding();
                if(encoding!=null&&!"identity".equalsIgnoreCase(encoding))throw new IOException();
                // getContentLengthLong is not available on every supported Android release.
                long length=-1L;
                String declaredLength=c.getHeaderField("Content-Length");
                if(declaredLength!=null){
                    length=Long.parseLong(declaredLength.trim());
                    if(length<0)throw new IOException();
                }
                if(length>LIMIT){error="Защищённая загрузка поддерживает файлы до 512 МБ.";throw new IOException();}
                File dir=a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if(dir==null||(!dir.isDirectory()&&!dir.mkdirs()))throw new IOException();
                partial=File.createTempFile("avrora-secure-",".part",dir);
                long lastUpdate=0;
                try(InputStream in=new BufferedInputStream(c.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(partial))){
                    byte[] prefix=DownloadSecurity.readPrefix(in);
                    if(DownloadSecurity.contentRisk(prefix)>approvedRisk){
                        a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);error="Формат данных опаснее заявленного. Загрузка остановлена.";throw new IOException();
                    }
                    out.write(prefix);size=prefix.length;
                    byte[] buffer=new byte[65536];int n;
                    while((n=in.read(buffer))!=-1){
                        check();if(size+n>LIMIT){error="Превышен лимит защищённой загрузки: 512 МБ.";throw new IOException();}
                        out.write(buffer,0,n);size+=n;
                        long now=android.os.SystemClock.elapsedRealtime();
                        if(length>0&&now-lastUpdate>=250L){lastUpdate=now;int pct=(int)Math.min(100,size*100/length);ui.post(()->{if(progress!=null){progress.setIndeterminate(false);progress.setProgress(pct);}});}
                    }
                }
                if(size<=0||(length>=0&&size!=length))throw new IOException();
                c.disconnect();connection=null;break;
            }
            check();
            final File ready=partial;final long bytes=size;
            final String mime=type==null||!type.split(";",2)[0].trim().matches("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+")?"application/octet-stream":type.split(";",2)[0].trim();
            ui.post(()->complete(ready,name,mime,bytes));partial=null;
        }catch(Exception ignored){
            final String message=cancelled?"Загрузка отменена.":error;
            ui.post(()->{end();if(!a.destroying&&!a.isFinishing()&&!a.isDestroyed())Toast.makeText(a,message,Toast.LENGTH_LONG).show();});
        }finally{
            HttpsURLConnection c=connection;if(c!=null)c.disconnect();connection=null;
            if(partial!=null)partial.delete();
        }
    }
    private void complete(File partial,String name,String mime,long bytes){
        File target=null;
        try{
            if(cancelled||a.stopped||a.destroying||a.isFinishing()||a.isDestroyed())return;
            int dot=name.lastIndexOf('.');String suffix="-"+UUID.randomUUID().toString().substring(0,8);
            String unique=dot>0?name.substring(0,dot)+suffix+name.substring(dot):name+suffix;
            target=new File(partial.getParentFile(),unique);
            if(!partial.renameTo(target))throw new IOException();
            if(manager.addCompletedDownload(name,"AVRORA · Защищённая загрузка",false,mime,target.getAbsolutePath(),bytes,true)<0)throw new IOException();
            target=null;end();finished.run();
        }catch(Exception ignored){
            if(target!=null)target.delete();
            if(!a.destroying&&!a.isFinishing())Toast.makeText(a,"Не удалось зарегистрировать файл.",Toast.LENGTH_LONG).show();
        }finally{partial.delete();end();}
    }
    private void end(){busy=false;if(progress!=null){progress.dismiss();progress=null;}}
}
