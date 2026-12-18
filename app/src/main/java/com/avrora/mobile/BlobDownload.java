package com.avrora.mobile;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import android.webkit.WebView;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.UUID;

final class BlobDownload {
    private static final long LIMIT=32L*1024*1024;
    private static final int CHUNK=96*1024;
    private final MainActivity a;
    private final DownloadManager manager;
    private final Runnable finished;
    private final Handler h=new Handler(Looper.getMainLooper());
    private WebView source;
    private String page,origin,url,name,mime,key;
    private MainActivity.Tab tab;
    private long navigation,total,offset;
    private File file;
    private FileOutputStream out;
    private ProgressDialog progress;
    private Dialog confirm;
    private boolean running;
    private int approvedRisk;
    private final Runnable timeout=()->fail("Время загрузки истекло.");
    BlobDownload(MainActivity a,DownloadManager manager,Runnable finished){this.a=a;this.manager=manager;this.finished=finished;}
    boolean busy(){return running||confirm!=null;}
    private boolean alive(){return !a.destroying&&!a.isFinishing()&&!a.isDestroyed();}
    private void toast(String text){if(alive())Toast.makeText(a,text,Toast.LENGTH_LONG).show();}
    private boolean samePage(){return alive()&&!a.stopped&&source!=null&&source==a.active&&tab==a.current&&tab!=null&&tab.web==source&&tab.navigationGeneration==navigation&&page.equals(source.getUrl())&&origin.equals(a.origin(page));}
    void offer(WebView w,String link,String filename,String type,long length,int risk){
        if(!alive()||w!=a.active||a.current==null)return;
        String p=w.getUrl(),o=a.origin(p);
        if(o.isEmpty()||!DownloadSecurity.validSource(p)||link.length()>2048||!link.startsWith("blob:"+o+"/")){
            a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);toast("Временная ссылка не принадлежит текущему защищённому сайту.");return;
        }
        try{java.net.URI inner=new java.net.URI(link.substring(5));if(!o.equals(a.origin(inner.toString()))||inner.getRawUserInfo()!=null)throw new IOException();}
        catch(Exception e){toast("Некорректная ссылка на файл.");return;}
        if(length>LIMIT){toast("Временные файлы поддерживаются до 32 МБ.");return;}
        source=w;page=p;origin=o;url=link;name=filename;mime=cleanMime(type);tab=a.current;navigation=tab.navigationGeneration;approvedRisk=risk;
        key="__avroraDownload"+UUID.randomUUID().toString().replace("-","");
        // Start retaining the offered Blob before waiting for user confirmation.
        // No file is written until the user accepts.
        String script="(function(){var k="+JSONObject.quote(key)+",u="+JSONObject.quote(url)+",o="+JSONObject.quote(origin)+";if(location.origin!==o)return false;var s={status:'waiting'};window[k]=s;function ready(b){if(!(b instanceof Blob)||b.size<1){s.status='empty';return;}if(b.size>"+LIMIT+"){s.status='large';return;}s.blob=b;s.size=b.size;s.mime=b.type;s.status='ready';}var kept=window.__avroraBlobCapture&&window.__avroraBlobCapture.take(u);if(kept){ready(kept);}else{fetch(u).then(function(r){if(!r.ok)throw Error();return r.blob();}).then(ready).catch(function(){s.status='unavailable';});}return true;})()";
        try{source.evaluateJavascript(script,null);}catch(RuntimeException e){fail("Не удалось прочитать временную ссылку.");return;}
        confirm=DownloadConfirm.create(a,name,ExternalAppLink.warningHost(p),length,true,risk,this::start);
        if(risk>0)a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_WARNING);
        confirm.setOnDismissListener(x->{confirm=null;if(!running)cleanup();});DownloadConfirm.show(a,confirm);
    }
    private String cleanMime(String type){return type!=null&&type.matches("[a-zA-Z0-9!#$&^_.+-]+/[a-zA-Z0-9!#$&^_.+-]+")?type:"application/octet-stream";}
    private void start(){
        if(!samePage()){fail("Страница изменилась. Выберите файл заново.");return;}
        running=true;total=offset=0;
        try{
            File dir=a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if(dir==null)throw new IOException();
            if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
            file=File.createTempFile("avrora-", ".part",dir);out=new FileOutputStream(file);
            progress=new ProgressDialog(a,a.dialogTheme());progress.setTitle("Загрузка файла");progress.setMessage(name);progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);progress.setIndeterminate(true);
            progress.setButton(DialogInterface.BUTTON_NEGATIVE,"Отмена",(x,y)->close());progress.setOnCancelListener(x->close());progress.setCanceledOnTouchOutside(false);progress.show();
            h.postDelayed(timeout,120000);
            poll();
        }catch(Exception e){fail("Не удалось подготовить загрузку.");}
    }
    private void poll(){
        if(!running)return;if(!samePage()){fail("Страница изменилась. Загрузка остановлена.");return;}
        source.evaluateJavascript("(function(){var s=window["+JSONObject.quote(key)+"];return s?{status:s.status,size:s.size||0,mime:s.mime||''}:null;})()",res->{
            if(!running)return;if(!samePage()){fail("Страница изменилась.");return;}
            try{
                JSONObject o=new JSONObject(res);String status=o.getString("status");
                if("waiting".equals(status)){h.postDelayed(this::poll,100);return;}
                if("large".equals(status)){fail("Размер временного файла превышает 32 МБ.");return;}
                if("empty".equals(status)){fail("Сайт предоставил пустой файл.");return;}
                if("unavailable".equals(status)){fail("Временная ссылка уже недоступна. Обновите страницу и повторите скачивание.");return;}
                if(!"ready".equals(status))throw new IOException();
                total=o.getLong("size");if(total<=0||total>LIMIT)throw new IOException();
                String actualMime=cleanMime(o.optString("mime"));
                if(DownloadSecurity.risk(url,name,null,actualMime)>approvedRisk){a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);fail("Тип временного файла изменился на потенциально опасный. Загрузка отменена.");return;}
                if("application/octet-stream".equals(mime))mime=actualMime;
                if(progress!=null)progress.setIndeterminate(false);requestChunk();
            }catch(Exception ex){fail("Не удалось прочитать данные временного файла.");}
        });
    }
    private void requestChunk(){
        if(!running)return;if(!samePage()){fail("Страница изменилась.");return;}
        long end=Math.min(total,offset+CHUNK);
        String js="(function(){var s=window["+JSONObject.quote(key)+"];if(!s||!s.blob)return false;s.chunk=null;s.chunkError=false;var r=new FileReader();r.onload=function(){s.chunk=String(r.result).split(',')[1];};r.onerror=function(){s.chunkError=true;};r.readAsDataURL(s.blob.slice("+offset+","+end+"));return true;})()";
        source.evaluateJavascript(js,res->{if(!running)return;if(!"true".equals(res)){fail("Файл больше недоступен.");return;}readChunk((int)(end-offset));});
    }
    private void readChunk(int expected){
        if(!running)return;if(!samePage()){fail("Страница изменилась.");return;}
        source.evaluateJavascript("(function(){var s=window["+JSONObject.quote(key)+"];return s?{error:!!s.chunkError,data:s.chunk}:null;})()",res->{
            if(!running)return;if(!samePage()){fail("Страница изменилась.");return;}
            try{
                if(res==null||res.length()>CHUNK*2+1024)throw new IOException();
                JSONObject o=new JSONObject(res);if(o.optBoolean("error"))throw new IOException();
                if(o.isNull("data")){h.postDelayed(()->readChunk(expected),40);return;}
                byte[] bytes=Base64.decode(o.getString("data"),Base64.DEFAULT);if(bytes.length!=expected||offset+bytes.length>total)throw new IOException();
                if(offset==0&&DownloadSecurity.contentRisk(bytes)>approvedRisk){
                    a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);fail("Формат временного файла опаснее заявленного. Загрузка отменена.");return;
                }
                out.write(bytes);offset+=bytes.length;if(progress!=null)progress.setProgress((int)(offset*100/total));
                if(offset==total)complete();else requestChunk();
            }catch(Exception e){fail("Не удалось сохранить данные файла.");}
        });
    }
    private void complete(){
        File target=null;
        try{
            out.close();out=null;
            int dot=name.lastIndexOf('.');String suffix="-"+UUID.randomUUID().toString().substring(0,8);
            String unique=dot>0?name.substring(0,dot)+suffix+name.substring(dot):name+suffix;
            target=new File(file.getParentFile(),unique);if(!file.renameTo(target))throw new IOException();file=null;
            long id=manager.addCompletedDownload(name,"AVRORA · Файл страницы",false,mime,target.getAbsolutePath(),total,true);
            if(id<0)throw new IOException();target=null;cleanup();toast("Файл скачан");finished.run();
        }catch(Exception e){if(target!=null)target.delete();fail("Не удалось зарегистрировать скачанный файл.");}
    }
    private void fail(String text){cleanup();toast(text);}
    private void cleanup(){
        running=false;h.removeCallbacksAndMessages(null);
        if(samePage()&&key!=null){try{source.evaluateJavascript("delete window["+JSONObject.quote(key)+"]",null);}catch(RuntimeException ignored){}}
        if(out!=null){try{out.close();}catch(IOException ignored){}out=null;}
        if(file!=null){file.delete();file=null;}
        if(progress!=null){progress.dismiss();progress=null;}
        source=null;tab=null;key=null;
    }
    void close(){if(confirm!=null){confirm.dismiss();confirm=null;}cleanup();}
}
