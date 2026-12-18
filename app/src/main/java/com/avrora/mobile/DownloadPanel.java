package com.avrora.mobile;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.URLUtil;
import android.widget.*;
import java.io.File;
import java.util.*;

final class DownloadPanel {
    private final MainActivity a;
    private final DownloadManager manager;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Dialog dialog;
    private LinearLayout list;
    private TextView summary;
    private String lastSnapshot=null;
    private final Map<Long,DownloadRate> rates=new HashMap<>();
    private boolean querying;
    private int generation;
    private final Runnable tick=()->refresh();
    DownloadPanel(MainActivity activity){a=activity;manager=(DownloadManager)a.getSystemService(Context.DOWNLOAD_SERVICE);}
    private boolean alive(){return !a.isFinishing()&&!a.isDestroyed()&&!a.destroying;}
    private void toast(String message){if(alive())Toast.makeText(a,message,Toast.LENGTH_LONG).show();}
    private boolean valid(String url){return BrowserSecurity.validHttps(url);}
    private String size(long n){if(n<0)return "Неизвестный размер";if(n==0)return "0 Б";if(n>=1073741824L)return String.format(Locale.getDefault(),"%.1f ГБ",n/1073741824.0);if(n>=1048576)return String.format(Locale.getDefault(),"%.1f МБ",n/1048576.0);if(n>=1024)return String.format(Locale.getDefault(),"%.0f КБ",n/1024.0);return n+" Б";}
    private String safeName(String name){
        if(name==null)name="download";name=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]","_").trim();
        while(name.startsWith("."))name=name.substring(1);
        if(name.isEmpty())name="download";
        if(name.length()>120){int dot=name.lastIndexOf('.');String ext=dot>0&&name.length()-dot<=12?name.substring(dot):"";name=name.substring(0,120-ext.length())+ext;}
        return name;
    }
    private BlobDownload blob;
    private SecureDownload secure;
    private boolean checkingFile;
    private Dialog downloadConfirmation;
    void offer(android.webkit.WebView source,String url,String agent,String disposition,String mime,long length){
        if(!alive()||a.stopped||source==null||source!=a.active||a.current==null||a.current.web!=source||!a.current.securityError.isEmpty())return;
        if(downloadConfirmation!=null||(blob!=null&&blob.busy())||(secure!=null&&secure.busy())){toast("Завершите текущее подтверждение загрузки.");return;}
        if(url!=null&&url.startsWith("blob:")){
            if(blob!=null&&blob.busy()){toast("Дождитесь завершения текущей загрузки.");return;}
            if(manager==null){toast("Системная служба загрузок недоступна.");return;}
            blob=new BlobDownload(a,manager,this::show);
            String name=safeName(URLUtil.guessFileName("https://download.invalid/file",disposition,mime));
            blob.offer(source,url,name,mime,length,DownloadSecurity.risk(url,name,disposition,mime));return;
        }
        if(!valid(url)){a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);toast(url!=null&&url.startsWith("http:")?"Незащищённая HTTP-загрузка заблокирована. Нужна HTTPS-ссылка.":"Этот тип ссылки пока не поддерживается.");return;}
        if(manager==null){toast("Системная служба загрузок недоступна.");return;}
        String name=safeName(URLUtil.guessFileName(url,disposition,mime));
        if(!DownloadSecurity.validSource(url)){a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_BLOCK);toast("Подозрительный источник файла. Загрузка заблокирована.");return;}
        final MainActivity.Tab tab=a.current;
        final long navigation=tab.navigationGeneration;
        final String page=source.getUrl();
        String host=ExternalAppLink.warningHost(url);
        int risk=DownloadSecurity.risk(url,name,disposition,mime);
        Dialog confirmation=DownloadConfirm.create(a,name,host,length,false,risk,()->{
            if(!alive()||a.stopped||a.current!=tab||a.active!=source||tab.web!=source||
                tab.navigationGeneration!=navigation||!Objects.equals(page,source.getUrl())||!tab.securityError.isEmpty()){
                toast("Страница изменилась. Выберите файл заново.");return;
            }
            if(risk>0){
                secure=new SecureDownload(a,manager,this::show);
                secure.start(url,agent,name,risk);
            }else enqueue(url,agent,name);
        });
        downloadConfirmation=confirmation;
        if(risk>0)a.linkSecurityStats.record(LinkSecurityStats.Event.DOWNLOAD_WARNING);
        confirmation.setOnDismissListener(d->{if(downloadConfirmation==confirmation)downloadConfirmation=null;});
        DownloadConfirm.show(a,confirmation);
    }
    private void enqueue(String url,String agent,String name){
        if(!alive()||a.stopped||!DownloadSecurity.validSource(url))return;
        try{
            DownloadManager.Request request=new DownloadManager.Request(Uri.parse(url));
            request.setTitle(name);request.setDescription("AVRORA · Загрузка файла");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);request.setAllowedOverRoaming(false);
            if(agent!=null&&agent.length()<1024&&!agent.contains("\r")&&!agent.contains("\n"))request.addRequestHeader("User-Agent",agent);
            // Do not forward WebView cookies or credentials to an external downloader.
            String suffix="-"+UUID.randomUUID().toString().substring(0,8);int dot=name.lastIndexOf('.');
            String unique=dot>0?name.substring(0,dot)+suffix+name.substring(dot):name+suffix;
            if(Build.VERSION.SDK_INT>=29)request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"AVRORA/"+unique);
            else request.setDestinationInExternalFilesDir(a,Environment.DIRECTORY_DOWNLOADS,unique);
            manager.enqueue(request);toast("Загрузка началась");show();
        }catch(Exception e){toast("Не удалось начать загрузку. Проверьте свободное место и доступность службы Android.");}
    }
    static final class Entry {
        long id,bytes,total,sampledAt,rate,eta=-1;int status,reason;String title;
        boolean active(){return status==DownloadManager.STATUS_PENDING||status==DownloadManager.STATUS_RUNNING||status==DownloadManager.STATUS_PAUSED;}
        boolean complete(){return status==DownloadManager.STATUS_SUCCESSFUL;}
        String signature(){return id+":"+status+":"+bytes+":"+total+":"+reason+":"+title+":"+rate+":"+eta;}
    }
    private ArrayList<Entry> entries(){
        ArrayList<Entry> data=new ArrayList<>();
        if(manager==null)throw new IllegalStateException("Download service unavailable");
        try(Cursor c=manager.query(new DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_PENDING|DownloadManager.STATUS_RUNNING|DownloadManager.STATUS_PAUSED|DownloadManager.STATUS_SUCCESSFUL|DownloadManager.STATUS_FAILED))){
            if(c==null)throw new IllegalStateException("Download query unavailable");
            int id=c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID),title=c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE),status=c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS),reason=c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON),bytes=c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),total=c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            long sampledAt=SystemClock.elapsedRealtime();
            while(c.moveToNext()){Entry e=new Entry();e.sampledAt=sampledAt;e.id=c.getLong(id);e.title=c.getString(title);e.status=c.getInt(status);e.reason=c.getInt(reason);e.bytes=c.getLong(bytes);e.total=c.getLong(total);data.add(e);}
        }
        data.sort((x,y)->Long.compare(y.id,x.id));return data;
    }
    void show(){
        if(!alive())return;if(dialog!=null&&dialog.isShowing()){refresh();return;}
        Dialog d=new Dialog(a);dialog=d;generation++;lastSnapshot=null;
        LinearLayout outer=a.sheet(d,"Загрузки",a::menu);
        summary=a.label("Получаем список файлов…",13,a.muted);summary.setPadding(0,a.dp(2),0,a.dp(12));outer.addView(summary);
        list=new LinearLayout(a);list.setOrientation(1);outer.addView(list,new LinearLayout.LayoutParams(-1,-2));
        a.action(outer,"Закрыть",d::dismiss);
        d.setOnDismissListener(x->{if(dialog==d){dialog=null;list=null;summary=null;rates.clear();generation++;handler.removeCallbacks(tick);}});
        d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
        refresh();
    }
    private void refresh(){
        handler.removeCallbacks(tick);if(dialog==null||!dialog.isShowing()||!alive())return;
        if(querying){handler.postDelayed(tick,1000);return;}
        querying=true;final int gen=generation;
        new Thread(()->{
            ArrayList<Entry> data=null;try{data=entries();}catch(Exception ignored){}
            final ArrayList<Entry> snapshot=data;
            handler.post(()->{querying=false;if(gen!=generation){if(dialog!=null&&dialog.isShowing()&&alive())refresh();return;}if(dialog==null||!dialog.isShowing()||!alive())return;
                if(snapshot==null){rates.clear();lastSnapshot=null;summary.setText("Не удалось получить список загрузок · повторяем проверку");}
                else render(snapshot);
                handler.postDelayed(tick,1000);
            });
        },"avrora-download-list").start();
    }
    private String status(Entry e){
        switch(e.status){
            case DownloadManager.STATUS_PENDING:return "В очереди";
            case DownloadManager.STATUS_RUNNING:return "Скачивается";
            case DownloadManager.STATUS_PAUSED:return DownloadStatus.paused(e.reason);
            case DownloadManager.STATUS_SUCCESSFUL:return "Готово";
            case DownloadManager.STATUS_FAILED:return DownloadStatus.failed(e.reason);
            default:return "Неизвестный статус";
        }
    }
    private GradientDrawable border(int color,int radius,int stroke){GradientDrawable b=a.rounded(color,radius);b.setStroke(a.dp(1),stroke);return b;}
    private void render(ArrayList<Entry> data){
        if(list==null)return;StringBuilder signature=new StringBuilder();int running=0,done=0,failed=0;
        Set<Long> liveRates=new HashSet<>();
        for(Entry e:data){
            if(e.status==DownloadManager.STATUS_RUNNING){
                liveRates.add(e.id);
                DownloadRate meter=rates.get(e.id);
                if(meter==null){meter=new DownloadRate();rates.put(e.id,meter);}
                e.rate=meter.sample(e.bytes,e.sampledAt);
                e.eta=DownloadRate.remainingSeconds(e.bytes,e.total,e.rate);
            }
            signature.append(e.signature()).append('\n');
            if(e.active())running++;if(e.complete())done++;if(e.status==DownloadManager.STATUS_FAILED)failed++;
        }
        rates.keySet().retainAll(liveRates);
        if(signature.toString().equals(lastSnapshot))return;lastSnapshot=signature.toString();
        summary.setText("Активных: "+running+"  ·  Готовых: "+done+"  ·  Ошибок: "+failed+"  ·  Всего: "+data.size());
        list.removeAllViews();
        if(data.isEmpty()){TextView empty=a.label("Пока нет загрузок",16,a.muted);empty.setGravity(Gravity.CENTER);empty.setPadding(0,a.dp(32),0,a.dp(32));list.addView(empty);return;}
        for(Entry e:data)row(e);
    }
    private void row(Entry e){
        LinearLayout card=new LinearLayout(a);card.setOrientation(1);card.setPadding(a.dp(12),a.dp(10),a.dp(10),a.dp(10));card.setBackground(border(a.bg,16,a.line));
        LinearLayout header=a.row();header.setBackgroundColor(Color.TRANSPARENT);header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView glyph=new ImageView(a);glyph.setImageDrawable(a.new Glyph("download"));glyph.setBackground(border(a.panel,12,a.line));header.addView(glyph,new LinearLayout.LayoutParams(a.dp(42),a.dp(42)));
        LinearLayout info=new LinearLayout(a);info.setOrientation(1);info.setPadding(a.dp(10),0,a.dp(6),0);
        TextView title=a.label(e.title==null?"Файл":e.title,15,a.fg);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(title);
        TextView state=a.label(status(e),12,e.status==DownloadManager.STATUS_FAILED?0xffffa4a4:e.complete()?a.teal:a.muted);info.addView(state);
        header.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        Button remove=a.button("×",()->confirmRemove(e));remove.setTextSize(21);remove.setContentDescription(e.active()?"Отменить загрузку":"Удалить файл из загрузок");header.addView(remove,new LinearLayout.LayoutParams(a.dp(44),a.dp(44)));card.addView(header,new LinearLayout.LayoutParams(-1,-2));
        if(e.active()){
            ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(ColorStateList.valueOf(a.teal));bar.setProgressBackgroundTintList(ColorStateList.valueOf(a.line));bar.setMax(100);
            int pct=DownloadStatus.percent(e.bytes,e.total);bar.setIndeterminate(e.total<=0);if(e.total>0)bar.setProgress(pct);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,a.dp(6));bp.topMargin=a.dp(10);card.addView(bar,bp);
            TextView amount=a.label(size(e.bytes)+(e.total>0?" / "+size(e.total)+" · "+pct+"%":""),12,a.muted);amount.setPadding(0,a.dp(6),0,0);card.addView(amount);
            if(e.status==DownloadManager.STATUS_RUNNING){
                String speed=e.rate>0?size(e.rate)+"/с":"Скорость уточняется";
                String eta=e.eta>=0?" · ≈ "+DownloadRate.duration(e.eta):"";
                TextView timing=a.label(speed+eta,12,a.teal);timing.setPadding(0,a.dp(4),0,0);card.addView(timing);
            }
        }else if(e.complete()){
            Button open=a.button("Открыть файл · "+size(e.total>=0?e.total:e.bytes),()->open(e));open.setTextSize(14);LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,a.dp(42));op.topMargin=a.dp(8);card.addView(open,op);
        }
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=a.dp(8);list.addView(card,lp);
    }
    private void open(Entry e){
        if(!alive()||a.stopped||!e.complete()||checkingFile)return;
        checkingFile=true;
        final int openGeneration=generation;
        new Thread(()->{
            int risk=-1;
            DownloadedApk.Result apk=null;
            try{
                String mime=manager.getMimeTypeForDownloadedFile(e.id);
                byte[] prefix;
                try(android.os.ParcelFileDescriptor.AutoCloseInputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(e.id))){
                    prefix=DownloadSecurity.readPrefix(in);
                }
                risk=Math.max(DownloadSecurity.risk(null,e.title,null,mime),DownloadSecurity.contentRisk(prefix));
                boolean claimed=DownloadedApk.claimedApk(e.title,mime);
                boolean zip=prefix.length>=4&&prefix[0]==0x50&&prefix[1]==0x4b&&
                    ((prefix[2]==3&&prefix[3]==4)||(prefix[2]==5&&prefix[3]==6)||(prefix[2]==7&&prefix[3]==8));
                if(claimed||zip)apk=DownloadedApk.inspect(a,manager,e.id,claimed);
            }catch(Exception ignored){risk=-1;if(apk!=null){apk.discard();apk=null;}}
            final int checked=risk;
            final DownloadedApk.Result inspected=apk;
            handler.post(()->{
                checkingFile=false;
                if(!alive()||a.stopped||generation!=openGeneration||dialog==null||!dialog.isShowing()){
                    if(inspected!=null)inspected.discard();return;
                }
                if(checked<0){toast("Не удалось проверить файл или установочный пакет.");return;}
                if(inspected!=null){showApkInspection(inspected,openGeneration);return;}
                if(checked>0){
                    a.linkSecurityStats.record(LinkSecurityStats.Event.FILE_OPEN_WARNING);
                    AlertDialog warning=new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Открыть потенциально опасный файл?")
                        .setMessage(DownloadSecurity.warning(checked)).setNegativeButton("Отмена",null)
                        .setPositiveButton("Открыть",(d,w)->openConfirmed(e)).create();
                    warning.show();protectConfirmation(warning);return;
                }
                openConfirmed(e);
            });
        },"avrora-file-format-check").start();
    }
    private void protectConfirmation(AlertDialog warning){
        Button yes=warning.getButton(DialogInterface.BUTTON_POSITIVE);
        if(yes==null)return;
        yes.setFilterTouchesWhenObscured(true);
        yes.setOnTouchListener((v,event)->(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0||
            (Build.VERSION.SDK_INT>=29&&(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)!=0));
    }
    private Dialog apkInspection;
    private void showApkInspection(DownloadedApk.Result apk,int openGeneration){
        if(apkInspection!=null){apk.discard();return;}
        boolean blocked=apk.status==ApkSignerPolicy.Status.DIFFERENT||apk.status==ApkSignerPolicy.Status.INVALID;
        a.linkSecurityStats.record(blocked?LinkSecurityStats.Event.APK_BLOCK:apk.status==ApkSignerPolicy.Status.MATCH?LinkSecurityStats.Event.APK_MATCH:LinkSecurityStats.Event.APK_UNKNOWN);
        String status;
        switch(apk.status){
            case MATCH:status="Текущие сертификаты совпадают с доступным установленным приложением.";break;
            case DIFFERENT:status="Сертификаты не совпадают с установленным приложением или официальной подписью Avrora. Переход к установке заблокирован.";break;
            case INVALID:status="Не удалось получить корректные сведения о сертификатах. Переход к установке заблокирован.";break;
            default:status="Нет доступных сведений об установленном приложении. Доверие к издателю не подтверждено.";
        }
        String version=apk.version.replaceAll("[\\p{Cntrl}\\p{Cf}]","_");
        if(version.length()>120)version=version.substring(0,120);
        String fingerprints=apk.fingerprint;
        if(fingerprints.length()>1024)fingerprints=fingerprints.substring(0,1024)+"…";
        String body="Пакет: "+apk.packageName+"\nВерсия: "+version+"\n\n"+status+
            "\n\nSHA-256 сертификатов:\n"+(fingerprints.isEmpty()?"Нет данных":fingerprints)+
            "\n\nSHA-256 файла:\n"+apk.sha256+
            "\n\nОкончательную проверку подписи выполняет Android при установке. Это не антивирусная проверка.";
        final boolean[] handedOff={false};
        AlertDialog.Builder builder=new AlertDialog.Builder(a,a.dialogTheme())
            .setTitle(blocked?"Установка заблокирована":"Сведения об APK")
            .setMessage(body).setNegativeButton(blocked?"Закрыть":"Отмена",null);
        if(!blocked)builder.setPositiveButton("К установщику",(d,w)->{
            if(!alive()||a.stopped||generation!=openGeneration)return;
            try{
                Uri uri=Uri.parse("content://"+a.getPackageName()+".inspectedapks/"+apk.file.getName());
                Intent i=new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri,"application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri("APK",uri));
                a.startActivity(i);handedOff[0]=true;
            }catch(Exception ex){toast("Не удалось открыть установщик Android.");}
        });
        AlertDialog warning=builder.create();apkInspection=warning;
        warning.setCanceledOnTouchOutside(false);
        warning.setOnDismissListener(d->{if(apkInspection==warning)apkInspection=null;if(!handedOff[0])apk.discard();});
        warning.show();protectConfirmation(warning);
    }
    private void openConfirmed(Entry e){
        if(!alive()||a.stopped||!e.complete())return;
        try{Uri uri=manager.getUriForDownloadedFile(e.id);if(uri==null)throw new IllegalStateException();String mime=manager.getMimeTypeForDownloadedFile(e.id);
            Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,mime==null?"*/*":mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Файл",uri));a.startActivity(i);
        }catch(Exception ex){toast("Не удалось открыть файл. Возможно, он удалён или нет подходящего приложения.");}
    }
    private void confirmRemove(Entry e){
        if(!alive())return;
        new AlertDialog.Builder(a,a.dialogTheme()).setTitle(e.active()?"Отменить загрузку?":"Удалить загрузку?")
        .setMessage(e.active()?"Скачивание будет остановлено, а неполный файл удалён.":"Запись и скачанный файл будут удалены с устройства.")
        .setNegativeButton("Нет",null).setPositiveButton(e.active()?"Отменить загрузку":"Удалить",(x,y)->{try{manager.remove(e.id);lastSnapshot=null;refresh();}catch(Exception ex){toast("Не удалось удалить загрузку");}}).show();
    }
    // Protected transport is foreground-only; ordinary system downloads remain managed by Android.
    void onStop(){
        if(downloadConfirmation!=null)downloadConfirmation.dismiss();
        if(secure!=null&&secure.busy())secure.cancel();
    }
    void close(){if(apkInspection!=null)apkInspection.dismiss();if(secure!=null)secure.close();if(downloadConfirmation!=null)downloadConfirmation.dismiss();downloadConfirmation=null;if(blob!=null)blob.close();handler.removeCallbacks(tick);generation++;rates.clear();if(dialog!=null)dialog.dismiss();dialog=null;list=null;summary=null;}
}
