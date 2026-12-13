package com.avrora.mobile;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;

final class AvroraUpdater {
    static final int INSTALL_PERMISSION=705;
    static final String REPO="valerivanach03-hub/Avrora-mobile";
    static final String CERT="90edea0cb6067e8e527d40dd5c4969c6ec2810c0bb57bb4a2de632dd6612ab29";
    static final long LIMIT=64L*1024*1024, INTERVAL=6L*60*60*1000;
    final MainActivity a;
    boolean busy, prompt;
    AvroraUpdater(MainActivity activity){a=activity;}
    File apk(){return new File(a.getCacheDir(),"avrora-update.apk");}
    boolean visible(){return !a.isFinishing()&&!a.isDestroyed()&&!a.stopped;}
    void toast(String message){if(visible())Toast.makeText(a,message,Toast.LENGTH_LONG).show();}
    long installedCode() throws Exception {return code(a.getPackageManager().getPackageInfo(a.getPackageName(),0));}
    static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    String installedName(){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){return "";}}
    void settings(){
        Dialog d=new Dialog(a);LinearLayout l=a.sheet(d,"Обновление AVRORA");
        l.addView(a.label("Установлена версия "+installedName(),16,a.fg));
        Switch auto=new Switch(a);auto.setText("Автоматически проверять обновления");auto.setTextColor(a.fg);auto.setChecked(a.prefs.getBoolean("auto_update",true));
        auto.setOnCheckedChangeListener((v,on)->a.prefs.edit().putBoolean("auto_update",on).apply());l.addView(auto);
        a.action(l,"Проверить обновления",()->{d.dismiss();check(true);});
        if(apk().isFile())a.action(l,"Установить скачанное обновление",()->{d.dismiss();install();});
        a.action(l,"Закрыть",d::dismiss);d.show();d.getWindow().setLayout(-1,-2);
    }
    void autoCheck(){if(!a.prefs.getBoolean("auto_update",true))return;long last=a.prefs.getLong("update_checked",0),now=System.currentTimeMillis();if(now>=last&&now-last<INTERVAL)return;check(false);}
    static final class Release {long code,size;String name,url,digest;}
    void check(boolean manual){
        if(busy||prompt){if(manual)toast("Проверка уже выполняется");return;}
        busy=true;if(manual)toast("Проверяем обновления…");
        new Thread(()->{
            Release release=null;String error=null;
            try{release=findRelease();a.prefs.edit().putLong("update_checked",System.currentTimeMillis()).apply();}
            catch(Exception e){error="Не удалось проверить обновления. Попробуйте позже.";}
            final Release r=release;final String err=error;
            a.runOnUiThread(()->{busy=false;if(!visible())return;if(err!=null){if(manual)toast(err);return;}if(r==null){if(manual)toast("Установлена актуальная версия");return;}offer(r);});
        },"avrora-update-check").start();
    }
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
    static boolean allowed(URL u){String h=u.getHost();return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("api.github.com")||h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com"));}
    static HttpURLConnection connect(String address,boolean json) throws Exception {
        URL u=new URL(address);
        for(int i=0;i<6;i++){
            if(!allowed(u))throw new IOException("Untrusted update host");
            HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","Avrora-Mobile-Updater");if(json)c.setRequestProperty("Accept","application/vnd.github+json");
            int status=c.getResponseCode();
            if(status>=300&&status<400){String next=c.getHeaderField("Location");c.disconnect();if(next==null)throw new IOException("Redirect");u=new URL(u,next);continue;}
            if(status!=200){c.disconnect();throw new IOException("HTTP "+status);}return c;
        }
        throw new IOException("Too many redirects");
    }
    Release findRelease() throws Exception {
        HttpURLConnection c=connect("https://api.github.com/repos/"+REPO+"/releases/latest",true);
        String raw;
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new IOException("Metadata too large");out.write(b,0,n);}raw=out.toString("UTF-8");}finally{c.disconnect();}
        JSONObject root=new JSONObject(raw);if(root.optBoolean("draft")||root.optBoolean("prerelease"))return null;
        String tag=root.optString("tag_name");if(!tag.matches("build-[0-9]{1,9}"))throw new IOException("Invalid release tag");
        long next=1000+Long.parseLong(tag.substring(6));if(next<=installedCode())return null;
        JSONArray assets=root.getJSONArray("assets");
        for(int i=0;i<assets.length();i++){JSONObject item=assets.getJSONObject(i);String name=item.optString("name");if(!name.matches("Avrora-Mobile-[0-9]+\\.[0-9]+\\.[0-9]+\\.apk"))continue;
            String url=item.optString("browser_download_url"),expected="https://github.com/"+REPO+"/releases/download/"+tag+"/"+name;if(!url.equals(expected))continue;
            long size=item.optLong("size");String digest=item.optString("digest","");if(size<=0||size>LIMIT||!digest.matches("sha256:[a-fA-F0-9]{64}"))throw new IOException("Invalid asset metadata");
            Release r=new Release();r.code=next;r.size=size;r.name=name.substring("Avrora-Mobile-".length(),name.length()-4);r.url=url;r.digest=digest.substring(7).toLowerCase(Locale.US);return r;}
        throw new IOException("Missing APK");
    }
    void offer(Release r){prompt=true;AlertDialog d=new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Доступно обновление "+r.name).setMessage("AVRORA · сборка "+r.code+"\nНастройки, вкладки и обои сохранятся.").setPositiveButton("Скачать и установить",(x,y)->download(r)).setNegativeButton("Позже",null).create();d.setOnDismissListener(x->prompt=false);d.show();}
    void download(Release r){
        if(busy)return;busy=true;toast("Скачиваем обновление…");
        new Thread(()->{
            File part=new File(a.getCacheDir(),"avrora-update.part.apk");boolean ok=false;try{
                HttpURLConnection c=connect(r.url,false);MessageDigest hash=MessageDigest.getInstance("SHA-256");long size=0;
                try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){size+=n;if(size>r.size||size>LIMIT)throw new IOException("APK too large");hash.update(b,0,n);out.write(b,0,n);}out.getFD().sync();}finally{c.disconnect();}
                if(size!=r.size||!hex(hash.digest()).equals(r.digest))throw new IOException("APK checksum mismatch");
                verify(part,r.code);
                if(!part.renameTo(apk()))throw new IOException("Cannot save APK");ok=true;
            }catch(Exception e){part.delete();}
            final boolean done=ok;a.runOnUiThread(()->{busy=false;if(!visible())return;if(done)install();else toast("Обновление не прошло загрузку или проверку безопасности.");});
        },"avrora-update-download").start();
    }
    void verify(File file,long expected) throws Exception {
        if(!file.isFile()||file.length()<=0||file.length()>LIMIT)throw new IOException("Missing APK");
        PackageManager pm=a.getPackageManager();int flag=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flag),installed=pm.getPackageInfo(a.getPackageName(),flag);
        if(candidate==null||!a.getPackageName().equals(candidate.packageName)||code(candidate)<=code(installed)||(expected>0&&code(candidate)!=expected))throw new SecurityException("Wrong application or version");
        Signature[] next=Build.VERSION.SDK_INT>=28?candidate.signingInfo.getApkContentsSigners():candidate.signatures;
        Signature[] old=Build.VERSION.SDK_INT>=28?installed.signingInfo.getApkContentsSigners():installed.signatures;
        if(next==null||old==null||next.length!=1||old.length!=1||!next[0].equals(old[0])||!CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(next[0].toByteArray()))))throw new SecurityException("Wrong signing certificate");
    }
    void install(){
        if(busy)return;busy=true;
        new Thread(()->{boolean valid=false;try{verify(apk(),0);valid=true;}catch(Exception e){apk().delete();}final boolean ok=valid;
            a.runOnUiThread(()->{busy=false;if(!visible())return;if(!ok){toast("Файл обновления недействителен или уже установлен.");return;}
                try{if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
                    new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Разрешение на обновление").setMessage("Разрешите установку приложений из AVRORA. Затем вернитесь в браузер и подтвердите обновление.").setPositiveButton("Настройки",(x,y)->{try{a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),INSTALL_PERMISSION);}catch(Exception e){toast("Откройте разрешение установки в настройках Android.");}}).setNegativeButton("Позже",null).show();return;}
                    a.saveSession();Uri uri=Uri.parse("content://"+a.getPackageName()+".updates/update.apk");Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("APK",uri));a.startActivity(i);
                }catch(Exception e){toast("Не удалось открыть установщик Android.");}
            });
        },"avrora-update-verify").start();
    }
    void permissionReturned(){if(Build.VERSION.SDK_INT<26||a.getPackageManager().canRequestPackageInstalls())a.getWindow().getDecorView().post(()->install());else toast("Установка не разрешена. Обновление можно повторить в настройках.");}
}
