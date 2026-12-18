package com.avrora.mobile;

import android.app.*;
import android.content.DialogInterface;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.webkit.WebView;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class PhotoSearch {
    private static final int LIMIT=10*1024*1024, RESPONSE_LIMIT=1024*1024;
    private final MainActivity a;
    private Job job;
    private ProgressDialog dialog;
    private static final class Job {
        volatile boolean cancelled;
        volatile HttpsURLConnection connection;
        MainActivity.Tab tab; WebView view; long generation;
    }
    PhotoSearch(MainActivity activity){a=activity;}
    boolean busy(){return job!=null;}
    void cancelIfOwnerChanged(){Job j=job;if(j!=null&&!current(j))close();}
    private boolean alive(){return !a.stopped&&!a.destroying&&!a.isFinishing()&&!a.isDestroyed();}
    private boolean current(Job j){return alive()&&job==j&&!j.cancelled&&a.current==j.tab&&a.active==j.view&&j.tab.navigationGeneration==j.generation;}
    void start(Uri uri){
        if(!alive()||busy()||a.current==null||a.active==null||!a.validPhoto(uri))return;
        Job j=new Job();j.tab=a.current;j.view=a.active;j.generation=j.tab.navigationGeneration;job=j;
        dialog=new ProgressDialog(a,a.dialogTheme());dialog.setTitle("Поиск по фотографии");dialog.setMessage("Отправляем выбранное фото в Яндекс Картинки…");
        dialog.setIndeterminate(true);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(false);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE,"Отмена",(d,n)->close());dialog.setOnCancelListener(d->close());dialog.show();
        String agent=j.view.getSettings().getUserAgentString();
        new Thread(()->{
            String result=null,error=null;
            try{result=upload(j,uri,agent);}
            catch(Exception e){error=e instanceof PhotoError?e.getMessage():"Не удалось выполнить поиск. Проверьте подключение к интернету.";}
            final String url=result,message=error;
            a.runOnUiThread(()->{
                if(job!=j)return;
                boolean use=current(j);job=null;dismiss();
                if(!use)return;
                if(url!=null)a.go(url);
                else new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Не удалось найти по фото")
                    .setMessage(message==null?"Яндекс не вернул результаты.":message)
                    .setNegativeButton("Закрыть",null)
                    .setPositiveButton("Открыть Яндекс Картинки",(d,n)->{if(alive()&&a.current==j.tab&&a.active==j.view&&j.tab.navigationGeneration==j.generation)a.go(MainActivity.IMAGE_SEARCH);}).show();
            });
        },"avrora-photo-search").start();
    }
    private static final class PhotoError extends IOException {PhotoError(String message){super(message);}}
    private static void check(Job j)throws IOException{if(j.cancelled||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");}
    private byte[] read(Job j,InputStream in,int max)throws IOException{
        if(in==null)throw new IOException("Empty stream");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[16384];int n;
        while((n=in.read(buffer))!=-1){check(j);if(out.size()+n>max)throw new PhotoError(max==LIMIT?"Изображение больше 10 МБ. Выберите файл меньшего размера.":"Ответ сервиса слишком большой.");out.write(buffer,0,n);}
        return out.toByteArray();
    }
    private static String extension(String mime){
        if("image/jpeg".equals(mime))return "jpg";
        if("image/png".equals(mime))return "png";
        if("image/webp".equals(mime))return "webp";
        if("image/gif".equals(mime))return "gif";
        return null;
    }
    private String upload(Job j,Uri uri,String agent)throws Exception{
        byte[] image;
        try(InputStream in=a.getContentResolver().openInputStream(uri)){image=read(j,in,LIMIT);}
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(image,0,image.length,opts);
        String mime=opts.outMimeType,ext=extension(mime);
        if(opts.outWidth<1||opts.outHeight<1||ext==null)throw new PhotoError("Выберите фотографию JPEG, PNG, WebP или GIF.");
        if((long)opts.outWidth*opts.outHeight>100000000L)throw new PhotoError("Изображение слишком большое по разрешению.");
        check(j);
        String request=URLEncoder.encode("{\"blocks\":[{\"block\":\"b-page_type_search-by-image__link\"}]}","UTF-8");
        URL endpoint=new URL(PhotoSearchUrl.BASE+"?rpt=imageview&format=json&request="+request);
        String boundary="Avrora"+UUID.randomUUID().toString().replace("-","");
        byte[] head=("--"+boundary+"\r\nContent-Disposition: form-data; name=\"upfile\"; filename=\"photo."+ext+"\"\r\nContent-Type: "+mime+"\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpsURLConnection c=(HttpsURLConnection)endpoint.openConnection();j.connection=c;
        try{
            check(j);c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setUseCaches(false);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
            c.setRequestProperty("Accept","application/json");c.setRequestProperty("Accept-Language","ru-RU,ru;q=0.9");
            if(agent!=null&&!agent.contains("\r")&&!agent.contains("\n"))c.setRequestProperty("User-Agent",agent);
            c.setFixedLengthStreamingMode(head.length+image.length+tail.length);
            try(OutputStream out=c.getOutputStream()){out.write(head);for(int i=0;i<image.length;i+=16384){check(j);out.write(image,i,Math.min(16384,image.length-i));}out.write(tail);}
            int status=c.getResponseCode();check(j);
            if(status>=300&&status<400){String url=PhotoSearchUrl.result(c.getHeaderField("Location"));if(url!=null)return url;throw new PhotoError("Яндекс запросил дополнительную проверку. Откройте поиск вручную.");}
            if(status<200||status>=300)throw new PhotoError("Яндекс не принял изображение (HTTP "+status+"). Попробуйте ручной поиск.");
            byte[] response;try(InputStream in=c.getInputStream()){response=read(j,in,RESPONSE_LIMIT);}
            JSONObject json;try{json=new JSONObject(new String(response,StandardCharsets.UTF_8));}catch(JSONException e){throw new PhotoError("Яндекс вернул страницу вместо результатов поиска. Попробуйте ручной поиск.");}
            JSONArray blocks=json.optJSONArray("blocks");
            if(blocks!=null)for(int i=0;i<Math.min(20,blocks.length());i++){JSONObject block=blocks.optJSONObject(i);JSONObject params=block==null?null:block.optJSONObject("params");if(params!=null){String url=PhotoSearchUrl.result(params.optString("url",""));if(url!=null)return url;}}
            String url=PhotoSearchUrl.result(json.optString("url",""));if(url!=null)return url;
            throw new PhotoError("Яндекс не вернул ссылку на результаты. Попробуйте ручной поиск.");
        }finally{j.connection=null;c.disconnect();}
    }
    private void dismiss(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    void close(){Job j=job;job=null;if(j!=null){j.cancelled=true;HttpsURLConnection c=j.connection;if(c!=null)new Thread(c::disconnect,"avrora-photo-cancel").start();}dismiss();}
}
