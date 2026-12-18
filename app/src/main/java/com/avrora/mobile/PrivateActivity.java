package com.avrora.mobile;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import androidx.webkit.*;
import java.util.*;
import java.io.*;

/** Single private window with its own disposable WebView profile. */
public final class PrivateActivity extends Activity {
    private static final String PREFIX="avrora-private-";
    private static String liveProfile;
    // Loaded profiles may be undeletable until the next process start.
    // Avoid repeatedly attempting deletion during the same process lifetime.
    private static final Set<String> deferredProfiles=new HashSet<>();
    private static boolean swept;
    private static boolean ownedProfile(String name){
        if(name==null||!name.startsWith(PREFIX))return false;
        String suffix=name.substring(PREFIX.length());
        try{return UUID.fromString(suffix).toString().equals(suffix);}
        catch(IllegalArgumentException e){return false;}
    }
    private String profile;
    private WebView web;
    private CookieManager privateCookies;
    private WebStorage privateStorage;
    private boolean cleanLinks;
    private AddressField address;
    private volatile boolean closing;
    private boolean playPromptVisible;
    private long lastPlayPrompt=-10000L;
    private int bg,panel,fg;
    static boolean supported(){
        try{return WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);}
        catch(RuntimeException|LinkageError e){return false;}
    }
    // At most one successful orphan enumeration per process. Failed deletion
    // of an already-loaded profile is retried in a fresh process, not in a loop.
    
    static void sweep(){
        if(swept||!supported())return;
        try{
            ProfileStore store=ProfileStore.getInstance();
            List<String> names=store.getAllProfileNames();
            swept=true;
            for(String name:names){
                if(ownedProfile(name)&&!name.equals(liveProfile)){
                    try{store.deleteProfile(name);}catch(RuntimeException ignored){}
                }
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private Button button(String text,Runnable action){
        Button b=new Button(this);b.setText(text);b.setTextColor(fg);b.setAllCaps(false);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setOnClickListener(v->action.run());
        GradientDrawable shape=new GradientDrawable();shape.setColor(panel);shape.setCornerRadius(dp(12));b.setBackground(shape);return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(!supported()||liveProfile!=null){Toast.makeText(this,"Изолированный профиль недоступен",Toast.LENGTH_LONG).show();finish();return;}
        sweep();
        android.content.SharedPreferences prefs=getSharedPreferences("avrora",0);
        cleanLinks=prefs.getBoolean("privacy_clean_links",false);
        bg=prefs.getInt("theme",0)==2?Color.BLACK:0xff0e131b;panel=bg==Color.BLACK?0xff080d0f:0xff14212b;fg=0xffe4edef;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        profile=PREFIX+UUID.randomUUID();liveProfile=profile;
        try{
            web=new WebView(this){
                private final KeyboardSwipe keyboardSwipe=new KeyboardSwipe(PrivateActivity.this);
                @Override public boolean dispatchTouchEvent(android.view.MotionEvent event){
                    keyboardSwipe.observe(this,address,event);
                    return super.dispatchTouchEvent(event);
                }
            };
            WebViewCompat.setProfile(web,profile);
            Profile isolated=WebViewCompat.getProfile(web);
            privateCookies=isolated.getCookieManager();
            privateStorage=isolated.getWebStorage();
            privateCookies.setAcceptCookie(prefs.getBoolean("privacy_accept_cookies",true));
            privateCookies.setAcceptThirdPartyCookies(web,false);
            WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
            // Legacy WebView form storage must not retain private inputs.
            s.setSaveFormData(false);
            s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
            s.setGeolocationEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            if(android.os.Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
            if(prefs.getBoolean("privacy_anti_fingerprint",false)&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                try{
                    String verified=SecurityAssets.verifiedScript(getAssets(),"privacy_fingerprint.js");
                    WebViewCompat.addDocumentStartJavaScript(web,verified,Collections.singleton("*"));
                }catch(IOException|RuntimeException e){
                    Toast.makeText(this,"Целостность скрипта приватности не подтверждена.",Toast.LENGTH_LONG).show();
                }
            }
            final boolean filter=prefs.getBoolean("shield",true);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                    if(closing)return true;
                    String url=r.getUrl().toString();
                    if(r.isForMainFrame()&&blockRiskyNavigation(url,r.hasGesture(),android.os.Build.VERSION.SDK_INT>=24&&r.isRedirect()))return true;
                    if(r.isForMainFrame()&&handlePlayLink(v,url,ExternalAppLink.directUserAction(r.hasGesture(),false,android.os.Build.VERSION.SDK_INT>=24&&r.isRedirect())))return true;
                    return !BrowserSecurity.validHttps(url);
                }
                @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return closing||blockDeceptiveDestination(url)||!BrowserSecurity.validHttps(url);}
                @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();}
                @Override public void onSafeBrowsingHit(WebView v,WebResourceRequest r,int type,SafeBrowsingResponse callback){if(android.os.Build.VERSION.SDK_INT>=27)callback.backToSafety(false);}
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                    if(closing||!BrowserSecurity.allowedResourceScheme(r.getUrl().getScheme()))
                        return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
                    if(!r.isForMainFrame()&&filter&&ShieldRules.blockedRequest(r.getUrl().getHost(),r.getUrl().getPath()))
                        return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
                    return null;
                }
                @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap icon){if(!closing&&address!=null&&BrowserSecurity.validHttps(u))address.setPageAddress(u,false);}
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                    if(web==v){web=null;if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);v.destroy();}
                    finish();return true;
                }
            });
            web.setWebChromeClient(new WebChromeClient(){
                @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
                @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){c.invoke(o,false,false);}
                @Override public boolean onShowFileChooser(WebView v,ValueCallback<android.net.Uri[]> c,FileChooserParams p){c.onReceiveValue(null);return true;}
            });
            web.setDownloadListener((u,a,d,m,l)->Toast.makeText(this,"Загрузки в приватном окне отключены",Toast.LENGTH_SHORT).show());
            LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);root.setSaveEnabled(false);root.setSaveFromParentEnabled(false);if(android.os.Build.VERSION.SDK_INT>=26)root.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);if(android.os.Build.VERSION.SDK_INT>=29)root.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
            TextView title=new TextView(this);title.setText("AVRORA · Приватное окно");title.setTextColor(0xff55d6d5);title.setTextSize(17);title.setPadding(dp(12),dp(10),dp(12),dp(6));root.addView(title);
            LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(6),0,dp(6),dp(6));
            bar.addView(button("‹",()->{if(web!=null&&web.canGoBack())web.goBack();else finish();}),new LinearLayout.LayoutParams(dp(42),dp(46)));
            address=new AddressField(this);address.setSingleLine(true);address.setTextColor(fg);address.setHintTextColor(0xffa0b5bf);address.setHint("Поиск или HTTPS-адрес");
            address.setSaveEnabled(false);address.setSaveFromParentEnabled(false);if(android.os.Build.VERSION.SDK_INT>=26)address.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            address.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            address.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_GO||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_UP)){go();return true;}return false;});
            bar.addView(address,new LinearLayout.LayoutParams(0,dp(46),1));bar.addView(button("→",this::go),new LinearLayout.LayoutParams(dp(42),dp(46)));bar.addView(button("×",this::finish),new LinearLayout.LayoutParams(dp(42),dp(46)));
            root.addView(bar);web.setSaveEnabled(false);web.setSaveFromParentEnabled(false);if(android.os.Build.VERSION.SDK_INT>=26)web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
            web.loadDataWithBaseURL(null,"<html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='background:#0e131b;color:#e4edef;font:16px sans-serif;padding:24px'><h2 style='color:#55d6d5'>Приватное окно</h2><p>Отдельные cookies и данные сайтов. История не добавляется в обычный браузер.</p><p>Сайты и сеть по-прежнему могут видеть вашу активность. При закрытии запрашивается удаление профиля. Оставшиеся профили удаляются при следующем запуске, когда это позволяет WebView.</p></body></html>","text/html","UTF-8",null);
        }catch(Exception|LinkageError e){Toast.makeText(this,"Не удалось создать приватный профиль",Toast.LENGTH_LONG).show();finish();}
    }
    // External apps are outside the disposable private profile. Never hand
    // a website's Intent directly to Android, and always ask before leaving.
    private final ExternalAppLink.RedirectBudget redirectBudget=new ExternalAppLink.RedirectBudget();
    private android.app.Dialog deceptiveWarning;
    private long lastDeceptiveWarning=-10000L;
    private String lastDeceptivePage;
    private boolean blockRiskyNavigation(String url,boolean gesture,boolean redirect){
        boolean excessive=redirectBudget.blocked(redirect,gesture,android.os.SystemClock.elapsedRealtime());
        if(blockDeceptiveDestination(url))return true;
        if(!excessive)return false;
        showBlockedDestination(ExternalAppLink.warningHost(url),"Слишком много перенаправлений","За короткое время обнаружена длинная цепочка серверных переходов. Avrora остановила загрузку; это не обязательно означает фишинг.");
        return true;
    }
    private boolean blockDeceptiveDestination(String url){
        if(ExternalAppLink.suspiciousDestination(url)){
            showBlockedDestination(ExternalAppLink.warningHost(url),"Возможная подмена домена","Адрес содержит признаки имитации известного сервиса. Avrora остановила переход.");
            return true;
        }
        String nested=ExternalAppLink.suspiciousNestedHost(url);
        if(nested==null)return false;
        showBlockedDestination(nested,"Подозрительный вложенный адрес","В параметре перенаправления обнаружен домен с признаками подмены. Avrora не стала открывать ссылку.");
        return true;
    }
    private void showBlockedDestination(String host,String reason,String explanation){
        if(closing||isFinishing()||web==null||deceptiveWarning!=null||playPromptVisible)return;
        long now=android.os.SystemClock.elapsedRealtime();
        WebView source=web;
        String original=source.getUrl();
        if(now-lastDeceptiveWarning<5000L||(lastDeceptiveWarning>=0&&java.util.Objects.equals(lastDeceptivePage,original)))return;
        lastDeceptiveWarning=now;lastDeceptivePage=original;
        source.post(()->{
            if(closing||isFinishing()||web!=source||!java.util.Objects.equals(original,source.getUrl())||deceptiveWarning!=null||playPromptVisible)return;
            android.app.Dialog dialog=ExternalLinkDialog.blocked(this,bg==Color.BLACK,host,reason,explanation);
            deceptiveWarning=dialog;
            dialog.setOnDismissListener(d->{if(deceptiveWarning==dialog)deceptiveWarning=null;});
            dialog.show();
        });
        return;
    }
    private boolean handlePlayLink(WebView view,String raw,boolean gesture){
        if(closing||isFinishing()||web!=view)return false;
        if(deceptiveWarning!=null)return !raw.startsWith("https://");
        ExternalAppLink link=MainActivity.externalLink(raw);
        if(link!=null){
            boolean custom=!raw.startsWith("https://");
            if(!gesture)return custom;
            long now=android.os.SystemClock.elapsedRealtime();
            if(playPromptVisible||now-lastPlayPrompt<3000L)return custom;
            lastPlayPrompt=now;playPromptVisible=true;
            final String original=view.getUrl();
            Runnable website=()->{
                if(closing||isFinishing()||web!=view||!java.util.Objects.equals(original,view.getUrl()))return;
                String url=link.webUrl;
                address.setPageAddress(url,true);view.loadUrl(url);
            };
            android.app.Dialog dialog=ExternalLinkDialog.create(this,bg==Color.BLACK,true,link.label,link.webUrl,null,()->{
                    if(!closing&&!isFinishing()&&web==view&&java.util.Objects.equals(original,view.getUrl())&&!MainActivity.launchExternal(this,link))website.run();
                },website);
            dialog.setOnDismissListener(d->playPromptVisible=false);dialog.show();
            return true;
        }
        String id=MainActivity.playAppId(raw);
        if(id==null)return false;
        boolean custom=!raw.startsWith("https://");
        if(!gesture)return custom; // No external launches from background redirects.
        long now=android.os.SystemClock.elapsedRealtime();
        if(playPromptVisible||now-lastPlayPrompt<3000L)return custom;
        lastPlayPrompt=now;playPromptVisible=true;
        final String original=view.getUrl();
        final String destination="https://play.google.com/store/apps/details?id="+id;
        Runnable website=()->{
            if(!closing&&!isFinishing()&&web==view&&java.util.Objects.equals(original,view.getUrl()))openPlayWebsite(view,id);
        };
        android.app.Dialog dialog=ExternalLinkDialog.create(this,bg==Color.BLACK,true,"Google Play",destination,"Идентификатор приложения: "+id,()->{
                if(!closing&&!isFinishing()&&web==view&&java.util.Objects.equals(original,view.getUrl())&&!MainActivity.launchPlay(this,id))website.run();
            },website);
        dialog.setOnDismissListener(d->playPromptVisible=false);
        dialog.show();
        return true;
    }
    private void openPlayWebsite(WebView view,String id){
        if(closing||isFinishing()||web!=view)return;
        String url="https://play.google.com/store/apps/details?id="+id;
        address.setPageAddress(url,true);
        view.loadUrl(url);
    }
    private void go(){
        if(closing||web==null)return;
        String t=address.getText().toString().trim();if(t.isEmpty())return;
        if(ExternalAppLink.externalScheme(t)){
            if(!handlePlayLink(web,t,true))showBlockedDestination("","Недопустимый тип ссылки","Avrora не разрешает запуск неизвестных приложений, локальных ресурсов или непроверенных команд.");
            address.cancelEditing();
            return;
        }
        String u=t.startsWith("https://")?t:t.startsWith("http://")?"https://"+t.substring(7):(!t.contains(" ")&&t.contains(".")?"https://"+t:"https://yandex.ru/search/?text="+android.net.Uri.encode(t));
        redirectBudget.reset();
        if(blockDeceptiveDestination(u))return;
        if(!BrowserSecurity.validHttps(u)){Toast.makeText(this,"Небезопасный адрес",Toast.LENGTH_SHORT).show();return;}
        if(cleanLinks)u=LinkPrivacy.clean(u);
        address.setPageAddress(u,true);web.loadUrl(u);((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();
    }
    @Override public void onBackPressed(){if(address!=null&&address.cancelEditing())return;if(web!=null&&web.canGoBack())web.goBack();else finish();}
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onStop(){
        // Stop new private navigation as soon as the window leaves the foreground.
        closing=true;
        if(web!=null){
            try{web.stopLoading();web.onPause();}catch(RuntimeException ignored){}
        }
        super.onStop();finish();
    }
    @Override protected void onDestroy(){
        closing=true;
        if(web!=null){
            try{web.stopLoading();web.setWebChromeClient(null);web.setWebViewClient(null);if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();}
            catch(RuntimeException ignored){}web=null;
        }
        if(profile!=null&&profile.equals(liveProfile)){
            liveProfile=null;
            // Do not touch CookieManager.getInstance() or WebStorage.getInstance():
            // these belong to the normal browser. Stop private pages first.
            if(privateStorage!=null)try{privateStorage.deleteAllData();}catch(RuntimeException ignored){}
            if(privateCookies!=null){
                CookieManager cookies=privateCookies;
                try{cookies.removeAllCookies(removed->{
                    new Thread(()->{try{cookies.flush();}catch(RuntimeException ignored){}},"avrora-private-cookie-flush").start();
                });}catch(RuntimeException ignored){}
            }
            privateStorage=null;privateCookies=null;
            try{ProfileStore.getInstance().deleteProfile(profile);}
            catch(RuntimeException|LinkageError e){deferredProfiles.add(profile);Toast.makeText(this,"Удаление профиля будет повторено при следующем запуске",Toast.LENGTH_LONG).show();}
        }
        super.onDestroy();
    }
}
