package com.avrora.mobile;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import android.view.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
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
    boolean busy, prompt, closed;
    private int startupRetries;
    private final Handler retryHandler=new Handler(Looper.getMainLooper());
    private final Runnable retryStartup=()->{if(!closed&&visible())autoCheck();};
    Dialog updateDialog;
    TextView downloadStatus,downloadAmount;
    ProgressBar downloadBar;
    AvroraUpdater(MainActivity activity){a=activity;}
    File apk(){return new File(a.getCacheDir(),"avrora-update.apk");}
    boolean visible(){return !a.isFinishing()&&!a.isDestroyed()&&!a.stopped;}
    void toast(String message){if(visible())Toast.makeText(a,message,Toast.LENGTH_LONG).show();}
    long installedCode() throws Exception {return code(a.getPackageManager().getPackageInfo(a.getPackageName(),0));}
    static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    String installedName(){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){return "";}}
    // Local authenticity signal only: no tracking, licensing server or device restrictions.
    static boolean officialInstallation(Context context){
        try {
            int flag=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
            PackageInfo p=context.getPackageManager().getPackageInfo(context.getPackageName(),flag);
            return "com.avrora.mobile".equals(p.packageName)&&officialSigner(p);
        } catch(Exception e){return false;}
    }
    private static Signature[] signers(PackageInfo p){
        if(p==null)return null;
        return Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;
    }
    private static boolean officialSigner(PackageInfo p) throws Exception {
        Signature[] signatures=signers(p);
        return signatures!=null&&signatures.length==1&&CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray())));
    }
    static void warnIfUnofficial(MainActivity activity){
        if(!officialInstallation(activity)){
            Toast.makeText(activity,"Подпись Avrora не подтверждена. Используйте официальный APK.",Toast.LENGTH_LONG).show();
        }
    }
    void settings(){
        Dialog d=new Dialog(a);LinearLayout l=a.sheet(d,"Обновление AVRORA",a::settings);
        long currentCode=0;try{currentCode=installedCode();}catch(Exception ignored){}l.addView(versionBlock("Установлена версия",installedName(),"Сборка "+currentCode,false),new LinearLayout.LayoutParams(-1,-2));gap(l,10);
        boolean official=officialInstallation(a);
        l.addView(a.label(official?"Подпись официальной сборки подтверждена":"Внимание: подпись сборки не подтверждена. Обновления из неё заблокированы.",13,official?a.teal:a.fg));gap(l,10);
        Switch auto=new Switch(a);auto.setText("Автоматически проверять обновления");auto.setTextColor(a.fg);auto.setChecked(a.prefs.getBoolean("auto_update",true));
        auto.setOnCheckedChangeListener((v,on)->{a.prefs.edit().putBoolean("auto_update",on).apply();if(!on)retryHandler.removeCallbacks(retryStartup);});l.addView(auto);
        a.action(l,"Что нового в установленной версии",()->{d.dismiss();showInstalledNotes();});
        a.action(l,"История обновлений",()->{d.dismiss();showReleaseHistory();});
        a.action(l,"Проверить обновления",()->{d.dismiss();check(true);});
        a.action(l,"Закрыть",d::dismiss);d.show();d.getWindow().setLayout(-1,-2);
    }
    // A clean install or a different installed build must never inherit the six-hour cooldown.
    boolean startupCheckRequired(){
        try{return a.prefs.getLong("update_checked_build",-1L)!=installedCode();}catch(Exception e){return true;}
    }
    void suspendRetries(){retryHandler.removeCallbacks(retryStartup);}
    void autoCheck(){
        if(closed||!visible()||!a.prefs.getBoolean("auto_update",true))return;
        long last=a.prefs.getLong("update_checked",0),now=System.currentTimeMillis();
        if(!startupCheckRequired()&&last>0&&now>=last&&now-last<INTERVAL)return;
        check(false);
    }
    static final class Release {long code,size;String name,url,digest,notes;}
    void check(boolean manual){
        if(closed)return;
        if(!officialInstallation(a)){if(manual)toast("Подпись установленной сборки не подтверждена. Используйте официальный APK.");return;}
        if(busy||prompt){if(manual)toast("Проверка уже выполняется");return;}
        retryHandler.removeCallbacks(retryStartup);
        busy=true;if(manual)toast("Проверяем обновления…");
        new Thread(()->{
            Release release=null;String error=null;long build=-1L;
            try{build=installedCode();release=findRelease();}
            catch(Exception e){error="Не удалось проверить обновления. Попробуйте позже.";}
            final Release r=release;final String err=error;final long checkedBuild=build;
            a.runOnUiThread(()->{
                busy=false;if(closed)return;
                // A successful no-update result remains useful if the app was minimized.
                // Do not cache an available update until its offer can be presented.
                if(!visible()){
                    if(err==null&&r==null){startupRetries=0;a.prefs.edit().putLong("update_checked",System.currentTimeMillis()).putLong("update_checked_build",checkedBuild).apply();}
                    return;
                }
                if(err!=null){
                    if(manual)toast(err);
                    if(a.prefs.getBoolean("auto_update",true)&&startupCheckRequired()&&startupRetries<2){startupRetries++;retryHandler.postDelayed(retryStartup,15000L);}
                    return;
                }
                startupRetries=0;
                a.prefs.edit().putLong("update_checked",System.currentTimeMillis()).putLong("update_checked_build",checkedBuild).apply();
                if(r==null){if(manual)toast("Установлена актуальная версия");return;}
                offer(r);
            });
        },"avrora-update-check").start();
    }
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
    static boolean allowed(URL u){String h=u.getHost();return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("api.github.com")||h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com"));}
    static HttpURLConnection connect(String address,boolean json) throws Exception {
        URL u=new URL(address);
        for(int i=0;i<6;i++){
            if(!allowed(u))throw new IOException("Untrusted update host");
            HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","Avrora-Mobile-Updater");if(json){c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("Accept","application/vnd.github+json");}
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
            Release r=new Release();r.code=next;r.size=size;r.name=name.substring("Avrora-Mobile-".length(),name.length()-4);r.url=url;r.digest=digest.substring(7).toLowerCase(Locale.US);r.notes=ReleaseNotes.plain(root.isNull("body")?"":root.optString("body",""));return r;}
        throw new IOException("Missing APK");
    }
    String sizeText(long bytes){return bytes>=1048576?String.format(Locale.getDefault(),"%.1f МБ",bytes/1048576.0):String.format(Locale.getDefault(),"%d КБ",Math.max(1,Math.round(bytes/1024.0)));}
    GradientDrawable surface(int color,int radius,int stroke){GradientDrawable d=a.rounded(color,radius);if(stroke!=0)d.setStroke(a.dp(1),stroke);return d;}
    TextView centered(String value,int sp,int color){TextView t=a.label(value,sp,color);t.setGravity(Gravity.CENTER);return t;}
    void gap(LinearLayout l,int n){l.addView(new View(a),new LinearLayout.LayoutParams(1,a.dp(n)));}
    Button updateButton(String value,boolean primary,Runnable run){Button button=a.button(value,run);button.setTextSize(15);button.setTextColor(primary?0xff081819:a.accentText());button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3355d6d5),surface(primary?a.teal:(a.amoled()?0x30101c20:0x301b3036),14,primary?0:(a.amoled()?0x60303e42:0x60455d64)),null));return button;}
    LinearLayout panel(Dialog d,String heading){
        LinearLayout l=new LinearLayout(a);l.setOrientation(1);l.setGravity(Gravity.CENTER_HORIZONTAL);l.setPadding(a.dp(20),a.dp(20),a.dp(20),a.dp(16));
        l.setBackground(surface(a.amoled()?0xf2060a0c:0xf214212b,28,0x8055d6d5));
        l.addView(centered("A V R O R A  ·  U P D A T E",11,a.teal),new LinearLayout.LayoutParams(-1,-2));gap(l,14);
        FrameLayout emblem=new FrameLayout(a);emblem.setBackground(surface(a.amoled()?0xff0c2325:0xff123334,36,0x9955d6d5));ImageView icon=new ImageView(a);icon.setImageResource(R.drawable.logo);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);emblem.addView(icon,new FrameLayout.LayoutParams(a.dp(46),a.dp(46),Gravity.CENTER));l.addView(emblem,new LinearLayout.LayoutParams(a.dp(72),a.dp(72)));gap(l,12);
        TextView title=centered(heading,21,a.fg);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);l.addView(title,new LinearLayout.LayoutParams(-1,-2));gap(l,14);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.addView(l,new ScrollView.LayoutParams(-1,-2));d.setContentView(scroll);return l;
    }
    void showPanel(Dialog d){updateDialog=d;d.setOnDismissListener(x->{if(updateDialog==d){updateDialog=null;downloadStatus=null;downloadAmount=null;downloadBar=null;}prompt=false;});d.show();Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.40f);int width=Math.min(a.dp(390),a.getResources().getDisplayMetrics().widthPixels-a.dp(32));w.setLayout(width,-2);w.setGravity(Gravity.CENTER);}}
    void dismissPanel(){Dialog d=updateDialog;if(d!=null)d.dismiss();}
    void close(){closed=true;retryHandler.removeCallbacks(retryStartup);dismissPanel();}
    LinearLayout versionBlock(String caption,String version,String build,boolean next){
        LinearLayout block=new LinearLayout(a);block.setOrientation(1);block.setGravity(Gravity.CENTER);block.setPadding(a.dp(6),a.dp(10),a.dp(6),a.dp(10));block.setBackground(surface(next?(a.amoled()?0xff10282a:0xff183c40):a.bg,14,next?0x8055d6d5:a.line));
        block.addView(centered(caption,11,a.muted));gap(block,4);TextView value=centered(version,19,next?a.teal:a.fg);value.setTypeface(Typeface.DEFAULT,Typeface.BOLD);block.addView(value);gap(block,3);block.addView(centered(build,11,a.muted));return block;
    }
    private String installedNotes(){
        try(InputStream in=a.getAssets().open("release_notes.txt");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[2048];int n;while((n=in.read(buf))!=-1){if(out.size()+n>32768)return "";out.write(buf,0,n);}
            return ReleaseNotes.plain(out.toString("UTF-8"));
        }catch(IOException e){return "";}
    }
    private JSONArray releaseHistory(){
        try(InputStream in=a.getAssets().open("release_history.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)return new JSONArray();out.write(buf,0,n);}
            return new JSONArray(out.toString("UTF-8"));
        }catch(IOException|JSONException e){return new JSONArray();}
    }
    private void showReleaseHistory(){
        if(!visible())return;
        Dialog d=new Dialog(a);LinearLayout l=a.sheet(d,"История обновлений",this::settings);
        TextView intro=a.label("Все версии AVRORA · от новых к ранним. Архив доступен без интернета.",13,a.muted);
        l.addView(intro);gap(l,12);
        JSONArray history=releaseHistory();
        if(history.length()==0){
            l.addView(a.label("Архив версий недоступен.",14,a.muted));
            a.action(l,"Описание установленной версии",()->{d.dismiss();showInstalledNotes();});
        }
        String installed=installedName();
        for(int i=history.length()-1;i>=0;i--){
            JSONObject item=history.optJSONObject(i);if(item==null)continue;
            String version=item.optString("version"),title=ReleaseNotes.plain(item.optString("title")),notes=ReleaseNotes.plain(item.optString("notes")),kind=item.optString("kind");
            if(!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")||title.isEmpty()||notes.isEmpty())continue;
            boolean current=version.equals(installed);
            LinearLayout block=new LinearLayout(a);block.setOrientation(1);block.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(10));
            block.setBackground(surface(a.bg,14,current?a.teal:a.line));
            TextView label=a.label(version+" · "+title,16,current?a.teal:a.fg);label.setTypeface(Typeface.DEFAULT,Typeface.BOLD);block.addView(label);
            String status=current?"Установлена":("candidate".equals(kind)?"Этап разработки · включён в следующую версию":"Описание изменений");
            block.addView(a.label(status+"  ›",12,a.muted));
            block.setContentDescription("Версия "+version);block.setFocusable(true);
            block.setOnClickListener(v->{d.dismiss();showHistoryDetails(version,title,notes,kind);});
            l.addView(block,new LinearLayout.LayoutParams(-1,-2));gap(l,8);
        }
        a.action(l,"Готово",d::dismiss);d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
    }
    private void showHistoryDetails(String version,String title,String notes,String kind){
        if(!visible())return;
        Dialog d=new Dialog(a);LinearLayout l=a.sheet(d,"Версия "+version,this::showReleaseHistory);
        l.addView(a.label(title,18,a.teal));gap(l,10);
        if("reconstructed".equals(kind)){
            l.addView(a.label("Краткое описание восстановлено по истории изменений проекта.",12,a.muted));gap(l,8);
        }
        notesBlock(l,notes);
        a.action(l,"К истории обновлений",()->{d.dismiss();showReleaseHistory();});
        d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
    }
    private void notesBlock(LinearLayout l,String notes){
        LinearLayout block=new LinearLayout(a);block.setOrientation(1);block.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));
        block.setBackground(surface(a.bg,14,a.line));
        TextView heading=a.label("Что нового",16,a.teal);heading.setTypeface(Typeface.DEFAULT,Typeface.BOLD);block.addView(heading);
        gap(block,8);
        String description=ReleaseNotes.description(notes);
        TextView body=a.label(description.isEmpty()?"Описание для этой версии не опубликовано.":description,14,a.fg);
        body.setAutoLinkMask(0);body.setLinksClickable(false);body.setLineSpacing(a.dp(3),1f);block.addView(body,new LinearLayout.LayoutParams(-1,-2));
        l.addView(block,new LinearLayout.LayoutParams(-1,-2));gap(l,14);
    }
    private void showInstalledNotes(){
        if(!visible()||busy||prompt)return;
        prompt=true;Dialog d=new Dialog(a);LinearLayout l=panel(d,"Что нового в AVRORA");
        l.addView(centered("Версия "+installedName(),15,a.teal));gap(l,12);
        notesBlock(l,installedNotes());
        l.addView(updateButton("Готово",true,d::dismiss),new LinearLayout.LayoutParams(-1,a.dp(48)));showPanel(d);
    }
    void offer(Release r){
        if(!visible()||busy||prompt)return;prompt=true;Dialog d=new Dialog(a);LinearLayout l=panel(d,"Доступно обновление");
        long oldCode=0;try{oldCode=installedCode();}catch(Exception ignored){}
        LinearLayout versions=a.row();versions.setBackgroundColor(Color.TRANSPARENT);versions.setGravity(Gravity.CENTER_VERTICAL);
        versions.addView(versionBlock("Текущая",installedName(),"Сборка "+oldCode,false),new LinearLayout.LayoutParams(0,-2,1));
        versions.addView(centered("→",22,a.teal),new LinearLayout.LayoutParams(a.dp(32),-2));
        versions.addView(versionBlock("Новая",r.name,"Сборка "+r.code,true),new LinearLayout.LayoutParams(0,-2,1));l.addView(versions,new LinearLayout.LayoutParams(-1,-2));gap(l,14);
        l.addView(centered("Размер обновления · "+sizeText(r.size),13,a.muted));gap(l,12);
        notesBlock(l,r.notes);
        l.addView(centered("Настройки, вкладки и обои сохранятся. Подпись APK будет проверена перед установкой.",13,a.fg));gap(l,16);
        l.addView(updateButton("Скачать и установить",true,()->{d.dismiss();download(r);}),new LinearLayout.LayoutParams(-1,a.dp(48)));gap(l,8);
        l.addView(updateButton("Позже",false,d::dismiss),new LinearLayout.LayoutParams(-1,a.dp(44)));showPanel(d);
    }
    void showDownload(Release r){
        Dialog d=new Dialog(a);LinearLayout l=panel(d,"Загрузка обновления");
        l.addView(centered("Версия "+r.name+" · сборка "+r.code,14,a.teal));gap(l,12);
        downloadStatus=centered("Подключаемся…",15,a.fg);l.addView(downloadStatus,new LinearLayout.LayoutParams(-1,-2));gap(l,12);
        downloadBar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);downloadBar.setMax(100);downloadBar.setProgress(0);downloadBar.setProgressTintList(ColorStateList.valueOf(a.teal));downloadBar.setProgressBackgroundTintList(ColorStateList.valueOf(a.line));l.addView(downloadBar,new LinearLayout.LayoutParams(-1,a.dp(8)));gap(l,8);
        downloadAmount=centered("0% · "+sizeText(r.size),12,a.muted);l.addView(downloadAmount);gap(l,16);
        l.addView(updateButton("Скрыть",false,d::dismiss),new LinearLayout.LayoutParams(-1,a.dp(44)));showPanel(d);
    }
    void progress(long got,long total,boolean verifying){
        a.runOnUiThread(()->{if(downloadBar==null||downloadStatus==null||downloadAmount==null||!visible())return;
            int percent=(int)Math.min(100,got*100/Math.max(1,total));downloadBar.setProgress(percent);
            downloadStatus.setText(verifying?"Проверяем подпись APK…":"Скачиваем обновление…");downloadAmount.setText(percent+"% · "+sizeText(got)+" / "+sizeText(total));});
    }
    private void clearPendingUpdate(){
        a.prefs.edit().remove("pending_update_code").remove("pending_update_name")
            .remove("pending_update_digest").remove("pending_update_size").commit();
        apk().delete();
    }
    private void verifyPendingUpdate() throws Exception {
        long expected=a.prefs.getLong("pending_update_code",0);
        long size=a.prefs.getLong("pending_update_size",0);
        String name=a.prefs.getString("pending_update_name","");
        String digest=a.prefs.getString("pending_update_digest","");
        if(expected<=0||size<=0||size>LIMIT||!name.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
            ||!digest.matches("[a-f0-9]{64}")||apk().length()!=size)throw new SecurityException("Missing or invalid update receipt");
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(apk())){
            byte[] buffer=new byte[32768];long total=0;int n;
            while((n=in.read(buffer))!=-1){total+=n;if(total>size)throw new IOException("Unexpected APK length");hash.update(buffer,0,n);}
            if(total!=size||!hex(hash.digest()).equals(digest))throw new SecurityException("APK checksum mismatch");
        }
        verify(apk(),expected,name);
    }
    void download(Release r){
        if(busy)return;busy=true;if(visible())showDownload(r);
        new Thread(()->{
            File part=new File(a.getCacheDir(),"avrora-update.part.apk");boolean ok=false;try{
                clearPendingUpdate();
                HttpURLConnection c=connect(r.url,false);MessageDigest hash=MessageDigest.getInstance("SHA-256");long size=0,last=0;
                try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){size+=n;if(size>r.size||size>LIMIT)throw new IOException("APK too large");hash.update(b,0,n);out.write(b,0,n);long now=SystemClock.elapsedRealtime();if(now-last>=100){last=now;progress(size,r.size,false);}}out.getFD().sync();}finally{c.disconnect();}
                if(size!=r.size||!hex(hash.digest()).equals(r.digest))throw new IOException("APK checksum mismatch");
                progress(size,r.size,true);verify(part,r.code,r.name);
                if(!part.renameTo(apk()))throw new IOException("Cannot save APK");
                if(!a.prefs.edit().putLong("pending_update_code",r.code).putString("pending_update_name",r.name)
                    .putString("pending_update_digest",r.digest).putLong("pending_update_size",r.size).commit())throw new IOException("Cannot save update receipt");
                ok=true;
            }catch(Exception e){part.delete();clearPendingUpdate();}
            final boolean done=ok;a.runOnUiThread(()->{busy=false;dismissPanel();if(!visible())return;if(done)install();else showDownloadError(r);});
        },"avrora-update-download").start();
    }
    void showDownloadError(Release r){
        if(!visible()||prompt)return;prompt=true;Dialog d=new Dialog(a);LinearLayout l=panel(d,"Не удалось обновиться");l.addView(centered("Загрузка или проверка безопасности не пройдена. Текущая версия не изменена.",14,a.muted));gap(l,16);
        l.addView(updateButton("Повторить",true,()->{d.dismiss();download(r);}),new LinearLayout.LayoutParams(-1,a.dp(48)));gap(l,8);l.addView(updateButton("Закрыть",false,d::dismiss),new LinearLayout.LayoutParams(-1,a.dp(44)));showPanel(d);
    }
    void verify(File file,long expected,String expectedName) throws Exception {
        if(!file.isFile()||file.length()<=0||file.length()>LIMIT)throw new IOException("Missing APK");
        PackageManager pm=a.getPackageManager();int flag=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flag),installed=pm.getPackageInfo(a.getPackageName(),flag);
        if(candidate==null||!a.getPackageName().equals(candidate.packageName)||code(candidate)<=code(installed)||(expected>0&&code(candidate)!=expected))throw new SecurityException("Wrong application or version");
        if(expectedName!=null&&!expectedName.equals(candidate.versionName))throw new SecurityException("Wrong version name");
        if(!officialSigner(candidate)||!officialSigner(installed)||!signers(candidate)[0].equals(signers(installed)[0]))throw new SecurityException("Wrong signing certificate");
    }
    void install(){
        if(busy)return;busy=true;
        new Thread(()->{boolean valid=false;try{verifyPendingUpdate();valid=true;}catch(Exception e){clearPendingUpdate();}final boolean ok=valid;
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
