package com.avrora.mobile;
import android.app.*; import android.os.*; import android.content.*; import android.graphics.Color; import android.net.Uri; import android.view.*; import android.view.inputmethod.*; import android.webkit.*; import android.widget.*; import java.util.*; import java.io.*;
public class MainActivity extends Activity {
 int bg=0xff0e131b, panel=0xff14212b, teal=0xff55d6d5, fg=Color.WHITE, muted=0xffa0b5bf, line=0xff293c48; android.util.LruCache<Tab,android.graphics.Bitmap> previews=new android.util.LruCache<>(12); LinearLayout root,bar; DynamicChrome dynamicChrome; boolean dynamicNavigation=true,fullScreen=false; FrameLayout frame; AddressField address; ProgressBar progress; Button tabs; ArrayList<Tab> pages=new ArrayList<>(); Tab current; WebView active; volatile boolean shield=true,shieldPopups=true,shieldCosmetic=true; volatile Set<String> shieldExceptions=Collections.emptySet(); private volatile Map<String,Integer> siteDisabled=Collections.emptyMap(); private volatile Set<String> extraShieldHosts=Collections.emptySet(); private boolean filterUpdateBusy; final NetworkDiagnostics networkDiagnostics=new NetworkDiagnostics(); final LinkSecurityStats linkSecurityStats=new LinkSecurityStats(); final java.util.concurrent.atomic.AtomicLong popupBlocked=new java.util.concurrent.atomic.AtomicLong(),redirectBlocked=new java.util.concurrent.atomic.AtomicLong(),unsafeBlocked=new java.util.concurrent.atomic.AtomicLong(); long lastSecurityNotice=0,lastPopupTime=-10000; boolean eco=true,restoring=false,stopped=false,destroying=false; private boolean recordHistory=true,autoCleanEnabled,exitCleaning,acceptSiteCookies=true,cleanEnteredLinks,antiFingerprint; private int autoCleanMask; private boolean allowSiteFiles=true; private Set<String> blockedFileOrigins=Collections.emptySet(); String cachedLogo; static final int MAX_TABS=40; static final String SESSION="session_v1";
 private static final class PageFilter {
     final String url,host;final boolean allowed;
     PageFilter(String url,String host,boolean allowed){this.url=url;this.host=host;this.allowed=allowed;}
 }
 static class Tab {volatile String url="";volatile PageFilter pageFilter; String title=""; int viewportX,viewportY; boolean viewportPending,viewportDirty; String viewportUrl=""; String securityError="",securityDetail="",securityUrl=""; String id=UUID.randomUUID().toString(),openerId=""; final ArrayList<String> archivedBack=new ArrayList<>(),lastKnownBack=new ArrayList<>(); boolean resetNativeBack,rendererLost; int quickRevision=-1; boolean showingHome,homeRequested; long playPopupUntil, navigationGeneration, lastSelected, previewCapturedAt, previewGeneration=-1, loadStarted=-1L,visiblePageMs=-1L,finishedPageMs=-1L; final NavigationTiming navigationTiming=new NavigationTiming(); final ExternalAppLink.RedirectBudget redirectBudget=new ExternalAppLink.RedirectBudget(); boolean loadCommitted,webPaused,cosmeticBackground,sessionHistoryValid; int webBackground; int cosmeticPolicy=-1; long cosmeticGeneration=-1L; String cosmeticUrl=""; androidx.webkit.ScriptHandler fingerprintScript; WebView web; Tab(){} Tab(String u,String t){url=u;title=t;}} android.content.SharedPreferences prefs;
 android.graphics.drawable.GradientDrawable rounded(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}

 class Glyph extends android.graphics.drawable.Drawable {
 private final android.graphics.Paint p=new android.graphics.Paint(3);
 private final android.graphics.Path path=new android.graphics.Path();
 Glyph(String s){p.setStrokeWidth(1.8f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);p.setStyle(android.graphics.Paint.Style.STROKE);android.graphics.Path a=path;switch(s){case "‹":a.moveTo(3,-7);a.lineTo(-4,0);a.lineTo(3,7);break;case "›":a.moveTo(-3,-7);a.lineTo(4,0);a.lineTo(-3,7);break;case "⌂":a.moveTo(-9,-1);a.lineTo(0,-9);a.lineTo(9,-1);a.lineTo(9,9);a.lineTo(-9,9);a.close();break;case "☰":for(int y=-6;y<=6;y+=6){a.moveTo(-9,y);a.lineTo(9,y);}break;case "+":a.moveTo(-7,0);a.lineTo(7,0);a.moveTo(0,-7);a.lineTo(0,7);break;case "mic":a.addRoundRect(-3.5f,-10f,3.5f,3f,3.5f,3.5f,android.graphics.Path.Direction.CW);a.moveTo(-7,-1);a.cubicTo(-7,8,7,8,7,-1);a.moveTo(0,6);a.lineTo(0,10);a.moveTo(-4,10);a.lineTo(4,10);break;
 case "photo-add":a.addRoundRect(-10,-9,7,8,3,3,android.graphics.Path.Direction.CW);a.addCircle(2,-4,1.4f,android.graphics.Path.Direction.CW);a.moveTo(-9,4);a.lineTo(-4,-1);a.lineTo(1,4);a.moveTo(6,5);a.lineTo(12,5);a.moveTo(9,2);a.lineTo(9,8);break;
 case "new-tab":a.addRoundRect(-9,-5,5,9,3,3,android.graphics.Path.Direction.CW);a.moveTo(-5,-5);a.lineTo(-5,-7);a.quadTo(-5,-10,-2,-10);a.lineTo(7,-10);a.quadTo(10,-10,10,-7);a.lineTo(10,2);a.quadTo(10,5,7,5);a.lineTo(5,5);break;
 case "fullscreen":a.moveTo(-10,-3);a.lineTo(-10,-10);a.lineTo(-3,-10);a.moveTo(3,-10);a.lineTo(10,-10);a.lineTo(10,-3);a.moveTo(10,3);a.lineTo(10,10);a.lineTo(3,10);a.moveTo(-3,10);a.lineTo(-10,10);a.lineTo(-10,3);break;
 case "shield":a.moveTo(0,-10);a.lineTo(8,-6);a.lineTo(8,1);a.quadTo(7,7,0,10);a.quadTo(-7,7,-8,1);a.lineTo(-8,-6);a.close();a.moveTo(-4,0);a.lineTo(-1,3);a.lineTo(4,-3);break;
 case "leaf":a.moveTo(-7,8);a.quadTo(-10,-5,9,-9);a.quadTo(10,9,-7,8);a.moveTo(-9,10);a.lineTo(4,-4);break;
 case "moon":a.moveTo(3,-9);a.cubicTo(-9,-12,-14,5,-3,9);a.cubicTo(2,11,8,7,9,3);a.cubicTo(-1,6,-5,-4,3,-9);a.close();break;
 case "wallpaper":a.addRoundRect(-10,-8,10,8,3,3,android.graphics.Path.Direction.CW);a.addCircle(4,-3,1.8f,android.graphics.Path.Direction.CW);a.moveTo(-9,5);a.lineTo(-3,-2);a.lineTo(3,5);a.moveTo(1,3);a.lineTo(5,0);a.lineTo(10,5);break;
 case "refresh":a.addArc(-8,-8,8,8,-40,300);a.moveTo(8,-9);a.lineTo(8,-2);a.lineTo(1,-2);break;
 case "bookmark-add":a.moveTo(-7,-9);a.lineTo(3,-9);a.lineTo(3,9);a.lineTo(-2,5);a.lineTo(-7,9);a.close();a.moveTo(6,-2);a.lineTo(12,-2);a.moveTo(9,-5);a.lineTo(9,1);break;
 case "bookmark":a.moveTo(-7,-9);a.lineTo(7,-9);a.lineTo(7,9);a.lineTo(0,4);a.lineTo(-7,9);a.close();break;
 case "history":a.addArc(-8,-8,8,8,205,315);a.moveTo(-10,-8);a.lineTo(-10,-2);a.lineTo(-4,-2);a.moveTo(0,-5);a.lineTo(0,0);a.lineTo(4,3);break;
 case "settings":for(int i=0;i<32;i++){double ang=i*Math.PI/16-Math.PI/2;float rad=i%4==0||i%4==3?7.2f:9.5f;float x=(float)Math.cos(ang)*rad,y=(float)Math.sin(ang)*rad;if(i==0)a.moveTo(x,y);else a.lineTo(x,y);}a.close();a.addCircle(0,0,3.2f,android.graphics.Path.Direction.CW);break;
 case "tab-count":a.addRoundRect(-10,-10,10,10,4,4,android.graphics.Path.Direction.CW);break;case "download":a.moveTo(0,-10);a.lineTo(0,4);a.moveTo(-5,-1);a.lineTo(0,4);a.lineTo(5,-1);a.moveTo(-9,5);a.lineTo(-9,9);a.lineTo(9,9);a.lineTo(9,5);break;case "exit":a.moveTo(0,-9);a.lineTo(-8,-9);a.lineTo(-8,9);a.lineTo(0,9);a.moveTo(-2,0);a.lineTo(10,0);a.moveTo(5,-5);a.lineTo(10,0);a.lineTo(5,5);break;case "trash":a.moveTo(-9,-5);a.lineTo(9,-5);a.moveTo(-4,-5);a.lineTo(-4,-9);a.lineTo(4,-9);a.lineTo(4,-5);a.moveTo(-7,-5);a.lineTo(-6,9);a.lineTo(6,9);a.lineTo(7,-5);a.moveTo(-2,-1);a.lineTo(-2,5);a.moveTo(2,-1);a.lineTo(2,5);break;
 default:a.moveTo(-9,0);a.lineTo(9,0);a.moveTo(2,-7);a.lineTo(9,0);a.lineTo(2,7);}}
 public void draw(android.graphics.Canvas c){c.save();c.translate(getBounds().exactCenterX(),getBounds().exactCenterY());float scale=dp(24)/24f;c.scale(scale,scale);p.setColor(teal);c.drawPath(path,p);c.restore();}
 public void setAlpha(int a){} public void setColorFilter(android.graphics.ColorFilter f){} public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
 String css(int c){return String.format(java.util.Locale.US,"#%06x",c&0xffffff);}
 String esc(String s){return android.text.TextUtils.htmlEncode(s);}
 QuickAccess quickAccess;
 QuickAccess quick(){if(quickAccess==null)quickAccess=new QuickAccess(this);return quickAccess;}
 String shortcuts(){return quick().html();}
 void editQuick(){quick().show(false);}
  boolean amoled(){return bg==Color.BLACK;}
 int accentText(){return amoled()?0xff50c8c7:teal;}
 int dialogTheme(){return amoled()?R.style.AvroraDialogAmoled:R.style.AvroraDialog;}
 LinearLayout sheet(Dialog d,String title){return sheet(d,title,null);}
 LinearLayout sheet(Dialog d,String title,Runnable back){return sheet(d,title,back,true);}
 LinearLayout sheet(Dialog d,String title,Runnable back,boolean scroll){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(20),dp(14),dp(20),dp(20));l.setBackground(rounded(panel,24));TextView h=new TextView(this);h.setText(title);h.setTextColor(accentText());h.setTextSize(22);h.setPadding(0,dp(8),0,dp(14));if(back==null){l.addView(h);}else{
     LinearLayout header=row();header.setBackgroundColor(Color.TRANSPARENT);header.setGravity(Gravity.CENTER_VERTICAL);
     header.addView(h,new LinearLayout.LayoutParams(0,-2,1));
     Button previous=button("‹",()->{d.dismiss();back.run();});previous.setContentDescription("Назад в предыдущий раздел");
     LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(44),dp(44));bp.leftMargin=dp(8);header.addView(previous,bp);l.addView(header,new LinearLayout.LayoutParams(-1,-2));
     d.setOnKeyListener((dialog,key,event)->{if(key==KeyEvent.KEYCODE_BACK){if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled()){d.dismiss();back.run();}return true;}return false;});
 }if(scroll){ScrollView sc=new ScrollView(this);sc.addView(l);d.setContentView(sc);}else d.setContentView(l);Window win=d.getWindow();if(win!=null){win.setBackgroundDrawableResource(android.R.color.transparent);win.setGravity(Gravity.BOTTOM);win.setLayout(-1,-2);win.setWindowAnimations(android.R.style.Animation_Dialog);}d.setOnShowListener(dialog->{if(fullScreen)applyFullScreen(d.getWindow(),true);});return l;}
 void action(LinearLayout l,String label,Runnable r){Button v=button(label,r);v.setTextSize(16);v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));lp.bottomMargin=dp(4);l.addView(v,lp);}
 void closeTab(Tab old){int index=pages.indexOf(old);if(index<0)return;if(old==current){settleTabAnimation(active);frame.removeAllViews();current=null;active=null;}pages.remove(old);previews.remove(old);release(old);if(pages.isEmpty())newTab();else if(current==null){select(pages.get(Math.min(index,pages.size()-1)));if(sessionSaveQueued)saveSession();}else{tabs.setText(""+pages.size());saveSession();}}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 android.graphics.drawable.RippleDrawable chromeRipple(){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2255d6d5),null,rounded(Color.WHITE,24));}
 Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);if("‹›⌂☰→".contains(s)&&s.length()==1){b.setText("");b.setCompoundDrawables(null,null,null,null);b.setForeground(new Glyph(s));}b.setTextColor(accentText());b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3355d6d5),rounded(panel,14),null));b.setTextSize(20);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(10),0,dp(10),0);b.setOnClickListener(v->r.run());return b;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setBackgroundColor(bg);return l;}
 public void onCreate(Bundle b){activityStarted=SystemClock.elapsedRealtime();super.onCreate(b);WebView.setWebContentsDebuggingEnabled(false);AvroraUpdater.warnIfUnofficial(this);if(Build.VERSION.SDK_INT>=33)unregisterSystemBack=SystemBackApi33.register(this);prefs=getSharedPreferences("avrora",0);sessionVault=new SessionVault(prefs,SESSION);journalVault=new JournalVault(prefs);if(!journalVault.hasEncryptedSnapshot())initializeJournal();recordHistory=prefs.getBoolean("privacy_record_history",true);cleanEnteredLinks=prefs.getBoolean("privacy_clean_links",false);antiFingerprint=prefs.getBoolean("privacy_anti_fingerprint",false);allowSiteFiles=prefs.getBoolean("privacy_site_files",true);blockedFileOrigins=SitePermissionPolicy.normalized(prefs.getStringSet("privacy_blocked_file_origins",Collections.emptySet()));acceptSiteCookies=prefs.getBoolean("privacy_accept_cookies",true);CookieManager.getInstance().setAcceptCookie(acceptSiteCookies);autoCleanEnabled=prefs.getBoolean("privacy_auto_clean",false);autoCleanMask=AutoCleanPolicy.sanitize(prefs.getInt("privacy_auto_mask",0));loadExtraShieldHosts();siteDisabled=SiteProtection.decode(prefs.getStringSet("shield_site_disabled",Collections.emptySet()));int theme=prefs.getInt("theme",0);if(theme==1){theme=0;prefs.edit().putInt("theme",0).apply();}if(theme==2){bg=Color.BLACK;panel=0xff080d0f;line=0xff182326;fg=0xffe4edef;}shield=prefs.getBoolean("shield",true);shieldPopups=prefs.getBoolean("shield_popups",true);shieldCosmetic=prefs.getBoolean("shield_cosmetic",true);shieldExceptions=Collections.unmodifiableSet(new HashSet<>(prefs.getStringSet("shield_exceptions",Collections.emptySet())));eco=prefs.getBoolean("eco",true);initEcoProfile();dynamicNavigation=prefs.getBoolean("dynamic_navigation",true);fullScreen=prefs.getBoolean("full_screen",false);getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bg));getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);setContentView(root);getWindow().getDecorView().setSystemUiVisibility(0);root.setOnApplyWindowInsetsListener((v,insets)->{
     boolean keyboard=false,barsVisible=false;
     if(Build.VERSION.SDK_INT>=30){
         int types=WindowInsets.Type.displayCutout()|WindowInsets.Type.ime()|(fullScreen?WindowInsets.Type.captionBar():WindowInsets.Type.systemBars());
         android.graphics.Insets a=insets.getInsets(types);
         keyboard=insets.isVisible(WindowInsets.Type.ime());
         barsVisible=insets.isVisible(WindowInsets.Type.statusBars())||insets.isVisible(WindowInsets.Type.navigationBars());
         setBrowserPadding(v,a.left,a.top,a.right,a.bottom);
     }else{
         int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
         keyboard=bottom>insets.getStableInsetBottom()+dp(80);
         int flags=getWindow().getDecorView().getSystemUiVisibility();
         barsVisible=(flags&View.SYSTEM_UI_FLAG_FULLSCREEN)==0||(flags&View.SYSTEM_UI_FLAG_HIDE_NAVIGATION)==0;
         if(fullScreen){
             left=top=right=0;if(!keyboard)bottom=0;
             if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
                 DisplayCutout cutout=insets.getDisplayCutout();left=cutout.getSafeInsetLeft();top=cutout.getSafeInsetTop();right=cutout.getSafeInsetRight();bottom=Math.max(bottom,cutout.getSafeInsetBottom());
             }
         }
         setBrowserPadding(v,left,top,right,bottom);
     }
     if(keyboard&&dynamicChrome!=null)dynamicChrome.showImmediately();
     if(fullScreen&&barsVisible&&!keyboard)scheduleFullscreenRehide();else cancelFullscreenRehide();
     return insets;
 });if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);getWindow().getInsetsController().setSystemBarsAppearance(0,24);}if(Build.VERSION.SDK_INT>=29){getWindow().setStatusBarContrastEnforced(false);getWindow().setNavigationBarContrastEnforced(false);}applyFullScreen(getWindow(),fullScreen);root.requestApplyInsets();
 // Compact oval glass chrome: a single, uniform outline and independent icon opacity.
 int chromeColor=theme==2?0xb3040607:0xb314212b;
 int chromeOutline=theme==2?0x4055d6d5:0x5055d6d5;
 bar=row();bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(2),0,dp(2),0);
 android.graphics.drawable.GradientDrawable field=rounded(chromeColor,28);field.setStroke(dp(1),chromeOutline);bar.setBackground(field);
 address=new AddressField(this);address.setSingleLine(true);address.setTextColor(fg);address.setHintTextColor(muted);address.setHint("Адрес или поиск");address.setTextSize(15);address.setBackgroundColor(Color.TRANSPARENT);address.setPadding(dp(2),0,dp(2),0);address.setInputType(17);address.setImeOptions(EditorInfo.IME_ACTION_GO);
 android.widget.ImageButton attach=new android.widget.ImageButton(this);attach.setForeground(new Glyph("+"));attach.setBackground(chromeRipple());attach.setContentDescription("Прикрепить фотографию");attach.setOnClickListener(v->imageSearchMenu());bar.addView(attach,new LinearLayout.LayoutParams(dp(48),-1));
 bar.addView(address,new LinearLayout.LayoutParams(0,-1,1));
 android.widget.ImageButton mic=new android.widget.ImageButton(this);mic.setForeground(new Glyph("mic"));mic.setBackground(chromeRipple());mic.setContentDescription("Голосовой поиск");mic.setOnClickListener(v->voiceSearch());bar.addView(mic,new LinearLayout.LayoutParams(dp(48),-1));
 Button goButton=button("→",()->goEntered(address.getText().toString()));goButton.setBackground(chromeRipple());goButton.setContentDescription("Перейти");bar.addView(goButton,new LinearLayout.LayoutParams(dp(48),-1));
 LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(48));bp.setMargins(dp(10),dp(3),dp(10),dp(3));root.addView(bar,bp);
 address.setOnEditorActionListener((v,action,event)->{
     if(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER){if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())goEntered(address.getText().toString());return true;}
     if(action==EditorInfo.IME_ACTION_GO||action==EditorInfo.IME_ACTION_DONE||action==EditorInfo.IME_ACTION_SEARCH){goEntered(address.getText().toString());return true;}return false;
 });progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));progress.setVisibility(View.INVISIBLE);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(2)));frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));LinearLayout nav=row();nav.setPadding(dp(6),0,dp(6),0);nav.setGravity(Gravity.CENTER_VERTICAL);android.graphics.drawable.GradientDrawable navBg=rounded(chromeColor,28);navBg.setStroke(dp(1),chromeOutline);nav.setBackground(navBg);nav.addView(button("‹",()->navigateBack()),new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("›",()->{if(active!=null&&active.canGoForward()){clearSecurityError(current);if(current!=null)current.homeRequested=false;active.goForward();}}),new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("⌂",()->home()),new LinearLayout.LayoutParams(0,dp(48),1));tabs=button("1",()->tabMenu());tabs.setTextSize(14);tabs.setPadding(0,0,0,0);tabs.setForeground(new Glyph("tab-count"));nav.addView(tabs,new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("☰",()->menu()),new LinearLayout.LayoutParams(0,dp(48),1));for(int i=0;i<nav.getChildCount();i++){View v=nav.getChildAt(i);v.setBackground(chromeRipple());v.setContentDescription(new String[]{"Назад","Вперёд","Главная","Вкладки","Меню"}[i]);}LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.setMargins(dp(10),dp(2),dp(10),dp(9));root.addView(nav,np);dynamicChrome=new DynamicChrome(this,bar,nav);address.setOnFocusChangeListener((view,focused)->{if(focused&&dynamicChrome!=null)dynamicChrome.showImmediately();});restoreSession();measureFirstLayout();}
 
 boolean secureUrl(String u){return BrowserSecurity.validHttps(u);}
 String safeUrl(String u){return secureUrl(u)?u:"";}
 private SessionVault sessionVault;
 private boolean sessionVaultWarning;
 private void warnSessionVault(){
     if(sessionVaultWarning)return;
     sessionVaultWarning=true;
     Toast.makeText(this,"Не удалось открыть или защитить сохранённую сессию. Старые данные не удалены.",Toast.LENGTH_LONG).show();
 }
 private boolean sessionSaveQueued,viewportSaveQueued;
 private long lastViewportScrollAt;
 private final Runnable sessionSaveTask=()->{sessionSaveQueued=false;saveSession();};
 private final Runnable viewportSaveTask=new Runnable(){@Override public void run(){viewportSaveQueued=false;if(destroying||restoring)return;long delay=DevicePerformancePolicy.viewportIdleDelay(stopped);long remaining=delay-(SystemClock.elapsedRealtime()-lastViewportScrollAt);if(remaining>0){viewportSaveQueued=true;root.postDelayed(this,remaining);return;}scheduleSessionSave();}};
 private void scheduleViewportSave(){if(root==null||destroying||restoring)return;lastViewportScrollAt=SystemClock.elapsedRealtime();if(viewportSaveQueued)return;viewportSaveQueued=true;root.postDelayed(viewportSaveTask,DevicePerformancePolicy.viewportIdleDelay(stopped));}
 void scheduleSessionSave(){if(restoring||destroying||current==null||root==null||sessionSaveQueued)return;sessionSaveQueued=true;root.postDelayed(sessionSaveTask,DevicePerformancePolicy.sessionSaveDelay(stopped));}
 void saveSession(){if(root!=null){root.removeCallbacks(sessionSaveTask);root.removeCallbacks(viewportSaveTask);}sessionSaveQueued=false;viewportSaveQueued=false;if(restoring||destroying||current==null||(exitCleaning&&active==null))return;try{org.json.JSONArray a=new org.json.JSONArray();HashMap<String,String> checked=new HashMap<>();for(Tab t:pages){if(t.viewportDirty&&t.web!=null)captureViewport(t,t.web);org.json.JSONObject o=new org.json.JSONObject();o.put("url",restoredUrl(t.url,checked));o.put("id",t.id);o.put("opener",t.openerId);o.put("back",new org.json.JSONArray(sessionHistory(t)));o.put("title",t.title==null?"":t.title.substring(0,Math.min(200,t.title.length())));boolean viewportValid=t.url.equals(t.viewportUrl);o.put("scroll_x",viewportValid?TabViewport.clamp(t.viewportX):0);o.put("scroll_y",viewportValid?TabViewport.clamp(t.viewportY):0);a.put(o);}String serialized=a.toString();int selected=pages.indexOf(current);sessionVault.save(serialized,selected);}catch(Exception e){warnSessionVault();}}
 private String restoredUrl(String raw,HashMap<String,String> checked){
     String value=checked.get(raw);
     if(value==null){value=safeUrl(raw);checked.put(raw,value);}
     return value;
 }
 void restoreSession(){
     restoring=true;
     long started=SystemClock.elapsedRealtime();
     int storedSelection=prefs.getInt("session_selected",0),selected=-1;
     try{
         org.json.JSONArray a=new org.json.JSONArray(sessionVault.read());
         // URLs shared by restored tabs and their back stacks need validation only once.
         HashMap<String,String> checked=new HashMap<>();
         for(int i=0;i<Math.min(MAX_TABS,a.length());i++){
             org.json.JSONObject o=a.optJSONObject(i);if(o==null)continue;
             Tab t=new Tab(restoredUrl(o.optString("url",""),checked),o.optString("title",""));
             String id=o.optString("id","");if(!id.isEmpty()&&id.length()<=64)t.id=id;
             t.openerId=o.optString("opener","");
             t.viewportX=TabViewport.clamp(o.optInt("scroll_x",0));t.viewportY=TabViewport.clamp(o.optInt("scroll_y",0));t.viewportUrl=t.url;t.viewportPending=TabViewport.hasPosition(t.viewportX,t.viewportY);
             org.json.JSONArray history=o.optJSONArray("back");
             if(history!=null)for(int k=Math.max(0,history.length()-20);k<history.length();k++){
                 String url=restoredUrl(history.optString(k,""),checked);
                 if(!url.isEmpty())t.archivedBack.add(url);
             }
             t.lastKnownBack.addAll(t.archivedBack);
             if(i==storedSelection)selected=pages.size();
             pages.add(t);
         }
     }catch(Exception e){pages.clear();selected=-1;warnSessionVault();}
     if(pages.isEmpty())pages.add(new Tab());
     int index=selected>=0?selected:Math.max(0,Math.min(pages.size()-1,storedSelection));
     restoredTabCount=pages.size();restoreMetadataMs=SystemClock.elapsedRealtime()-started;
     // Only the selected tab creates a WebView. Background tabs stay as metadata.
     try{select(pages.get(index));}finally{restoring=false;}
     scheduleSessionSave();
 }
 void newTab(){if(pages.size()>=MAX_TABS){Toast.makeText(this,"Открыто 40 вкладок. Закройте ненужные.",Toast.LENGTH_SHORT).show();return;}Tab t=new Tab();pages.add(t);select(t);}
 WebView createWeb(final Tab t){long creationStarted=SystemClock.elapsedRealtime();WebView w=new PullRefreshWebView(this);t.web=w;t.webPaused=false;t.cosmeticBackground=false;t.cosmeticPolicy=-1;t.cosmeticGeneration=-1L;t.cosmeticUrl="";w.setBackgroundColor(bg);t.webBackground=bg;w.setOnScrollChangeListener((View view,int x,int y,int oldX,int oldY)->{
     // The scroll callback is on the frame-critical path: defer URL and scale queries.
     if(t.web!=w||t.viewportPending||t.url.isEmpty()||t.homeRequested||!t.loadCommitted||t.rendererLost||!t.securityError.isEmpty())return;
     t.viewportDirty=true;scheduleViewportSave();
 });WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setGeolocationEnabled(false);if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);s.setCacheMode(WebSettings.LOAD_DEFAULT);CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
 configureFingerprint(t);
 w.setWebViewClient(new WebViewClient(){
 public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(r.isForMainFrame()&&v==active&&t==current&&t.url.isEmpty()&&"avrora://quick".equals(r.getUrl().toString())){editQuick();return true;}if(r.isForMainFrame()&&blockRiskyNavigation(t,v,r.getUrl().toString(),r.hasGesture(),Build.VERSION.SDK_INT>=24&&r.isRedirect()))return true;if(r.isForMainFrame()&&handlePlayNavigation(t,v,r.getUrl().toString(),r.hasGesture(),Build.VERSION.SDK_INT>=24&&r.isRedirect()))return true;if(r.isForMainFrame()&&!secureUrl(r.getUrl().toString())){linkSecurityStats.record(LinkSecurityStats.Event.UNSUPPORTED_LINK);unsafeBlocked.incrementAndGet();if(v==active)securityNotice("Небезопасный переход заблокирован");return true;}if(r.isForMainFrame()){
     if(t.web==v&&!destroying&&sitePopups(t.url)&&ShieldRules.blockedRedirect(t.url,r.getUrl().toString(),r.hasGesture())){
         redirectBlocked.incrementAndGet();
         if(v==active)securityNotice("Рекламное перенаправление заблокировано");
         return true;
     }
     t.homeRequested=false;
 }return !r.isForMainFrame()&&!"https".equals(r.getUrl().getScheme());} @Override public boolean shouldOverrideUrlLoading(WebView v,String url){if(v==active&&t==current&&t.url.isEmpty()&&"avrora://quick".equals(url)){editQuick();return true;}if(blockRiskyNavigation(t,v,url,false,false))return true;if(handlePlayNavigation(t,v,url,false,true))return true;if(!secureUrl(url)){linkSecurityStats.record(LinkSecurityStats.Event.UNSUPPORTED_LINK);return true;}t.homeRequested=false;return false;}
 public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
     Uri uri=r.getUrl();
     if(!BrowserSecurity.allowedResourceScheme(uri.getScheme())){
         return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
     }
     if(r.isForMainFrame())return null;
     if(!shouldFilterRequests(t)){networkDiagnostics.bypassed();return null;}
     ShieldRules.ResourcePolicy policy=ShieldRules.resourcePolicy(uri.getHost(),extraShieldHosts);
     if(policy==ShieldRules.ResourcePolicy.ALLOW){networkDiagnostics.allowed();return null;}
     if(policy==ShieldRules.ResourcePolicy.BLOCK||ShieldRules.blockedResource(policy,uri.getPath())){
         networkDiagnostics.blocked();
         return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
     }
     networkDiagnostics.allowed();
     return null;
 }
 @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,android.net.http.SslError error){handler.cancel();unsafeBlocked.incrementAndGet();if(t.web==v&&!destroying){String failed=error.getUrl();if(sameSecurityUrl(failed,t.url))blockPage(t,v,failed,"Не удалось установить безопасное соединение",sslReason(error.getPrimaryError()));}}
 @Override public void onSafeBrowsingHit(WebView v,WebResourceRequest request,int threatType,SafeBrowsingResponse callback){if(Build.VERSION.SDK_INT>=27)callback.backToSafety(false);unsafeBlocked.incrementAndGet();if(t.web==v&&!destroying){if(request.isForMainFrame())blockPage(t,v,request.getUrl().toString(),"Опасный сайт заблокирован","Системная проверка безопасности обнаружила потенциально опасную страницу.");}}
 public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(t.web!=v||destroying||exitCleaning)return;boolean keepViewport=t.viewportPending&&url!=null&&url.equals(t.viewportUrl)&&url.equals(t.url);if(!keepViewport)clearViewport(t);t.sessionHistoryValid=false;if(secureUrl(url)){if(t.homeRequested||!t.securityError.isEmpty())return;t.navigationTiming.started(url,SystemClock.elapsedRealtime());if(v==fileOwner)cancelWebFile();if(t==photoTab&&!imageSearchPage(url))clearSearchPhoto();t.navigationGeneration++;if(photoSearch!=null)photoSearch.cancelIfOwnerChanged();t.url=url;t.title="";t.loadStarted=SystemClock.elapsedRealtime();t.loadCommitted=false;t.visiblePageMs=-1L;t.finishedPageMs=-1L;if(v==active){revealChrome();updateBackdrop(t.showingHome);if(dynamicChrome!=null)dynamicChrome.pageChanged();setAddressText(url,false);}scheduleSessionSave();}else if(t.url.isEmpty()&&v==active)updateBackdrop(true);}
 public void doUpdateVisitedHistory(WebView v,String url,boolean reload){if(t.web!=v||destroying||!t.securityError.isEmpty())return;t.sessionHistoryValid=false;if(secureUrl(url)){if(t.homeRequested)return;if(!url.equals(t.url))clearViewport(t);t.url=url;if(v==active)setAddressText(url,false);scheduleSessionSave();}else if(url!=null&&(url.startsWith("data:")||url.equals("about:blank"))&&t.url.isEmpty()){t.url="";t.title="";t.showingHome=true;if(v==active){revealChrome();updateBackdrop(true);setAddressText("",false);}scheduleSessionSave();}}
 public void onPageCommitVisible(WebView v,String url){if(t.web==v&&!destroying&&t.securityError.isEmpty()&&secureUrl(url)&&url.equals(t.url)){t.sessionHistoryValid=false;if(t.resetNativeBack){v.clearHistory();t.resetNativeBack=false;scheduleSessionSave();}recordPageTiming(t,false);finishHomeTransition(t,v);BlobCapture.install(v);applyShieldCosmetics(t,v);}}
 public void onPageFinished(WebView v,String url){if(t.web!=v||destroying||exitCleaning||!t.securityError.isEmpty())return;if(secureUrl(url)){if(t.homeRequested||!url.equals(t.url))return;t.sessionHistoryValid=false;recordPageTiming(t,true);if(t.resetNativeBack){v.clearHistory();t.resetNativeBack=false;}BlobCapture.install(v);applyShieldCosmetics(t,v);t.title=v.getTitle()==null?"":v.getTitle();recordVisit(url,t.title);if(t.showingHome){final long generation=t.navigationGeneration;v.postVisualStateCallback(generation,new WebView.VisualStateCallback(){@Override public void onComplete(long id){if(t.web==v&&!destroying&&t.navigationGeneration==id&&url.equals(t.url))finishHomeTransition(t,v);}});}}if(secureUrl(url)&&url.equals(t.url))restoreViewport(t,v,url);if(v==active&&(secureUrl(url)||t.url.isEmpty())){updateBackdrop(t.url.isEmpty()||t.showingHome);setAddressText(t.url,false);}scheduleSessionSave();}
 public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){if(t.web==v&&request.isForMainFrame()&&request.getUrl().toString().equals(t.url))t.loadStarted=-1L;if(t.web==v&&!destroying&&request.isForMainFrame()&&error.getErrorCode()==WebViewClient.ERROR_FAILED_SSL_HANDSHAKE){blockPage(t,v,request.getUrl().toString(),"Не удалось установить безопасное соединение","Не удалось завершить защищённое соединение HTTPS.");return;}if(t.web==v&&!destroying&&request.isForMainFrame()&&request.getUrl().toString().equals(t.url)&&t.showingHome){final long generation=t.navigationGeneration;v.postVisualStateCallback(generation,new WebView.VisualStateCallback(){@Override public void onComplete(long id){if(t.web==v&&!destroying&&t.navigationGeneration==id)finishHomeTransition(t,v);}});}}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){return recoverRenderer(t,v);}
 });
 w.setDownloadListener((url,userAgent,contentDisposition,mimeType,contentLength)->{if(t.web==w&&w==active&&!destroying)downloads().offer(w,url,userAgent,contentDisposition,mimeType,contentLength);});
 w.setWebChromeClient(new WebChromeClient(){@Override public void onPermissionRequest(PermissionRequest request){request.deny();}@Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback callback){callback.invoke(origin,false,false);}@Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message resultMsg){return openPopup(t,v,gesture,resultMsg);}@Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){return chooseWebFile(v,cb,params);}public void onProgressChanged(WebView v,int p){if(!stopped&&!destroying&&t.web==v&&v==active&&t.securityError.isEmpty()){if(progress.getProgress()!=p)progress.setProgress(p);int visibility=p==100?View.INVISIBLE:View.VISIBLE;if(progress.getVisibility()!=visibility)progress.setVisibility(visibility);}}public void onReceivedTitle(WebView v,String title){if(!destroying&&t.web==v&&t.securityError.isEmpty()&&secureUrl(t.url)&&title!=null){if(!title.equals(t.title)){t.title=title;scheduleSessionSave();}}}});if(firstWebCreationMs<0)firstWebCreationMs=SystemClock.elapsedRealtime()-creationStarted;return w;}
 boolean recoverRenderer(Tab t,WebView v){
     if(t.web!=v)return true;
     boolean wasActive=t==current;rendererStops++;
     // A terminated WebView must not be queried, stopped, or reused.
     if(v==fileOwner){fileCallback=null;fileOwner=null;fileOrigin=null;}
     if(t==photoTab)clearSearchPhoto();
     t.archivedBack.clear();t.archivedBack.addAll(t.lastKnownBack);
     t.fingerprintScript=null;t.web=null;t.pageFilter=null;t.cosmeticUrl="";t.cosmeticPolicy=-1;t.cosmeticGeneration=-1L;t.navigationTiming.reset();t.sessionHistoryValid=false;t.loadStarted=-1L;t.resetNativeBack=false;t.showingHome=false;t.navigationGeneration++;
     previews.remove(t);t.previewGeneration=-1L;
     t.rendererLost=!t.url.isEmpty()&&t.securityError.isEmpty();
     if(wasActive){frame.removeAllViews();securityPanel=null;active=null;progress.setVisibility(View.INVISIBLE);}
     android.view.ViewParent parent=v.getParent();
     if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(v);
     v.destroy();
     if(!destroying){
         // Defer creating a replacement until other views sharing the old renderer are detached.
         if(wasActive&&!exitCleaning)root.post(()->{if(!destroying&&!exitCleaning&&current==t&&active==null&&pages.contains(t))select(t);});
         scheduleSessionSave();
     }
     return true;
 }
 View securityPanel;
 boolean sameSecurityUrl(String a,String b){if(a==null||b==null)return false;try{return Uri.parse(a).buildUpon().fragment(null).build().equals(Uri.parse(b).buildUpon().fragment(null).build());}catch(RuntimeException e){return false;}}
 String sslReason(int code){switch(code){
     case android.net.http.SslError.SSL_EXPIRED:return "Срок действия сертификата сайта истёк.";
     case android.net.http.SslError.SSL_NOTYETVALID:return "Сертификат ещё не действует. Проверьте дату и время устройства.";
     case android.net.http.SslError.SSL_IDMISMATCH:return "Сертификат не соответствует адресу сайта.";
     case android.net.http.SslError.SSL_UNTRUSTED:return "Сертификат выдан недоверенным центром.";
     case android.net.http.SslError.SSL_DATE_INVALID:return "Дата сертификата недействительна. Проверьте дату и время устройства.";
     default:return "Не удалось подтвердить подлинность сертификата сайта.";
 }}
 void blockPage(Tab t,WebView v,String url,String title,String detail){
     if(t.web!=v||destroying||!secureUrl(url))return;
     if(!t.securityError.isEmpty())return;
     clearViewport(t);t.navigationTiming.reset();t.sessionHistoryValid=false;t.loadStarted=-1L;t.securityError=title;t.securityDetail=detail;t.securityUrl=url;t.url=url;t.title="Защита AVRORA";t.showingHome=false;t.navigationGeneration++;
     v.stopLoading();if(t==current&&v==active)showSecurityPanel(t);saveSession();
 }
 void removeSecurityPanel(){if(securityPanel!=null){frame.removeView(securityPanel);securityPanel=null;}if(active!=null)active.setVisibility(View.VISIBLE);}
 void clearSecurityError(Tab t){if(t==null)return;t.navigationTiming.reset();t.rendererLost=false;t.securityError="";t.securityDetail="";t.securityUrl="";if(t==current)removeSecurityPanel();}
 void showSecurityPanel(Tab t){
     revealChrome();
     if(t!=current||active==null||t.securityError.isEmpty()&&!t.rendererLost)return;
     removeSecurityPanel();active.setVisibility(View.INVISIBLE);updateBackdrop(false);progress.setVisibility(View.INVISIBLE);setAddressText(t.rendererLost?t.url:t.securityUrl,true);
     ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
     LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER);body.setPadding(dp(24),dp(24),dp(24),dp(24));
     LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER_HORIZONTAL);card.setPadding(dp(20),dp(24),dp(20),dp(20));
     android.graphics.drawable.GradientDrawable surface=rounded(panel,24);surface.setStroke(dp(1),line);card.setBackground(surface);
     TextView brand=label(t.rendererLost?"A V R O R A  ·  R E C O V E R Y":"A V R O R A  ·  S H I E L D",12,teal);brand.setGravity(Gravity.CENTER);card.addView(brand);
     ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.logo);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(64),dp(64));ip.topMargin=dp(18);ip.bottomMargin=dp(16);card.addView(icon,ip);
     TextView heading=label(t.rendererLost?"Вкладка приостановлена":t.securityError,21,fg);heading.setGravity(Gravity.CENTER);heading.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);card.addView(heading,new LinearLayout.LayoutParams(-1,-2));
     TextView host=label(shieldHost(t.rendererLost?t.url:t.securityUrl),14,teal);host.setGravity(Gravity.CENTER);host.setPadding(0,dp(8),0,dp(8));card.addView(host);
     TextView detail=label(t.rendererLost?"Процесс страницы остановлен. Адрес вкладки и сохранённая история остались.":"".concat(t.securityDetail).concat("\n\nAVRORA остановила загрузку для вашей безопасности."),14,muted);detail.setGravity(Gravity.CENTER);detail.setPadding(0,0,0,dp(16));card.addView(detail,new LinearLayout.LayoutParams(-1,-2));
     Button back=button("Вернуться назад",()->{if(t==current)navigateBack();});back.setTextSize(15);card.addView(back,new LinearLayout.LayoutParams(-1,dp(48)));
     Button retry=button(t.rendererLost?"Восстановить страницу":"Повторить попытку",()->{if(t==current)retrySecurityPage();});retry.setTextSize(15);card.addView(retry,new LinearLayout.LayoutParams(-1,dp(48)));
     Button start=button("На домашнюю страницу",()->{if(t==current)home();});start.setTextSize(15);card.addView(start,new LinearLayout.LayoutParams(-1,dp(48)));
     body.addView(card,new LinearLayout.LayoutParams(-1,-2));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));securityPanel=scroll;frame.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
 }
 void retrySecurityPage(){if(current!=null&&current.rendererLost){go(current.url);}else if(current!=null&&!current.securityError.isEmpty()){String url=current.securityUrl;go(url);}else if(current!=null&&current.url.isEmpty())home();else if(active!=null){if(current!=null)current.navigationTiming.reset();active.reload();}}
 void securityNotice(String text){long now=SystemClock.elapsedRealtime();if(lastSecurityNotice!=0&&now-lastSecurityNotice<3000)return;lastSecurityNotice=now;Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
 boolean shieldFor(String url){return shield&&!shieldExceptions.contains(shieldHost(url));}
 private boolean sitePopups(String url){return SiteProtection.enabled(shield&&shieldPopups,shieldExceptions,siteDisabled,shieldHost(url),SiteProtection.POPUPS);}
 private void changeSiteFeature(String host,int feature,boolean on){
     siteDisabled=SiteProtection.changed(siteDisabled,host,feature,on);
     prefs.edit().putStringSet("shield_site_disabled",SiteProtection.encode(siteDisabled)).apply();
     if(feature==SiteProtection.COSMETIC&&current!=null&&active!=null&&host.equals(shieldHost(current.url)))applyShieldCosmetics(current,active);
 }

 private boolean shouldFilterRequests(Tab t){
     if(!shield)return false;
     String url=t.url;PageFilter policy=t.pageFilter;
     if(policy==null||!url.equals(policy.url)){
         policy=new PageFilter(url,shieldHost(url),ShieldRules.filterPage(url));t.pageFilter=policy;
     }
     return policy.allowed&&SiteProtection.enabled(shield,shieldExceptions,siteDisabled,policy.host,SiteProtection.NETWORK);
 }
 String shieldHost(String url){try{return ShieldRules.host(Uri.parse(url==null?"":url).getHost());}catch(RuntimeException e){return "";}}
 String shieldOverlayScript;
 String overlayScript(){if(shieldOverlayScript!=null)return shieldOverlayScript;try{shieldOverlayScript=SecurityAssets.verifiedScript(getAssets(),"shield_overlay.js");}catch(IOException|RuntimeException e){shieldOverlayScript="";Toast.makeText(this,"Целостность скрипта Shield не подтверждена. Используйте официальный APK.",Toast.LENGTH_LONG).show();}return shieldOverlayScript;}
 private final String[] cosmeticScripts=new String[8];
 private String fingerprintSource;
 private boolean fingerprintUnavailable;
 private boolean supportsFingerprint(){
     try{return androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT);}
     catch(RuntimeException|LinkageError e){return false;}
 }
 private void configureFingerprint(Tab tab){
     if(tab.web==null||antiFingerprint==(tab.fingerprintScript!=null))return;
     try{
         if(tab.fingerprintScript!=null){tab.fingerprintScript.remove();tab.fingerprintScript=null;}
         if(!antiFingerprint)return;
         if(!supportsFingerprint()){fingerprintUnavailable=true;return;}
         if(fingerprintSource==null){
             if(fingerprintUnavailable)return;
             try{fingerprintSource=SecurityAssets.verifiedScript(getAssets(),"privacy_fingerprint.js");}
             catch(IOException|RuntimeException e){
                 fingerprintUnavailable=true;
                 Toast.makeText(this,"Целостность скрипта приватности не подтверждена.",Toast.LENGTH_LONG).show();
                 return;
             }
         }
         tab.fingerprintScript=androidx.webkit.WebViewCompat.addDocumentStartJavaScript(tab.web,fingerprintSource,Collections.singleton("*"));
     }catch(RuntimeException|LinkageError e){fingerprintUnavailable=true;}
 }
 void applyShieldCosmetics(Tab t,WebView v){applyShieldCosmetics(t,v,false);}
 private void applyShieldCosmetics(Tab t,WebView v,boolean warmSelection){
     String url=t.url;if(t.web!=v||destroying||!secureUrl(url))return;
     String host=shieldHost(url);
     boolean overlay=SiteProtection.enabled(shield&&shieldCosmetic,shieldExceptions,siteDisabled,host,SiteProtection.COSMETIC)&&ShieldRules.filterPage(url);
     boolean targeted=ShieldRules.matches(host,"zaycev.net")||ShieldRules.mailArticleHost(host);
     boolean background=stopped||t!=current;
     int policy=(overlay?2:0)|(targeted?1:0);
     int slot=policy|(background?4:0);
     long generation=t.navigationGeneration;
     // A retained document can refresh its existing filter without resending the full script.
     if(warmSelection&&overlay&&t.cosmeticPolicy==policy&&t.cosmeticGeneration==generation&&url.equals(t.cosmeticUrl)){
         v.evaluateJavascript("(function(){try{var s=window.__avroraOverlayFilter,css=document.getElementById('avrora-shield-style');if(!s||!css||!s.enabled||s.siteSpecific!=="+targeted+"||typeof s.setBackground!=='function'||typeof s.scan!=='function')return false;s.setBackground("+background+");s.scan();return true;}catch(e){return false;}})();",result->{
             if(t.web==v&&!destroying&&current==t&&t.navigationGeneration==generation&&url.equals(t.url)&&!"true".equals(result))applyShieldCosmetics(t,v,false);
         });
         return;
     }
     String js=cosmeticScripts[slot];
     if(js==null){
         String css=overlay?ShieldRules.COSMETIC_CSS:"",script=overlayScript();
         js="(function(){try{var id='avrora-shield-style',s=document.getElementById(id);if(!s){s=document.createElement('style');s.id=id;(document.head||document.documentElement).appendChild(s);}var css="+org.json.JSONObject.quote(css)+";if(s.textContent!==css)s.textContent=css;"+(script.isEmpty()?"":script+".applyFilter("+overlay+","+targeted+","+background+");")+"return true;}catch(e){return false;}})();";
         cosmeticScripts[slot]=js;
     }
     v.evaluateJavascript(js,result->{if(t.web==v&&!destroying&&t.navigationGeneration==generation&&url.equals(t.url)&&"true".equals(result)){t.cosmeticPolicy=policy;t.cosmeticGeneration=generation;t.cosmeticUrl=url;}});
 }
 boolean openPopup(Tab source,WebView view,boolean gesture,Message message){
     if(destroying||source.web!=view||view!=active||message==null||!(message.obj instanceof WebView.WebViewTransport)||pages.size()>=MAX_TABS)return false;
     if(!BrowserSecurity.allowPopup(gesture,secureUrl(source.url)&&source.securityError.isEmpty())){popupBlocked.incrementAndGet();return false;}
     long now=SystemClock.elapsedRealtime();if(sitePopups(source.url)&&now-lastPopupTime<1000){popupBlocked.incrementAndGet();return false;}lastPopupTime=now;
     Tab tab=new Tab();tab.openerId=source.id;tab.playPopupUntil=now+3000L;tab.quickRevision=quick().revision();pages.add(tab);
     WebView child=createWeb(tab);
     ((WebView.WebViewTransport)message.obj).setWebView(child);
     select(tab);message.sendToTarget();return true;
 }
 // Only hand validated Google Play app details to the official store.
 // Never launch an Intent supplied by a website or relax HTTPS resource policy.
 static String playAppId(String raw){
     if(raw==null)return null;
     if(!raw.startsWith("intent://"))return ExternalAppLink.playAppId(raw);
     ExternalAppLink.IntentTarget target=ExternalAppLink.intentTarget(raw);
     return target!=null&&"com.android.vending".equals(target.packageName)?ExternalAppLink.playAppId(target.data):null;
 }
 static boolean launchPlay(Activity activity,String id){
     if(id==null||!id.equals(ExternalAppLink.playAppId("market://details?id="+id)))return false;
     try{
         Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+id));
         intent.setPackage("com.android.vending");
         intent.addCategory(Intent.CATEGORY_BROWSABLE);
         activity.startActivity(intent);
         return true;
     }catch(ActivityNotFoundException|SecurityException e){return false;}
 }
 static ExternalAppLink externalLink(String raw){
     if(raw==null)return null;
     if(!raw.startsWith("intent://"))return ExternalAppLink.parse(raw);
     ExternalAppLink.IntentTarget target=ExternalAppLink.intentTarget(raw);
     return target==null?null:ExternalAppLink.parse(target.data);
 }
 static boolean launchExternal(Activity activity,ExternalAppLink link){
     try{
         Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(link.appUrl));
         i.setPackage(link.packageName);i.addCategory(Intent.CATEGORY_BROWSABLE);
         activity.startActivity(i);return true;
     }catch(ActivityNotFoundException|SecurityException e){return false;}
 }
 // Defer removal of an unused popup until the activity is foregrounded.
 private Tab pendingExternalPopup;
 private long pendingExternalGeneration;
 private void markExternalPopup(Tab tab){
     if(tab.url.isEmpty()&&!tab.openerId.isEmpty()){
         pendingExternalPopup=tab;pendingExternalGeneration=tab.navigationGeneration;
         root.post(this::restoreExternalPopup);
     }
 }
 private void restoreExternalPopup(){
     if(stopped||destroying||exitCleaning)return;
     Tab tab=pendingExternalPopup;
     if(tab==null)return;
     pendingExternalPopup=null;
     if(!pages.contains(tab)||!tab.url.isEmpty()||tab.navigationGeneration!=pendingExternalGeneration||!tab.securityError.isEmpty()||tab.rendererLost)return;
     Tab opener=null;
     for(Tab candidate:pages)if(candidate!=tab&&tab.openerId.equals(candidate.id)){opener=candidate;break;}
     if(current==tab&&opener!=null)select(opener);
     closeTab(tab);
 }
 private static final int EXTERNAL_INHERIT=-1,EXTERNAL_ASK=0,EXTERNAL_AUTO=1,EXTERNAL_WEB=2;
 private static final String[] EXTERNAL_APP_PACKAGES={"com.android.vending","org.telegram.messenger","com.whatsapp","com.google.android.youtube","ru.vk.store"};
 private static final String[] EXTERNAL_APP_NAMES={"Google Play","Telegram","WhatsApp","YouTube","RuStore"};
 private static final String[] EXTERNAL_MODE_LABELS={"Спрашивать","Открывать автоматически","Оставаться в браузере"};
 private int externalMode(){
     int mode=prefs.getInt("external_app_mode",EXTERNAL_ASK);
     return mode>=EXTERNAL_ASK&&mode<=EXTERNAL_WEB?mode:EXTERNAL_ASK;
 }
 private int externalAppIndex(String packageName){
     for(int i=0;i<EXTERNAL_APP_PACKAGES.length;i++)if(EXTERNAL_APP_PACKAGES[i].equals(packageName))return i;
     return -1;
 }
 private String externalAppKey(int index){return "external_app_mode_"+EXTERNAL_APP_PACKAGES[index];}
 private int externalOverride(int index){
     int mode=prefs.getInt(externalAppKey(index),"com.android.vending".equals(EXTERNAL_APP_PACKAGES[index])?EXTERNAL_AUTO:EXTERNAL_INHERIT);
     return mode>=EXTERNAL_ASK&&mode<=EXTERNAL_WEB?mode:EXTERNAL_INHERIT;
 }
 private int externalMode(String packageName){
     int index=externalAppIndex(packageName);
     int override=index<0?EXTERNAL_INHERIT:externalOverride(index);
     return override==EXTERNAL_INHERIT?externalMode():override;
 }
 private String externalOverrideLabel(int index){
     int override=externalOverride(index);
     return override==EXTERNAL_INHERIT?"Общая настройка · "+EXTERNAL_MODE_LABELS[externalMode()]:EXTERNAL_MODE_LABELS[override];
 }
 private void externalAppSettings(int index){
     if(index<0||index>=EXTERNAL_APP_NAMES.length)return;
     Dialog d=new Dialog(this);
     LinearLayout l=sheet(d,EXTERNAL_APP_NAMES[index],this::externalLinkSettings);
     l.setPadding(dp(16),dp(10),dp(16),dp(16));
     LinearLayout group=settingsGroup(l,"Открытие ссылок");
     settingsLink(group,"settings","Общая настройка",(externalOverride(index)==EXTERNAL_INHERIT?"✓ Выбрано · ":"")+EXTERNAL_MODE_LABELS[externalMode()],()->{
         prefs.edit().putInt(externalAppKey(index),EXTERNAL_INHERIT).apply();d.dismiss();externalAppSettings(index);
     });
     String[] detail={"Подтверждать переход в приложение","Только после действия пользователя","Использовать HTTPS-версию"};
     for(int i=0;i<EXTERNAL_MODE_LABELS.length;i++){
         final int mode=i;
         LinearLayout modeRow=settingsLink(group,"settings",EXTERNAL_MODE_LABELS[i],(externalOverride(index)==i?"✓ Выбрано · ":"")+detail[i],()->{
             prefs.edit().putInt(externalAppKey(index),mode).apply();d.dismiss();externalAppSettings(index);
         });
         if("com.android.vending".equals(EXTERNAL_APP_PACKAGES[index]))modeRow.setContentDescription("Google Play: "+EXTERNAL_MODE_LABELS[i]+(externalOverride(index)==i?" · Выбрано":""));
     }
     TextView note=label("Индивидуальная настройка действует только в обычном режиме.",12,muted);
     note.setPadding(dp(4),dp(12),dp(4),dp(8));l.addView(note);
     diagnosticButton(l,"Готово",false,()->{d.dismiss();externalLinkSettings();});
     d.show();d.getWindow().setLayout(-1,-2);
 }
 private void externalWebsite(Tab tab,WebView view,String url){
     final long generation=tab.navigationGeneration;
     root.post(()->{
         if(!destroying&&!stopped&&current==tab&&active==view&&tab.web==view&&tab.navigationGeneration==generation)go(url);
     });
 }
 private void externalLinkSettings(){
     Dialog d=new Dialog(this);
     LinearLayout l=sheet(d,"Внешние приложения",this::settings);
     l.setPadding(dp(16),dp(10),dp(16),dp(16));
     LinearLayout group=settingsGroup(l,"Открытие ссылок");
     String[] detail={"Подтверждать переход в приложение","Только после действия пользователя; без подтверждения","Открывать HTTPS-версию, не запускать приложения"};
     for(int i=0;i<EXTERNAL_MODE_LABELS.length;i++){
         final int mode=i;
         settingsLink(group,"settings",EXTERNAL_MODE_LABELS[i],(externalMode()==i?"✓ Выбрано · ":"")+detail[i],()->{
             prefs.edit().putInt("external_app_mode",mode).apply();d.dismiss();externalLinkSettings();
         });
     }
     LinearLayout individual=settingsGroup(l,"Отдельно для приложений");
     for(int i=0;i<EXTERNAL_APP_NAMES.length;i++){
         final int index=i;
         settingsLink(individual,"settings",EXTERNAL_APP_NAMES[i],externalOverrideLabel(i),()->{d.dismiss();externalAppSettings(index);});
     }
     LinearLayout reset=settingsGroup(l,"Управление");
     settingsLink(reset,"refresh","Сбросить индивидуальные настройки","Google Play — автоматически, остальные — общая настройка",()->{
         new AlertDialog.Builder(this).setTitle("Сбросить индивидуальные настройки?")
             .setMessage("Общий режим открытия ссылок не изменится.")
             .setNegativeButton("Отмена",null)
             .setPositiveButton("Сбросить",(dialog,which)->{
                 android.content.SharedPreferences.Editor editor=prefs.edit();
                 for(int i=0;i<EXTERNAL_APP_PACKAGES.length;i++)editor.remove(externalAppKey(i));
                 editor.apply();d.dismiss();externalLinkSettings();
             }).show();
     });
     TextView note=label("Действует в обычном режиме. В приватном окне всегда требуется подтверждение. Неизвестные схемы и фоновые запуски заблокированы.",12,muted);
     note.setPadding(dp(4),dp(12),dp(4),dp(8));l.addView(note);
     diagnosticButton(l,"Готово",false,()->{d.dismiss();settings();});
     d.show();d.getWindow().setLayout(-1,-2);
 }
 private boolean externalPromptVisible;
 private long lastExternalPrompt=-10000L;
 private boolean handleExternalNavigation(Tab tab,WebView view,String raw,boolean gesture,boolean autoAllowed){
     ExternalAppLink link=externalLink(raw);
     if(link==null)return false;
     boolean custom=!raw.startsWith("https://");
     if(!gesture)return custom;
     int mode=externalMode(link.packageName);
     if(externalPromptVisible||playPromptVisible)return custom;
     if(mode==EXTERNAL_WEB){
         if(custom)externalWebsite(tab,view,link.webUrl);
         return custom;
     }
     if(mode==EXTERNAL_AUTO&&autoAllowed){
         if(launchExternal(this,link)){markExternalPopup(tab);return true;}
         if(custom)externalWebsite(tab,view,link.webUrl);
         return custom;
     }
     long now=SystemClock.elapsedRealtime();
     if(now-lastExternalPrompt<1500L)return custom;
     lastExternalPrompt=now;externalPromptVisible=true;
     final long generation=tab.navigationGeneration;
     Runnable website=()->{
         if(!destroying&&!stopped&&current==tab&&active==view&&tab.web==view&&tab.navigationGeneration==generation)
             externalWebsite(tab,view,link.webUrl);
     };
     Dialog dialog=ExternalLinkDialog.create(this,amoled(),false,link.label,link.webUrl,null,()->{
             if(destroying||stopped||current!=tab||active!=view||tab.web!=view||tab.navigationGeneration!=generation||!tab.securityError.isEmpty())return;
             if(!launchExternal(this,link)){website.run();return;}
             markExternalPopup(tab);
         },website);
     dialog.setOnDismissListener(d->externalPromptVisible=false);dialog.show();
     return true;
 }
 private boolean playPromptVisible;
 private long lastPlayPrompt=-10000L;
 private void finishPlayNavigation(Tab tab,WebView view,String id,boolean custom){
     if(destroying||stopped||current!=tab||active!=view||tab.web!=view)return;
     if(launchPlay(this,id)){
         // A target=_blank click must not leave a blank tab behind.
         markExternalPopup(tab);
     }else if(custom){
         externalWebsite(tab,view,"https://play.google.com/store/apps/details?id="+id);
     }
 }
 private Dialog deceptiveWarning;
 private Tab lastDeceptiveTab;
 private long lastDeceptiveGeneration=-1L,lastDeceptiveWarning=-10000L;
 private boolean blockRiskyNavigation(Tab source,WebView view,String url,boolean gesture,boolean redirect){
     if(source==null||source.web!=view||destroying)return false;
     boolean excessive=source.redirectBudget.blocked(redirect,gesture,SystemClock.elapsedRealtime());
     if(blockDeceptiveDestination(view,url))return true;
     if(!excessive)return false;
     linkSecurityStats.record(LinkSecurityStats.Event.REDIRECT_LIMIT);
     showBlockedDestination(view,ExternalAppLink.warningHost(url),"Слишком много перенаправлений","За короткое время обнаружена длинная цепочка серверных переходов. Avrora остановила загрузку; это не обязательно означает фишинг.");
     return true;
 }
 private boolean blockDeceptiveDestination(WebView view,String url){
     if(ExternalAppLink.suspiciousDestination(url)){
         linkSecurityStats.record(LinkSecurityStats.Event.DECEPTIVE_LINK);
         showBlockedDestination(view,ExternalAppLink.warningHost(url),"Возможная подмена домена","Адрес содержит признаки имитации известного сервиса. Avrora остановила переход.");
         return true;
     }
     String nested=ExternalAppLink.suspiciousNestedHost(url);
     if(nested==null)return false;
     linkSecurityStats.record(LinkSecurityStats.Event.NESTED_LINK);
     showBlockedDestination(view,nested,"Подозрительный вложенный адрес","В параметре перенаправления обнаружен домен с признаками подмены. Avrora не стала открывать ссылку.");
     return true;
 }
 private void showBlockedDestination(WebView view,String host,String reason,String explanation){
     unsafeBlocked.incrementAndGet();
     if(view!=active||current==null||stopped||destroying||exitCleaning)return;
     Tab tab=current;
     long generation=tab.navigationGeneration,now=SystemClock.elapsedRealtime();
     if(deceptiveWarning!=null||externalPromptVisible||playPromptVisible||
             (lastDeceptiveTab==tab&&lastDeceptiveGeneration==generation)||now-lastDeceptiveWarning<5000L)return;
     lastDeceptiveTab=tab;lastDeceptiveGeneration=generation;lastDeceptiveWarning=now;
     root.post(()->{
         if(stopped||destroying||exitCleaning||current!=tab||active!=view||tab.web!=view||
                 tab.navigationGeneration!=generation||deceptiveWarning!=null||externalPromptVisible||playPromptVisible)return;
         Dialog dialog=ExternalLinkDialog.blocked(this,amoled(),host,reason,explanation);
         deceptiveWarning=dialog;
         dialog.setOnDismissListener(d->{if(deceptiveWarning==dialog)deceptiveWarning=null;});
         dialog.show();
     });
     return;
 }
 private boolean handlePlayNavigation(Tab tab,WebView view,String raw,boolean gesture){
     return handlePlayNavigation(tab,view,raw,gesture,false);
 }
 private boolean handlePlayNavigation(Tab tab,WebView view,String raw,boolean gesture,boolean redirect){
     if(tab==null||view==null)return false;
     boolean popupGesture=tab.playPopupUntil>0&&SystemClock.elapsedRealtime()<=tab.playPopupUntil&&tab.url.isEmpty();
     tab.playPopupUntil=0L;
     if(destroying||stopped||tab!=current||view!=active||tab.web!=view)return false;
     if(!tab.securityError.isEmpty())return !raw.startsWith("https://");
     if(deceptiveWarning!=null)return !raw.startsWith("https://");
     boolean userAction=ExternalAppLink.directUserAction(gesture,popupGesture,redirect);
     if(handleExternalNavigation(tab,view,raw,userAction,gesture&&!redirect))return true;
     String id=playAppId(raw);
     if(id==null)return false;
     boolean custom=!raw.startsWith("https://");
     int mode=externalMode("com.android.vending");
     if(playPromptVisible||externalPromptVisible)return custom;
     if(!userAction)return custom;
     if(mode==EXTERNAL_WEB){
         if(custom&&userAction)externalWebsite(tab,view,"https://play.google.com/store/apps/details?id="+id);
         return custom;
     }
     if(mode==EXTERNAL_AUTO&&userAction){
         if(!custom){
             if(!launchPlay(this,id))return false;
             markExternalPopup(tab);
         }else finishPlayNavigation(tab,view,id,true);
         return true;
     }
     // Confirmation is only for an explicitly selected ask mode and a direct action.
     long now=SystemClock.elapsedRealtime();
     if(now-lastPlayPrompt<1500L)return custom;
     lastPlayPrompt=now;playPromptVisible=true;
     final long generation=tab.navigationGeneration;
     final String destination="https://play.google.com/store/apps/details?id="+id;
     Dialog dialog=ExternalLinkDialog.create(this,amoled(),false,"Google Play",destination,"Идентификатор приложения: "+id,()->{
             if(tab.navigationGeneration==generation&&tab.securityError.isEmpty())finishPlayNavigation(tab,view,id,true);
         },()->{
             if(tab.navigationGeneration==generation&&tab.securityError.isEmpty())externalWebsite(tab,view,destination);
         });
     dialog.setOnDismissListener(d->playPromptVisible=false);
     dialog.show();
     return true;
 }
 void finishHomeTransition(Tab t,WebView v){if(t.web!=v||t.homeRequested||!t.showingHome||!secureUrl(t.url))return;t.showingHome=false;setPageBackground(t,bg);if(v==active){updateBackdrop(false);setAddressText(t.url,false);}}
 void cancelPendingViewport(WebView web){if(current!=null&&current.web==web&&current.viewportPending){clearViewport(current);scheduleSessionSave();}}
 private void clearViewport(Tab t){if(t==null)return;t.viewportX=0;t.viewportY=0;t.viewportUrl="";t.viewportPending=false;t.viewportDirty=false;}
 private void captureViewport(Tab t,WebView web){
     if(t==null||web==null||t.web!=web||t.viewportPending||!secureUrl(t.url)||t.homeRequested||t.rendererLost||!t.securityError.isEmpty()||!t.loadCommitted)return;
     String page=web.getUrl();if(page==null||!page.equals(t.url))return;
     t.viewportX=TabViewport.cssOffset(web.getScrollX(),web.getScale());
     t.viewportY=TabViewport.cssOffset(web.getScrollY(),web.getScale());
     t.viewportUrl=t.url;t.viewportDirty=false;
 }
 private void restoreViewport(Tab t,WebView web,String url){
     if(t==null||web==null||t.web!=web||t!=current||web!=active||!t.viewportPending||!url.equals(t.viewportUrl))return;
     final int x=TabViewport.clamp(t.viewportX),y=TabViewport.clamp(t.viewportY);
     final long generation=t.navigationGeneration;
     web.postVisualStateCallback(generation,new WebView.VisualStateCallback(){
         @Override public void onComplete(long requestId){
             if(t.web!=web||t!=current||web!=active||destroying||!t.securityError.isEmpty()||t.navigationGeneration!=generation||!url.equals(t.url)||!t.viewportPending)return;
             web.evaluateJavascript(TabViewport.restoreScript(x,y),result->{
                 if(t.web==web&&t.navigationGeneration==generation&&url.equals(t.url)&&"true".equals(result)){
                     t.viewportPending=false;scheduleSessionSave();
                 }
             });
         }
     });
 }
 void release(Tab t){
     WebView w=t.web;if(w==null)return;
     if(!destroying&&!exitCleaning&&pages.contains(t)){captureViewport(t,w);t.viewportPending=TabViewport.hasPosition(t.viewportX,t.viewportY)&&t.viewportUrl.equals(t.url);ArrayList<String> history=backSnapshot(t);t.archivedBack.clear();t.archivedBack.addAll(history);}
     t.resetNativeBack=false;if(w==fileOwner)cancelWebFile();if(t==photoTab)clearSearchPhoto();
     t.fingerprintScript=null;t.web=null;t.pageFilter=null;t.cosmeticUrl="";t.cosmeticPolicy=-1;t.cosmeticGeneration=-1L;
     t.navigationTiming.reset();t.sessionHistoryValid=false;t.loadStarted=-1L;t.showingHome=false;t.navigationGeneration++;
     android.view.ViewParent parent=w.getParent();if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(w);
     w.animate().cancel();w.setDownloadListener(null);w.stopLoading();w.setWebChromeClient(null);w.setWebViewClient(null);w.removeAllViews();w.destroy();
 }
 private void settleTabAnimation(WebView web){if(web==null)return;web.animate().cancel();if(web.getAlpha()!=1f)web.setAlpha(1f);}
 void select(Tab t){if(t==null||!pages.contains(t)||destroying||exitCleaning)return;if(current==t&&active!=null)return;if(photoSearch!=null)photoSearch.close();cancelWebFile();revealChrome();if(current!=null&&active!=null){settleTabAnimation(active);captureOnSwitch(current);setTabPaused(current,eco,true);}frame.removeAllViews();securityPanel=null;current=t;t.sessionHistoryValid=false;t.lastSelected=++selectionCounter;boolean fresh=t.web==null;active=fresh?createWeb(t):t.web;frame.addView(active,new FrameLayout.LayoutParams(-1,-1));setTabPaused(t,stopped&&eco,stopped);syncWebTimers(stopped&&eco);if(!fresh&&!t.url.isEmpty()&&t.securityError.isEmpty()&&!t.rendererLost){applyShieldCosmetics(t,active,true);if(t.viewportPending&&t.finishedPageMs>=0)restoreViewport(t,active,t.url);}if(!(fresh&&t.url.isEmpty()&&t.securityError.isEmpty()&&!t.rendererLost))updateBackdrop(t.url.isEmpty()||t.showingHome);if(dynamicChrome!=null)dynamicChrome.pageChanged();setAddressText(t.url,true);progress.setVisibility(View.INVISIBLE);tabs.setText(""+pages.size());boolean loadedHome=false;if(!t.securityError.isEmpty()||t.rendererLost){showSecurityPanel(t);}else if(fresh){if(t.url.isEmpty()){home();loadedHome=true;}else active.loadUrl(t.url);}else if(t.url.isEmpty()&&t.quickRevision!=quick().revision()){home();loadedHome=true;}else if(DevicePerformancePolicy.allowTabAnimation(eco,stopped,memoryPressureLevel,thermalStatus)){settleTabAnimation(active);active.setAlpha(.85f);active.animate().alpha(1f).setDuration(120).start();}if(!loadedHome)scheduleSessionSave();scheduleIdleHomeTrim();}
 private long selectionCounter;
 private int ramTier=2,heapClassMb,backgroundWebViewsReleased,memoryPressureLevel,memoryPressureEvents;
 private long totalRamBytes;
 private long memoryPressureUntil;
 private int thermalStatus=-1;
 private Runnable unregisterThermal;
 private void startThermalMonitor(){
     if(Build.VERSION.SDK_INT<29||unregisterThermal!=null)return;
     try{unregisterThermal=ThermalApi29.register(this);}catch(RuntimeException e){thermalStatus=-1;applyPreviewBudget();}
 }
 private void stopThermalMonitor(){
     Runnable remove=unregisterThermal;unregisterThermal=null;
     if(remove!=null)try{remove.run();}catch(RuntimeException ignored){}
 }
 private void thermalChanged(int status){
     if(thermalStatus==status)return;
     thermalStatus=status;applyPreviewBudget();
     if(DevicePerformancePolicy.thermalPressure(status)>0)settleTabAnimation(active);
 }
 @android.annotation.TargetApi(29)
 private static final class ThermalApi29 {
     static Runnable register(MainActivity a){
         PowerManager pm=(PowerManager)a.getSystemService(Context.POWER_SERVICE);
         if(pm==null)return null;
         final boolean[] registered={true};
         PowerManager.OnThermalStatusChangedListener listener=status->{
             if(registered[0]&&!a.stopped&&!a.destroying)a.thermalChanged(status);
         };
         pm.addThermalStatusListener(a.getMainExecutor(),listener);
         try{a.thermalChanged(pm.getCurrentThermalStatus());}
         catch(RuntimeException e){registered[0]=false;pm.removeThermalStatusListener(listener);throw e;}
         return ()->{registered[0]=false;pm.removeThermalStatusListener(listener);};
     }
 }
 private int optionalWorkTier(){return DevicePerformancePolicy.optionalWorkTier(eco,ramTier,memoryPressureLevel,thermalStatus);}
 private int adaptivePressure(){return DevicePerformancePolicy.adaptivePressure(memoryPressureLevel,thermalStatus);}
 private String thermalStatusLabel(){
     switch(thermalStatus){
         case 0:return "Норма";
         case 1:return "Лёгкая нагрузка";
         case 2:return "Повышенная нагрузка";
         case 3:return "Сильный нагрев";
         default:return thermalStatus>=4?"Критический нагрев":"Недоступно";
     }
 }
 private boolean webTimersPaused;
 private void initEcoProfile(){
     ActivityManager manager=(ActivityManager)getSystemService(Context.ACTIVITY_SERVICE);
     if(manager!=null){
         heapClassMb=manager.getMemoryClass();
         ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();manager.getMemoryInfo(info);totalRamBytes=info.totalMem;
         ramTier=DevicePerformancePolicy.baseTier(manager.isLowRamDevice(),heapClassMb,totalRamBytes);
     }
     applyPreviewBudget();
 }
 private int effectiveRamTier(){return DevicePerformancePolicy.effectiveTier(eco,ramTier,memoryPressureLevel);}
 private int previewLimit(){return DevicePerformancePolicy.previewLimit(optionalWorkTier());}
 private int previewWidth(){return DevicePerformancePolicy.previewWidth(optionalWorkTier());}
 private void noteMemoryPressure(boolean critical){
     long now=SystemClock.elapsedRealtime();
     if(now>=memoryPressureUntil)memoryPressureLevel=0;
     memoryPressureLevel=Math.max(memoryPressureLevel,critical?2:1);memoryPressureEvents++;
     memoryPressureUntil=Math.max(memoryPressureUntil,now+(critical?120000L:60000L));
     applyPreviewBudget();
 }
 private void refreshMemoryProfile(){
     if(memoryPressureLevel!=0&&SystemClock.elapsedRealtime()>=memoryPressureUntil){memoryPressureLevel=0;applyPreviewBudget();}
 }
 private String ecoProfileName(){int tier=effectiveRamTier();return !eco?"Выключен":tier==0?"Экономный":tier==1?"Сбалансированный":"Стандартный";}
 private void applyPreviewBudget(){int limit=previewLimit();if(previews.maxSize()!=limit)previews.resize(limit);}
 private void releaseBackgroundTab(Tab t){release(t);backgroundWebViewsReleased++;}
 private final Runnable idleHomeTrim=()->{
     if(!eco||stopped||destroying)return;
     // Only discard browser-generated home pages, never a live website in normal use.
     refreshMemoryProfile();Tab keep=null;if(effectiveRamTier()!=0)for(Tab t:pages)if(canTrimHome(t)&&(keep==null||t.lastSelected>keep.lastSelected))keep=t;
     boolean changed=false;int released=0;for(Tab t:pages)if(t!=keep&&canTrimHome(t)){releaseBackgroundTab(t);changed=true;if(++released>=2)break;}
      if(changed){scheduleSessionSave();scheduleIdleHomeTrim();}
 };
 private boolean canTrimHome(Tab t){return t!=current&&t.web!=null&&t.homeRequested&&t.url.isEmpty()&&t.securityError.isEmpty()&&t.web!=fileOwner&&t!=photoTab;}
 private void scheduleIdleHomeTrim(){
     if(root==null)return;root.removeCallbacks(idleHomeTrim);
     if(!eco||stopped||destroying)return;
     refreshMemoryProfile();
     int tier=effectiveRamTier(),eligible=0;
     for(Tab t:pages)if(canTrimHome(t))eligible++;
     // Do not wake the UI thread when there is no reclaimable home page.
     if(DevicePerformancePolicy.shouldTrimHomes(eligible,tier))
         root.postDelayed(idleHomeTrim,tier==0?800L:1200L);
 }
 private void setTabPaused(Tab t,boolean paused,boolean background){
     WebView web=t.web;if(web==null)return;
     boolean pauseChanged=t.webPaused!=paused;
     if(pauseChanged&&!paused){t.sessionHistoryValid=false;web.onResume();}
     // Suspend cosmetic DOM work in invisible tabs independently of Eco.
     // Eco still controls the actual WebView pause and global timers.
     if(t.cosmeticBackground!=background){
         t.cosmeticBackground=background;
         if(secureUrl(t.url))web.evaluateJavascript("(function(){var s=window.__avroraOverlayFilter;if(s&&s.setBackground)s.setBackground("+background+");})();",null);
     }
     if(pauseChanged&&paused)web.onPause();
     t.webPaused=paused;
 }
 private void syncWebTimers(boolean pause){
     if(webTimersPaused==pause)return;
     WebView web=active;
     if(web==null)for(Tab t:pages)if(t.web!=null){web=t.web;break;}
     if(web==null)return;
     if(pause)web.pauseTimers();else web.resumeTimers();
     webTimersPaused=pause;
 }
 void applyEco(){refreshMemoryProfile();applyPreviewBudget();boolean pause=eco&&stopped;if(!pause)syncWebTimers(false);for(Tab t:pages){boolean background=stopped||t!=current;setTabPaused(t,eco&&background,background);}if(pause)syncWebTimers(true);scheduleIdleHomeTrim();}
 private AvroraUpdater updater;
 private final Runnable startupUpdateCheck=()->{
     if(stopped||destroying||!prefs.getBoolean("auto_update",true))return;
     if(updater==null)updater=new AvroraUpdater(this);
     updater.autoCheck();
 };
 // Keep transient system overlays independent of the browser layout.
 private boolean fullscreenRehidePending=false;
 private final Runnable fullscreenRehide=()->{
     fullscreenRehidePending=false;
     if(!fullScreen||destroying||stopped||!hasWindowFocus()||root==null)return;
     WindowInsets insets=root.getRootWindowInsets();
     if(Build.VERSION.SDK_INT>=30&&insets!=null&&insets.isVisible(WindowInsets.Type.ime()))return;
     if(Build.VERSION.SDK_INT<30&&insets!=null&&insets.getSystemWindowInsetBottom()>insets.getStableInsetBottom()+dp(80))return;
     applyFullScreen(getWindow(),true);
 };
 private void setBrowserPadding(View view,int left,int top,int right,int bottom){
     if(view.getPaddingLeft()!=left||view.getPaddingTop()!=top||view.getPaddingRight()!=right||view.getPaddingBottom()!=bottom)view.setPadding(left,top,right,bottom);
 }
 private void scheduleFullscreenRehide(){
     if(root==null||fullscreenRehidePending||stopped||destroying||!hasWindowFocus())return;
     fullscreenRehidePending=true;root.postDelayed(fullscreenRehide,1200L);
 }
 private void cancelFullscreenRehide(){
     if(root!=null)root.removeCallbacks(fullscreenRehide);fullscreenRehidePending=false;
 }
 private void applyFullScreen(Window window,boolean enabled){
     if(window==null)return;
     if(Build.VERSION.SDK_INT>=30){
         WindowInsetsController controller=window.getInsetsController();if(controller==null)return;
         int bars=WindowInsets.Type.statusBars()|WindowInsets.Type.navigationBars();
         controller.setSystemBarsBehavior(enabled?WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE:WindowInsetsController.BEHAVIOR_DEFAULT);
         if(enabled)controller.hide(bars);else controller.show(bars);
     }else{
         View decor=window.getDecorView();int mask=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
         if(window==getWindow())mask|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
         int flags=decor.getSystemUiVisibility();int next=enabled?flags|mask:flags&~mask;if(flags!=next)decor.setSystemUiVisibility(next);
     }
 }
 @Override public void onWindowFocusChanged(boolean hasFocus){
     super.onWindowFocusChanged(hasFocus);
     if(!hasFocus){cancelFullscreenRehide();return;}
     if(fullScreen){applyFullScreen(getWindow(),true);if(root!=null)root.requestApplyInsets();}
 }
 @Override protected void onStart(){super.onStart();if(!privateSweepScheduled){privateSweepScheduled=true;root.postDelayed(privateSweepTask,1500L);}stopped=false;restoreExternalPopup();startThermalMonitor();resumeForegroundSave();frameStats.start(getWindow(),getWindowManager().getDefaultDisplay().getRefreshRate());if(fullScreen)applyFullScreen(getWindow(),true);revealChrome();if(dynamicChrome!=null)dynamicChrome.resumeHandle();applyEco();root.removeCallbacks(startupUpdateCheck);if(prefs.getBoolean("auto_update",true))root.postDelayed(startupUpdateCheck,300L);if(firstLayoutMs>=0)scheduleJournalInitialization();syncForegroundProgress();}
 private void resumeForegroundSave(){
     if(root==null)return;
     boolean pending=sessionSaveQueued||viewportSaveQueued;
     root.removeCallbacks(sessionSaveTask);root.removeCallbacks(viewportSaveTask);
     sessionSaveQueued=false;viewportSaveQueued=false;
     if(pending)scheduleSessionSave();
 }
 private void syncForegroundProgress(){
     if(active==null||current==null||!current.securityError.isEmpty()||current.rendererLost||current.homeRequested){progress.setVisibility(View.INVISIBLE);return;}
     int p=active.getProgress();if(progress.getProgress()!=p)progress.setProgress(p);
     int visibility=p==100?View.INVISIBLE:View.VISIBLE;if(progress.getVisibility()!=visibility)progress.setVisibility(visibility);
 }
 private static final Object COOKIE_FLUSH_LOCK=new Object();
 private static boolean cookieFlushRunning,cookieFlushPending;
 private static void requestCookieFlush(){
     synchronized(COOKIE_FLUSH_LOCK){
         cookieFlushPending=true;if(cookieFlushRunning)return;cookieFlushRunning=true;
     }
     new Thread(()->{
         for(;;){
             synchronized(COOKIE_FLUSH_LOCK){if(!cookieFlushPending){cookieFlushRunning=false;return;}cookieFlushPending=false;}
             try{CookieManager.getInstance().flush();}catch(RuntimeException ignored){}
         }
     },"avrora-cookie-flush").start();
 }
 @Override protected void onResume(){super.onResume();if(voicePanel!=null)voicePanel.onResume();}
 @Override protected void onStop(){settleTabAnimation(active);frameStats.stop();root.removeCallbacks(startupUpdateCheck);root.removeCallbacks(journalInitialization);if(privateSweepScheduled&&!privateSweepCompleted){root.removeCallbacks(privateSweepTask);privateSweepScheduled=false;}cancelFullscreenRehide();revealChrome();stopped=true;if(voicePanel!=null)voicePanel.onStop();if(photoSearch!=null)photoSearch.close();if(downloadPanel!=null)downloadPanel.onStop();stopThermalMonitor();if(updater!=null)updater.suspendRetries();if(dynamicChrome!=null)dynamicChrome.suspendHandle();if(current!=null&&active!=null)captureViewport(current,active);saveSession();flushJournalVisits();applyEco();requestCookieFlush();super.onStop();}
 private boolean canReclaimBackground(Tab t,boolean critical){
     return t!=null&&DevicePerformancePolicy.canReclaimBackground(
         t==current,t.web!=null,t.web==fileOwner||t==photoTab,t.loadStarted>=0,critical);
 }
 void trimBackground(boolean releaseWeb,boolean critical){
     previews.evictAll();clearWallpaperThumbs();if(quickAccess!=null)quickAccess.trimCache();wallpaperCssId=-1;cachedWallpaperCss="";clearHomeHtml();
     if(root!=null&&root.getBackground()!=photoDrawable){photoBackdrop=null;photoDrawable=null;photoBackdropId=-1;}
     if(!releaseWeb)return;
     // Keep the most recently used background website during moderate pressure
     // on normal-memory devices. Never reclaim the selected tab or file/photo work.
     Tab keep=null;
     if(DevicePerformancePolicy.shouldKeepMostRecentBackground(effectiveRamTier(),critical))for(Tab t:pages)
         if(canReclaimBackground(t,false)&&!t.url.isEmpty()&&(keep==null||t.lastSelected>keep.lastSelected))keep=t;
     boolean changed=false;
     for(Tab t:pages)if(t!=keep&&canReclaimBackground(t,critical)){releaseBackgroundTab(t);changed=true;}
     if(changed)saveSession();
 }
 @Override public void onTrimMemory(int level){
     super.onTrimMemory(level);
     if(level==android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN){
         // A normal app switch is not a low-memory event. Retain a small
         // recent preview cache instead of forcing all thumbnails to regenerate.
         previews.trimToSize(Math.max(1,previewLimit()/2));clearWallpaperThumbs();clearHomeHtml();
         if(quickAccess!=null)quickAccess.trimCache();return;
     }
     boolean critical=level==android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL||level>=android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE;
     if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){
         noteMemoryPressure(critical);
         trimBackground(DevicePerformancePolicy.shouldTrimBackgroundWebViews(level),critical);
     }
 }
 @Override public void onLowMemory(){super.onLowMemory();noteMemoryPressure(true);trimBackground(true,true);}
   InputStream wallpaperStream(int id,String ext) throws IOException {String name="wallpaper_"+id+ext;File local=new File(getFilesDir(),name);if(ext.equals(".jpg")&&local.isFile())return new FileInputStream(local);return getAssets().open(name);}
 String wallpaperData(int id){if(id<1||id>5)return "";for(String ext:new String[]{".jpg",".svg"}){try(InputStream in=wallpaperStream(id,ext);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return (ext.equals(".jpg")?"data:image/jpeg;base64,":"data:image/svg+xml;base64,")+android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);}catch(IOException ignored){}}return "";}
 void importWallpapers(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,704);}catch(ActivityNotFoundException e){Toast.makeText(this,"Нет приложения для выбора файла",Toast.LENGTH_SHORT).show();}}
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==PHOTO_PICK_REQUEST){receiveSearchPhoto(resultCode,data);return;}if(requestCode==WEB_FILE_REQUEST){receiveWebFile(resultCode,data);return;}if(requestCode==AvroraUpdater.INSTALL_PERMISSION){if(updater!=null)updater.permissionReturned();return;}if(requestCode!=704||resultCode!=RESULT_OK||data==null||data.getData()==null)return;try(InputStream input=getContentResolver().openInputStream(data.getData());java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(input)){java.util.Map<Integer,byte[]> found=new java.util.HashMap<>();java.util.zip.ZipEntry entry;int entries=0;while((entry=zip.getNextEntry())!=null){if(++entries>30)throw new IOException("Слишком много файлов");String name=entry.getName();if(!name.matches("wallpaper_[1-5]\\.jpg"))throw new IOException("Неверный файл");int id=name.charAt(10)-'0';if(found.containsKey(id))throw new IOException("Повтор файла");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=zip.read(buf))!=-1){if(out.size()+n>1000000)throw new IOException("Слишком большой файл");out.write(buf,0,n);}byte[] bytes=out.toByteArray();android.graphics.BitmapFactory.Options opt=new android.graphics.BitmapFactory.Options();opt.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);if(!"image/jpeg".equals(opt.outMimeType)||opt.outWidth<1||opt.outHeight<1||opt.outWidth>2000||opt.outHeight>3000)throw new IOException("Неверное изображение");found.put(id,bytes);zip.closeEntry();}if(found.size()!=5)throw new IOException("Нужно пять изображений");clearWallpaperThumbs();for(int id=1;id<=5;id++){android.util.AtomicFile f=new android.util.AtomicFile(new File(getFilesDir(),"wallpaper_"+id+".jpg"));FileOutputStream stream=f.startWrite();try{stream.write(found.get(id));f.finishWrite(stream);}catch(IOException e){f.failWrite(stream);throw e;}}photoBackdrop=null;photoDrawable=null;photoBackdropId=-1;wallpaperCssId=-1;cachedWallpaperCss="";Toast.makeText(this,"Пять фотообоев добавлены",Toast.LENGTH_SHORT).show();home();wallpapers();}catch(Exception e){Toast.makeText(this,"Не удалось импортировать комплект обоев",Toast.LENGTH_LONG).show();}}
  private int wallpaperCssId=-1;private String cachedWallpaperCss="";
  String wallpaperCss(){if(photoBackdrop!=null)return "background:transparent;min-height:100vh;";int id=prefs.getInt("wallpaper",0);if(wallpaperCssId==id)return cachedWallpaperCss;String u=wallpaperData(id);wallpaperCssId=id;return cachedWallpaperCss=u.isEmpty()?"":"background-image:linear-gradient(rgba(0,0,0,.14),rgba(0,0,0,.14)),url("+u+");background-size:cover;background-position:center;background-attachment:fixed;min-height:100vh;";}
 // Keep only a small, byte-bounded cache of native previews. Fullscreen
 // wallpaper decoding and website images are independent of this cache.
 private final android.util.LruCache<Integer,android.graphics.Bitmap> wallpaperThumbs=
     new android.util.LruCache<Integer,android.graphics.Bitmap>(4*1024*1024){
         @Override protected int sizeOf(Integer id,android.graphics.Bitmap image){return image.getAllocationByteCount();}
     };
 private int wallpaperThumbTarget=-1;
 private void clearWallpaperThumbs(){wallpaperThumbs.evictAll();wallpaperThumbTarget=-1;}
 android.graphics.Bitmap wallpaperThumbnail(int id){
     if(id<1||id>5)return null;
     refreshMemoryProfile();
     int tier=effectiveRamTier(),budget=(tier==0?1:tier==1?2:4)*1024*1024;
     if(wallpaperThumbs.maxSize()!=budget)wallpaperThumbs.resize(budget);
     int target=Math.max(dp(220),dp(160));
     if(wallpaperThumbTarget!=target){wallpaperThumbs.evictAll();wallpaperThumbTarget=target;}
     android.graphics.Bitmap cached=wallpaperThumbs.get(id);if(cached!=null)return cached;
     android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
     options.inJustDecodeBounds=true;
     try(InputStream in=wallpaperStream(id,".jpg")){android.graphics.BitmapFactory.decodeStream(in,null,options);}catch(IOException ignored){return null;}
     if(options.outWidth<=0||options.outHeight<=0)return null;
     int sample=1;
     while(options.outWidth/(sample*2)>=target&&options.outHeight/(sample*2)>=target)sample*=2;
     options.inJustDecodeBounds=false;options.inSampleSize=sample;
     options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
     try(InputStream in=wallpaperStream(id,".jpg")){
         android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeStream(in,null,options);
         if(image!=null&&image.getAllocationByteCount()<=wallpaperThumbs.maxSize())wallpaperThumbs.put(id,image);
         return image;
     }catch(IOException ignored){return null;}
 }
 void wallpaperPhoto(FrameLayout frame,int id,android.graphics.Bitmap[] photos,ArrayList<WebView> fallbacks){
     if(id==0)return;
     if(photos[id]!=null){
         ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageBitmap(photos[id]);frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
     }else{
         WebView w=new WebView(this){@Override public boolean dispatchTouchEvent(android.view.MotionEvent e){return false;}};
         w.setFocusable(false);w.setBackgroundColor(bg);w.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
         w.loadDataWithBaseURL(null,"<html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='margin:0;background:#080e14 url("+wallpaperData(id)+") center/cover no-repeat;height:100vh'></body></html>","text/html","UTF-8",null);
         fallbacks.add(w);frame.addView(w,new FrameLayout.LayoutParams(-1,-1));
     }
 }
 void clearWallpaperPreviews(ArrayList<WebView> views){
     for(WebView w:views){android.view.ViewParent p=w.getParent();if(p instanceof android.view.ViewGroup)((android.view.ViewGroup)p).removeView(w);w.destroy();}views.clear();
 }
 boolean wallpaperInCategory(int id,int category){
     if(category==0)return true;
     if(category==1)return id==1||id==2||id==3||id==5;
     if(category==2)return id==2;
     return id==1||id==3||id==4||id==5;
 }
 void wallpapers(){
     Dialog d=new Dialog(this);
     LinearLayout l=sheet(d,"Обои",this::settings);l.setPadding(dp(12),dp(10),dp(12),dp(14));
     l.removeViewAt(0);
     LinearLayout header=row();header.setBackgroundColor(Color.TRANSPARENT);header.setGravity(Gravity.CENTER_VERTICAL);
     Button back=button("‹",()->{d.dismiss();settings();});back.setContentDescription("Назад");header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(48)));
     View titleIcon=new View(this);titleIcon.setForeground(new Glyph("wallpaper"));header.addView(titleIcon,new LinearLayout.LayoutParams(dp(30),dp(30)));
     TextView title=label("Обои",23,fg);title.setPadding(dp(10),0,0,0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
     l.addView(header,new LinearLayout.LayoutParams(-1,dp(54)));
     String[] names={"Без обоев","Ночной лес","Горные вершины","Тихое озеро","Северное сияние","Ночной океан"};
     String[] categories={"Все обои","Природа","Горы","Ночь"};
     int saved=prefs.getInt("wallpaper",0);final int initial=saved>=0&&saved<names.length?saved:0;
     final int[] selected={initial},category={0};
     android.graphics.Bitmap[] photos=new android.graphics.Bitmap[names.length];for(int i=1;i<names.length;i++)photos[i]=wallpaperThumbnail(i);
     ArrayList<WebView> fallbacks=new ArrayList<>();
     FrameLayout hero=new FrameLayout(this);hero.setBackground(rounded(bg,20));hero.setClipToOutline(true);
     LinearLayout.LayoutParams heroLp=new LinearLayout.LayoutParams(-1,dp(112));heroLp.topMargin=dp(6);heroLp.bottomMargin=dp(14);l.addView(hero,heroLp);
     HorizontalScrollView filterScroll=new HorizontalScrollView(this);filterScroll.setHorizontalScrollBarEnabled(false);filterScroll.setFillViewport(true);
     LinearLayout filters=new LinearLayout(this);filters.setOrientation(0);filters.setGravity(Gravity.CENTER_VERTICAL);filterScroll.addView(filters,new HorizontalScrollView.LayoutParams(-2,-2));
     LinearLayout.LayoutParams filterLp=new LinearLayout.LayoutParams(-1,-2);filterLp.bottomMargin=dp(12);l.addView(filterScroll,filterLp);
     LinearLayout gallery=new LinearLayout(this);gallery.setOrientation(1);l.addView(gallery,new LinearLayout.LayoutParams(-1,-2));
     final Runnable[] render={null};render[0]=()->{
         clearWallpaperPreviews(fallbacks);hero.removeAllViews();filters.removeAllViews();gallery.removeAllViews();
         wallpaperPhoto(hero,selected[0],photos,fallbacks);
         View fade=new View(this);fade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xe600080c,0xa600080c,0x2200080c}));
         hero.addView(fade,new FrameLayout.LayoutParams(-1,-1));
         LinearLayout info=new LinearLayout(this);info.setOrientation(1);info.setGravity(Gravity.CENTER_VERTICAL);info.setPadding(dp(16),dp(12),dp(16),dp(12));
         TextView caption=label(selected[0]==initial?"Текущий фон":"Выбранный фон",13,0xffb7c8ce);info.addView(caption);
         TextView currentName=label(names[selected[0]],20,Color.WHITE);currentName.setPadding(0,dp(4),0,0);currentName.setMaxLines(2);info.addView(currentName);
         hero.addView(info,new FrameLayout.LayoutParams(-1,-1));
         android.graphics.drawable.GradientDrawable heroBorder=rounded(Color.TRANSPARENT,20);heroBorder.setStroke(dp(1),0x9955d6d5);hero.setForeground(heroBorder);
         for(int c=0;c<categories.length;c++){
             final int index=c;boolean activeFilter=category[0]==c;
             TextView chip=label(categories[c],13,activeFilter?teal:fg);chip.setGravity(Gravity.CENTER);chip.setSingleLine(true);chip.setPadding(dp(13),0,dp(13),0);
             android.graphics.drawable.GradientDrawable chipBg=rounded(activeFilter?0x1955d6d5:bg,22);chipBg.setStroke(dp(1),activeFilter?teal:line);
             chip.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),chipBg,null));chip.setSelected(activeFilter);chip.setFocusable(true);
             LinearLayout.LayoutParams chipLp=new LinearLayout.LayoutParams(-2,dp(40));if(c>0)chipLp.leftMargin=dp(6);filters.addView(chip,chipLp);
             chip.setOnClickListener(v->{category[0]=index;render[0].run();});
         }
         ArrayList<Integer> ids=new ArrayList<>();for(int i=1;i<names.length;i++)if(wallpaperInCategory(i,category[0]))ids.add(i);if(category[0]==0)ids.add(0);
         LinearLayout pair=null;
         for(int n=0;n<ids.size();n++){
             final int id=ids.get(n);boolean chosen=id==selected[0];
             if(n%2==0){pair=new LinearLayout(this);pair.setOrientation(0);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(9);gallery.addView(pair,rp);}
             FrameLayout card=new FrameLayout(this);card.setBackground(rounded(bg,17));card.setClipToOutline(true);
             wallpaperPhoto(card,id,photos,fallbacks);
             if(id==0){View glyph=new View(this);glyph.setForeground(new Glyph("wallpaper"));FrameLayout.LayoutParams iconLp=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.CENTER);iconLp.bottomMargin=dp(34);card.addView(glyph,iconLp);}
             LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(0);bottom.setGravity(Gravity.CENTER_VERTICAL);bottom.setPadding(dp(9),dp(5),dp(8),dp(5));bottom.setBackground(rounded(0xe9081014,12));
             TextView name=label(names[id],13,Color.WHITE);name.setMaxLines(2);bottom.addView(name,new LinearLayout.LayoutParams(0,-2,1));
             TextView check=label(chosen?"✓":"",14,bg);check.setGravity(Gravity.CENTER);
             android.graphics.drawable.GradientDrawable circle=rounded(chosen?teal:Color.TRANSPARENT,12);circle.setStroke(dp(1),chosen?teal:0xff819499);check.setBackground(circle);
             LinearLayout.LayoutParams checkLp=new LinearLayout.LayoutParams(dp(22),dp(22));checkLp.leftMargin=dp(5);bottom.addView(check,checkLp);
             card.addView(bottom,new FrameLayout.LayoutParams(-1,dp(44),Gravity.BOTTOM));
             android.graphics.drawable.GradientDrawable border=rounded(Color.TRANSPARENT,17);border.setStroke(dp(chosen?2:1),chosen?teal:line);
             card.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),border,rounded(Color.WHITE,17)));
             card.setContentDescription(names[id]+(chosen?", выбрано":""));card.setSelected(chosen);card.setFocusable(true);
             card.setOnClickListener(v->{selected[0]=id;render[0].run();});
             LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(144),1);if(n%2==0)cp.rightMargin=dp(4);else cp.leftMargin=dp(4);pair.addView(card,cp);
             if(n==ids.size()-1&&n%2==0){View spacer=new View(this);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,dp(144),1);sp.leftMargin=dp(4);pair.addView(spacer,sp);}
         }
     };
     render[0].run();
     Button done=button("Готово",()->{prefs.edit().putInt("wallpaper",selected[0]).apply();d.dismiss();home();});done.setTextSize(15);done.setGravity(Gravity.CENTER);
     android.graphics.drawable.GradientDrawable doneBg=rounded(0x1955d6d5,16);doneBg.setStroke(dp(1),teal);done.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),doneBg,null));
     l.addView(done,new LinearLayout.LayoutParams(-1,dp(46)));
     d.setOnDismissListener(dialog->clearWallpaperPreviews(fallbacks));
     d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
  android.graphics.Bitmap photoBackdrop; int photoBackdropId=-1;
  android.graphics.drawable.Drawable photoDrawable;
  private android.graphics.drawable.ColorDrawable plainBackdrop;
  private void showPlainBackdrop(){if(plainBackdrop==null)plainBackdrop=new android.graphics.drawable.ColorDrawable(bg);if(root.getBackground()!=plainBackdrop)root.setBackground(plainBackdrop);}
  private android.graphics.Bitmap loadScreenWallpaper(int id){
      android.graphics.BitmapFactory.Options opt=new android.graphics.BitmapFactory.Options();opt.inJustDecodeBounds=true;
      try(InputStream in=wallpaperStream(id,".jpg")){android.graphics.BitmapFactory.decodeStream(in,null,opt);}catch(IOException ignored){return null;}
      if(opt.outWidth<=0||opt.outHeight<=0)return null;
      android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();int w=Math.max(1,metrics.widthPixels),h=Math.max(1,metrics.heightPixels);
      // Keep enough source pixels for either screen orientation; never upscale a sampled image unnecessarily.
      int edge=Math.max(w,h),sample=1;while(opt.outWidth/(sample*2)>=edge&&opt.outHeight/(sample*2)>=edge)sample*=2;
      opt.inJustDecodeBounds=false;opt.inSampleSize=sample;opt.inPreferredConfig=android.graphics.Bitmap.Config.ARGB_8888;
      try(InputStream in=wallpaperStream(id,".jpg")){return android.graphics.BitmapFactory.decodeStream(in,null,opt);}catch(IOException ignored){return null;}
  }
 private void setPageBackground(Tab t,int color){if(t!=null&&t.web!=null&&t.webBackground!=color){t.web.setBackgroundColor(color);t.webBackground=color;}}
 void updateBackdrop(boolean homePage){
     if(active==null)return;
     if(dynamicChrome!=null){boolean warning=current!=null&&(!current.securityError.isEmpty()||current.rendererLost);dynamicChrome.setReserved(homePage||warning,warning);}
     if(!homePage){showPlainBackdrop();setPageBackground(current,bg);return;}
     int id=prefs.getInt("wallpaper",0);
     if(photoBackdropId!=id){photoBackdrop=null;photoDrawable=null;photoBackdropId=id;if(id>=1&&id<=5)photoBackdrop=loadScreenWallpaper(id);}
     if(photoBackdrop==null){showPlainBackdrop();setPageBackground(current,bg);return;}
     if(photoDrawable==null){
         final android.graphics.Bitmap photo=photoBackdrop;
         photoDrawable=new android.graphics.drawable.Drawable(){
             final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
             final android.graphics.RectF destination=new android.graphics.RectF();
             @Override protected void onBoundsChange(android.graphics.Rect b){super.onBoundsChange(b);float scale=Math.max(b.width()/(float)photo.getWidth(),b.height()/(float)photo.getHeight());float x=b.centerX()-photo.getWidth()*scale/2,y=b.centerY()-photo.getHeight()*scale/2;destination.set(x,y,x+photo.getWidth()*scale,y+photo.getHeight()*scale);}
             public void draw(android.graphics.Canvas c){c.drawBitmap(photo,null,destination,paint);c.drawColor(0x24000000);}
             public void setAlpha(int a){paint.setAlpha(a);}
             public void setColorFilter(android.graphics.ColorFilter f){paint.setColorFilter(f);}
             public int getOpacity(){return android.graphics.PixelFormat.OPAQUE;}
         };
     }
     if(root.getBackground()!=photoDrawable)root.setBackground(photoDrawable);
     setPageBackground(current,Color.TRANSPARENT);
 }
 String logoData(){if(cachedLogo!=null)return cachedLogo;cachedLogo="";try(InputStream in=getResources().openRawResource(R.drawable.logo);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);cachedLogo=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);}catch(IOException ignored){}return cachedLogo;}
 void home(){if(current==null||active==null)return;current.redirectBudget.reset();cancelWebFile();revealChrome();clearViewport(current);current.sessionHistoryValid=false;current.archivedBack.clear();current.lastKnownBack.clear();current.resetNativeBack=false;clearSecurityError(current);current.homeRequested=true;current.loadStarted=-1L;current.visiblePageMs=-1L;current.finishedPageMs=-1L;active.stopLoading();current.navigationGeneration++;if(photoSearch!=null)photoSearch.cancelIfOwnerChanged();current.showingHome=true;current.url="";current.title="";current.quickRevision=quick().revision();updateBackdrop(true);active.loadDataWithBaseURL(null,homeHtml(),"text/html","UTF-8",null);setAddressText("",true);saveSession();}
 private String cachedHomeHtml,homeWallCss,homeTiles;
 private int homePalette;
 private void clearHomeHtml(){cachedHomeHtml=null;homeWallCss=null;homeTiles=null;}
 private String homeVersionLabel;
 private String installedVersionLabel(){
     if(homeVersionLabel==null){
         try{homeVersionLabel=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
         if(homeVersionLabel==null)homeVersionLabel="";
     }
     return homeVersionLabel;
 }
 private String homeHtml(){
     String wallCss=wallpaperCss(),tiles=shortcuts();
     if(cachedHomeHtml!=null&&homePalette==bg&&wallCss.equals(homeWallCss)&&tiles.equals(homeTiles))return cachedHomeHtml;
     String logo64=logoData();
     String html="<html><meta name='viewport' content='width=device-width,initial-scale=1'><style>*{box-sizing:border-box}body{margin:0;background:"+css(bg)+";color:"+css(fg)+";font-family:sans-serif;text-align:center;"+wallCss+"}.hero{padding:12vh 18px 80px}.hero>img{width:88px;height:88px;object-fit:contain;border-radius:22px}h1{font-size:30px;letter-spacing:7px;margin:22px 0 8px;color:"+css(accentText())+"}p{font-size:13px;color:"+css(muted)+";line-height:1.6}.tag{color:"+css(accentText())+";font-size:12px;letter-spacing:2px}.links{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px 8px;margin:26px auto;max-width:340px}.links a{min-width:0;text-decoration:none;color:"+css(fg)+";font-size:11px;line-height:1.35}.tile{display:grid;place-items:center;margin:0 auto 7px;width:48px;height:48px;background:"+css(panel)+";border:1px solid "+css(line)+";border-radius:15px;overflow:hidden;color:"+css(accentText())+";font-size:28px}.tile img{display:block;width:46px;height:46px;border-radius:13px}.quick-name{display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;overflow-wrap:anywhere}.tile.add{background:"+(amoled()?"rgba(8,13,15,.62)":"rgba(20,33,43,.62)")+";border:1px dashed rgba(85,214,213,.65)}.foot{font-size:10px;letter-spacing:3px;color:"+css(muted)+";margin-top:30px}</style><body><div class='hero'><img src='data:image/png;base64,"+logo64+"'><h1>AVRORA</h1><div class='tag'>ULTRALIGHT MOBILE</div><p>Минимализм. Скорость. Комфорт.</p><div class='links'>"+tiles+"</div><div class='foot'>AVRORA · "+esc(installedVersionLabel())+"</div></div></body></html>";
     // Cache one generated page only; large custom wallpapers must not pin
     // another multi-megabyte string in memory.
     if(html.length()<=262144){cachedHomeHtml=html;homePalette=bg;homeWallCss=wallCss;homeTiles=tiles;}
     else clearHomeHtml();
     return html;
 }
 static final int PHOTO_PICK_REQUEST=708,WEB_FILE_REQUEST=709;
 static final String IMAGE_SEARCH="https://yandex.ru/images/search?rpt=imageview&source=landing";
 Uri searchPhoto; Tab photoTab; boolean photoPickerOpen; PhotoSearch photoSearch;
 ValueCallback<Uri[]> fileCallback; WebView fileOwner; String fileOrigin; boolean webPickerOpen;
 void clearSearchPhoto(){searchPhoto=null;photoTab=null;}
 private void photoMenuCard(LinearLayout parent,String iconName,String title,String description,boolean primary,Runnable action){
     LinearLayout card=row();card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(12),dp(11),dp(10),dp(11));card.setMinimumHeight(dp(78));
     android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{primary?(amoled()?0xff0d2325:0xff183139):panel,bg});
     surface.setCornerRadius(dp(18));surface.setStroke(dp(1),primary?0x9955d6d5:line);
     card.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),surface,null));
     View icon=new View(this);android.graphics.drawable.GradientDrawable tile=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff184346,0xff0c2024});tile.setCornerRadius(dp(14));tile.setStroke(dp(1),0x4455d6d5);icon.setBackground(tile);icon.setForeground(new Glyph(iconName));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
     LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(46),dp(46));ip.rightMargin=dp(12);card.addView(icon,ip);
     LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);
     TextView name=label(title,16,teal);name.setMaxLines(2);labels.addView(name);
     TextView subtitle=label(description,12,muted);subtitle.setPadding(0,dp(4),0,0);labels.addView(subtitle);
     card.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
     View arrow=new View(this);arrow.setForeground(new Glyph("›"));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
     LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(24),dp(32));ap.leftMargin=dp(5);card.addView(arrow,ap);
     card.setContentDescription(title+". "+description);card.setFocusable(true);card.setOnClickListener(v->action.run());
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);parent.addView(card,lp);
 }
 void imageSearchMenu(){
     if(destroying||current==null||photoPickerOpen||webPickerOpen||(photoSearch!=null&&photoSearch.busy()))return;
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Поиск по фотографии");l.setPadding(dp(16),dp(14),dp(16),dp(14));
     android.graphics.drawable.GradientDrawable sheetBg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{amoled()?0xff0b171b:0xff15252d,panel});
     sheetBg.setCornerRadius(dp(26));sheetBg.setStroke(dp(1),0x8055d6d5);l.setBackground(sheetBg);
     TextView note=label("Выберите снимок, чтобы найти похожие изображения в Яндекс Картинках.",14,muted);note.setPadding(dp(2),0,dp(2),dp(16));l.addView(note);
     photoMenuCard(l,"photo-add","Выбрать фото из галереи","Загрузить снимок для поиска",true,()->{d.dismiss();pickSearchPhoto();});
     photoMenuCard(l,"new-tab","Открыть новую вкладку","Перейти к пустой вкладке",false,()->{d.dismiss();clearSearchPhoto();newTab();});
     Button cancel=button("Отмена",d::dismiss);cancel.setTextSize(15);cancel.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
     cancel.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),rounded(Color.TRANSPARENT,14),rounded(Color.WHITE,14)));
     l.addView(cancel,new LinearLayout.LayoutParams(-1,dp(46)));d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 void pickSearchPhoto(){
     Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     try{photoPickerOpen=true;startActivityForResult(i,PHOTO_PICK_REQUEST);}catch(RuntimeException e){photoPickerOpen=false;Toast.makeText(this,"Галерея недоступна",Toast.LENGTH_SHORT).show();}
 }
 boolean validContentUri(Uri u){
     if(u==null||!"content".equals(u.getScheme())||u.getAuthority()==null||u.getAuthority().isEmpty()||u.getUserInfo()!=null)return false;
     String authority=u.getAuthority();
     // Never return our own private providers to untrusted web content,
     // even if a malicious picker returns an apparently readable URI.
     if(authority.equals(getPackageName())||authority.startsWith(getPackageName()+"."))return false;
     try{
         android.content.pm.ProviderInfo provider=getPackageManager().resolveContentProvider(authority,0);
         // A picker must grant read access to the specific returned content.
         boolean granted=checkUriPermission(u,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
         return SitePermissionPolicy.pickerAuthorityAllowed(authority,getPackageName(),provider==null?null:provider.packageName,granted);
     }catch(RuntimeException denied){return false;}
 }
 boolean validPhoto(Uri u){if(!validContentUri(u))return false;try{String type=getContentResolver().getType(u);return type!=null&&type.startsWith("image/");}catch(RuntimeException e){return false;}}
 void receiveSearchPhoto(int result,Intent data){
     photoPickerOpen=false;if(result!=RESULT_OK||data==null||current==null||destroying)return;
     Uri u=data.getData();if(!validPhoto(u)){Toast.makeText(this,"Выберите изображение",Toast.LENGTH_SHORT).show();return;}
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Прикрепить фотографию");
     ImageView preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackground(rounded(bg,16));l.addView(preview,new LinearLayout.LayoutParams(-1,dp(160)));
     final android.graphics.Bitmap[] thumb={null};
     new Thread(()->{try{
         android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
         try(InputStream in=getContentResolver().openInputStream(u)){android.graphics.BitmapFactory.decodeStream(in,null,o);}
         if(o.outWidth<1||o.outHeight<1)return;int n=1;while(Math.max(o.outWidth,o.outHeight)/n>640)n*=2;
         o.inJustDecodeBounds=false;o.inSampleSize=n;android.graphics.Bitmap image;
         try(InputStream in=getContentResolver().openInputStream(u)){image=android.graphics.BitmapFactory.decodeStream(in,null,o);}
         runOnUiThread(()->{if(image==null)return;if(!d.isShowing()||destroying){image.recycle();return;}thumb[0]=image;preview.setImageBitmap(image);});
     }catch(Exception ignored){}},"avrora-photo-preview").start();
     TextView note=label("Нажмите «Найти по фотографии», чтобы отправить выбранное фото в Яндекс Картинки и сразу открыть результаты. До 10 МБ.",13,muted);note.setPadding(0,dp(12),0,dp(8));l.addView(note);
     action(l,"Найти по фотографии",()->{d.dismiss();clearSearchPhoto();if(photoSearch==null)photoSearch=new PhotoSearch(this);photoSearch.start(u);});
     action(l,"Выбрать другое фото",()->{d.dismiss();pickSearchPhoto();});action(l,"Отмена",d::dismiss);
     d.setOnDismissListener(x->{preview.setImageDrawable(null);if(thumb[0]!=null){thumb[0].recycle();thumb[0]=null;}});d.show();d.getWindow().setLayout(-1,-2);
 }
 String origin(String url){try{Uri u=Uri.parse(url);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)return "";return "https://"+u.getHost().toLowerCase(Locale.ROOT)+(u.getPort()==-1?"":":"+u.getPort());}catch(Exception e){return "";}}
 boolean imageSearchPage(String url){try{Uri u=Uri.parse(url);return "https://yandex.ru".equals(origin(url))&&u.getPath()!=null&&u.getPath().startsWith("/images/");}catch(Exception e){return false;}}
 void cancelWebFile(){ValueCallback<Uri[]> old=fileCallback;fileCallback=null;fileOwner=null;fileOrigin=null;if(old!=null)old.onReceiveValue(null);}
 boolean fileRequestValid(){return fileCallback!=null&&!destroying&&!exitCleaning&&fileOwner!=null&&fileOwner==active&&current!=null&&current.web==fileOwner&&current.securityError.isEmpty()&&!current.rendererLost&&fileOrigin!=null&&!fileOrigin.isEmpty()&&fileOrigin.equals(SitePermissionPolicy.origin(fileOwner.getUrl()))&&fileOrigin.equals(SitePermissionPolicy.origin(current.url))&&SitePermissionPolicy.allowsFiles(allowSiteFiles,blockedFileOrigins,current.url);}
 void finishWebFile(Uri[] result){ValueCallback<Uri[]> cb=fileCallback;boolean valid=fileRequestValid();fileCallback=null;fileOwner=null;fileOrigin=null;if(cb!=null)cb.onReceiveValue(valid?result:null);}
 boolean chooseWebFile(WebView v,ValueCallback<Uri[]> cb,WebChromeClient.FileChooserParams params){
     if(v!=active||destroying||exitCleaning||stopped||current==null||current.web!=v||!current.securityError.isEmpty()||current.rendererLost||fileCallback!=null||webPickerOpen||photoPickerOpen||params==null){cb.onReceiveValue(null);return true;}
     String pageOrigin=SitePermissionPolicy.origin(v.getUrl());
     if(pageOrigin.isEmpty()||!pageOrigin.equals(SitePermissionPolicy.origin(current.url))||!SitePermissionPolicy.allowsFiles(allowSiteFiles,blockedFileOrigins,current.url)){
         cb.onReceiveValue(null);securityNotice("Выбор файлов для этого сайта запрещён");return true;
     }
     fileCallback=cb;fileOwner=v;fileOrigin=pageOrigin;
     String[] types=params.getAcceptTypes();boolean acceptsImage=types==null||types.length==0;
     if(types!=null)for(String t:types)if(t==null||t.isEmpty()||t.contains("image/")||t.equals("*/*")||t.matches("(?i).*\\.(jpg|jpeg|png|webp|gif).*"))acceptsImage=true;
     if(acceptsImage&&searchPhoto!=null&&photoTab==current&&imageSearchPage(v.getUrl())&&validPhoto(searchPhoto)){
         final Uri selected=searchPhoto;new AlertDialog.Builder(this,dialogTheme()).setTitle("Загрузить выбранное фото?").setMessage("Фотография будет отправлена в Яндекс Картинки.").setPositiveButton("Загрузить",(x,y)->{if(fileCallback!=cb)return;clearSearchPhoto();if(fileRequestValid()&&imageSearchPage(v.getUrl()))finishWebFile(new Uri[]{selected});else cancelWebFile();}).setNeutralButton("Другое фото",(x,y)->{if(fileCallback!=cb)return;clearSearchPhoto();launchWebPicker(params);}).setNegativeButton("Отмена",(x,y)->{if(fileCallback==cb)cancelWebFile();}).setOnCancelListener(x->{if(fileCallback==cb)cancelWebFile();}).show();return true;
     }
     launchWebPicker(params);return true;
 }
 void launchWebPicker(WebChromeClient.FileChooserParams params){
     if(!fileRequestValid()){cancelWebFile();return;}
     try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
         ArrayList<String> types=new ArrayList<>();String[] accepted=params.getAcceptTypes();if(accepted!=null)for(String raw:accepted)if(raw!=null)for(String type:raw.split(",")){type=type.trim();if(type.contains("/")&&!type.contains(";"))types.add(type);}
         i.setType(types.size()==1?types.get(0):"*/*");if(types.size()>1)i.putExtra(Intent.EXTRA_MIME_TYPES,types.toArray(new String[0]));
         i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE);webPickerOpen=true;startActivityForResult(i,WEB_FILE_REQUEST);
     }catch(RuntimeException e){webPickerOpen=false;cancelWebFile();Toast.makeText(this,"Не удалось открыть выбор файлов",Toast.LENGTH_SHORT).show();}
 }
 void receiveWebFile(int result,Intent data){
     webPickerOpen=false;if(result!=RESULT_OK||data==null||!fileRequestValid()){cancelWebFile();return;}
     ArrayList<Uri> files=new ArrayList<>();ClipData clip=data.getClipData();if(clip!=null){for(int i=0;i<Math.min(clip.getItemCount(),20);i++){Uri u=clip.getItemAt(i).getUri();if(validContentUri(u))files.add(u);}}else if(validContentUri(data.getData()))files.add(data.getData());
     finishWebFile(files.isEmpty()?null:files.toArray(new Uri[0]));
 }
 private VoicePanel voicePanel;
 void voiceSearch(){if(destroying||current==null)return;if(voicePanel==null)voicePanel=new VoicePanel(this);voicePanel.open();}
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){super.onRequestPermissionsResult(requestCode,permissions,results);if(requestCode==VoicePanel.PERMISSION_REQUEST&&voicePanel!=null)voicePanel.permissionResult(results);}
 void submitVoiceQuery(String query){if(destroying||current==null||query==null)return;query=query.trim();if(query.isEmpty())return;if(query.length()>2000)query=query.substring(0,2000);go("https://yandex.ru/search/?text="+Uri.encode(query));}
 private String displayedAddress(){if(current==null)return "";return !current.rendererLost&&!current.securityError.isEmpty()?current.securityUrl:current.url;}
 private void setAddressText(String value,boolean force){if(address!=null)address.setPageAddress(value,force);}
 private void goEntered(String t){go(t,true);}
 void go(String t){go(t,false);}
 private void go(String t,boolean entered){
     final long commandAt=SystemClock.elapsedRealtime();
     t=t.trim();if(t.isEmpty()||current==null||active==null||destroying)return;
     if(entered&&ExternalAppLink.externalScheme(t)){
         if(!handlePlayNavigation(current,active,t,true)){
             linkSecurityStats.record(LinkSecurityStats.Event.UNSUPPORTED_LINK);
             showBlockedDestination(active,"","Недопустимый тип ссылки","Avrora не разрешает запуск неизвестных приложений, локальных ресурсов или непроверенных команд.");
         }
         if(address!=null)address.cancelEditing();
         return;
     }
     String u=t.startsWith("https://")?t:t.startsWith("http://")?"https://"+t.substring(7):(!t.contains(" ")&&t.contains(".")?"https://"+t:"https://yandex.ru/search/?text="+Uri.encode(t));
     current.redirectBudget.reset();
     if(blockDeceptiveDestination(active,u)){if(entered&&address!=null)address.cancelEditing();return;}
     if(!secureUrl(u)){securityNotice("Некорректный или небезопасный адрес");return;}
     if(entered&&playAppId(u)!=null&&handlePlayNavigation(current,active,u,true)){if(address!=null)address.cancelEditing();return;}
     if(entered&&cleanEnteredLinks)u=LinkPrivacy.clean(u);
     cancelWebFile();
     Tab tab=current;WebView web=active;
     clearViewport(tab);clearSecurityError(tab);tab.homeRequested=false;tab.sessionHistoryValid=false;
     tab.loadStarted=-1L;tab.visiblePageMs=-1L;tab.finishedPageMs=-1L;tab.navigationGeneration++;if(photoSearch!=null)photoSearch.cancelIfOwnerChanged();tab.url=u;tab.title="";
     // Dispatch the validated URL before rebuilding chrome or editing the address field.
     tab.navigationTiming.dispatch(u,commandAt,SystemClock.elapsedRealtime());
     web.loadUrl(u);
     revealChrome();if(dynamicChrome!=null)dynamicChrome.pageChanged();setAddressText(tab.url,true);
     ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();
     saveSession();
 }
 private JournalVault journalVault;
 private boolean journalInitialized;
 private void initializeJournal(){
     if(journalInitialized)return;
     journalInitialized=true;
     try{journalVault.initialize();}catch(Exception e){warnJournalVault();}
 }
 private final Runnable journalInitialization=()->{if(!stopped&&!destroying)initializeJournal();};
 private void scheduleJournalInitialization(){
     if(root==null||stopped||destroying||journalInitialized)return;
     root.removeCallbacks(journalInitialization);
     root.postDelayed(journalInitialization,350L);
 }
 private boolean journalWriteQueued;
 private final Runnable journalWriteTask=()->{journalWriteQueued=false;flushJournalVisits();};
 private void scheduleJournalWrite(){
     if(root==null||destroying||journalWriteQueued)return;
     // Fixed deadline from the first change, not a trailing debounce.
     journalWriteQueued=true;root.postDelayed(journalWriteTask,500L);
 }
 private void flushJournalVisits(){
     if(root!=null)root.removeCallbacks(journalWriteTask);
     journalWriteQueued=false;
     if(journalVault==null||!journalVault.hasPendingVisits())return;
     try{journalVault.flushVisits();}catch(Exception e){warnJournalVault();}
 }
 private boolean journalVaultWarning;
 private void warnJournalVault(){
     if(journalVaultWarning)return;
     journalVaultWarning=true;
     Toast.makeText(this,"Защищённое хранилище истории недоступно. Данные не удалены.",Toast.LENGTH_LONG).show();
 }
 void save(String k,String u){
     if(!secureUrl(u)||("history".equals(k)&&!recordHistory))return;
     try{
         ArrayList<String> entries=journalVault.items(k);
         if(!entries.isEmpty()&&u.equals(entries.get(0)))return;
         entries.remove(u);entries.add(0,u);if(entries.size()>200)entries.remove(entries.size()-1);
         journalVault.replace(k,entries);
     }catch(Exception e){warnJournalVault();}
 }
 ArrayList<String> items(String k){
     try{return journalVault.items(k);}catch(Exception e){warnJournalVault();return new ArrayList<>();}
 }
 private void recordVisit(String url,String title){
     if(exitCleaning||destroying||!secureUrl(url))return;
     try{if(journalVault.visit(url,title,recordHistory))scheduleJournalWrite();}catch(Exception e){warnJournalVault();}
 }
 private String savedTitle(String url,String fallback){
     try{return journalVault.title(url,fallback);}catch(Exception e){warnJournalVault();return fallback;}
 }

 private void captureOnSwitch(Tab t){captureOnSwitch(t,false);}
 private void captureOnSwitch(Tab t,boolean explicit){
     if(t==null)return;if(t.web!=null)captureViewport(t,t.web);
     refreshMemoryProfile();
     long now=SystemClock.elapsedRealtime();
     boolean cached=previews.get(t)!=null;
     if(!DevicePerformancePolicy.shouldCapturePreview(explicit,cached,t.previewGeneration==t.navigationGeneration,now-t.previewCapturedAt,optionalWorkTier(),adaptivePressure()))return;
     capture(t);
 }
 void capture(Tab t){refreshMemoryProfile();WebView w=t==null?null:t.web;if(w==null||w.getWidth()<1||w.getHeight()<1)return;try{int width=previewWidth(),height=Math.max(1,Math.min(width*3/2,(int)((float)width*w.getHeight()/w.getWidth())));android.graphics.Bitmap bm=android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.RGB_565);android.graphics.Canvas c=new android.graphics.Canvas(bm);c.scale((float)width/w.getWidth(),(float)width/w.getWidth());w.draw(c);previews.put(t,bm);t.previewCapturedAt=SystemClock.elapsedRealtime();t.previewGeneration=t.navigationGeneration;}catch(RuntimeException ignored){}}
 TextView label(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color==teal?accentText():color==Color.WHITE?fg:color);return v;}
 String site(String u){if(u==null)return "Стартовая страница";String h=Uri.parse(u).getHost();return h==null?"Стартовая страница":h.startsWith("www.")?h.substring(4):h;}
 void confirmClearHistory(Dialog parent){
     AlertDialog confirm=new AlertDialog.Builder(this,dialogTheme()).setTitle("Очистить историю?").setMessage("Все записи истории посещений будут удалены. Закладки, открытые вкладки, cookies и кэш останутся. Отменить удаление нельзя.").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(x,y)->{
         if(!clearHistoryJournal())return;
         parent.dismiss();showList("history","История");
         Toast.makeText(this,"История очищена",Toast.LENGTH_SHORT).show();
     }).create();
     confirm.show();confirm.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(0xffffb4b4);
 }
 private final class SavedPageRow {
     final LinearLayout row,info;
     final TextView name,domain;
     final Button remove;
     SavedPageRow(){
         row=MainActivity.this.row();row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(rounded(bg,16));row.setPadding(dp(12),dp(10),dp(6),dp(10));
         info=new LinearLayout(MainActivity.this);info.setOrientation(1);
         name=label("",16,fg);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(name);
         domain=label("",12,muted);domain.setMaxLines(1);domain.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(domain);
         row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
         remove=button("×",()->{});remove.setContentDescription("Удалить запись");row.addView(remove,new LinearLayout.LayoutParams(dp(44),dp(44)));
         row.setTag(this);row.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
     }
     void bind(String url,Runnable open,Runnable delete){
         String host=site(url);name.setText(savedTitle(url,host));domain.setText(host);
         info.setOnClickListener(v->open.run());remove.setOnClickListener(v->delete.run());
     }
 }
 void showList(String k,String title){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,title,this::menu,false);
     ArrayList<String> entries=items(k);
     boolean history="history".equals(k);
     Button clear=button("Очистить историю",()->confirmClearHistory(d));clear.setTextSize(15);clear.setTextColor(0xffffb4b4);clear.setContentDescription("Очистить всю историю посещений");
     android.graphics.drawable.GradientDrawable surface=rounded(bg,14);surface.setStroke(dp(1),0x66ff9a9a);
     clear.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ff9a9a),surface,null));
     LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(48));cp.bottomMargin=dp(12);l.addView(clear,cp);
     TextView empty=label(history?"История пока пуста":"Нет сохранённых закладок",16,muted);empty.setPadding(0,dp(24),0,dp(24));l.addView(empty);
     final int maxListHeight=Math.max(dp(80),(int)((root!=null&&root.getHeight()>0?root.getHeight():getResources().getDisplayMetrics().heightPixels)*.52f));
     ListView list=new ListView(this){
         @Override protected void onMeasure(int widthSpec,int heightSpec){
             int height=maxListHeight;
             if(View.MeasureSpec.getMode(heightSpec)!=View.MeasureSpec.UNSPECIFIED)height=Math.min(height,View.MeasureSpec.getSize(heightSpec));
             super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
         }
     };
     list.setBackgroundColor(Color.TRANSPARENT);list.setCacheColorHint(Color.TRANSPARENT);
     list.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(dp(8));
     list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setItemsCanFocus(true);
     l.addView(list,new LinearLayout.LayoutParams(-1,-2));
     Runnable updateEmpty=()->{
         clear.setVisibility(history&&!entries.isEmpty()?View.VISIBLE:View.GONE);
         empty.setVisibility(entries.isEmpty()?View.VISIBLE:View.GONE);
         list.setVisibility(entries.isEmpty()?View.GONE:View.VISIBLE);
     };
     BaseAdapter adapter=new BaseAdapter(){
         @Override public int getCount(){return entries.size();}
         @Override public String getItem(int position){return entries.get(position);}
         @Override public long getItemId(int position){return position;}
         @Override public View getView(int position,View convertView,ViewGroup parent){
             String url=getItem(position);
             SavedPageRow holder=convertView!=null&&convertView.getTag() instanceof SavedPageRow?(SavedPageRow)convertView.getTag():new SavedPageRow();
             holder.bind(url,()->{d.dismiss();go(url);},()->{
                 int first=list.getFirstVisiblePosition();
                 View child=list.getChildAt(0);int offset=child==null?0:child.getTop();
                 String anchor=first>=0&&first<entries.size()?entries.get(first):null;
                 ArrayList<String> latest=items(k);latest.remove(url);
                 try{journalVault.replace(k,latest);}catch(Exception e){warnJournalVault();return;}
                 entries.clear();entries.addAll(latest);notifyDataSetChanged();updateEmpty.run();
                 if(!entries.isEmpty()){int index=entries.indexOf(anchor);list.setSelectionFromTop(index>=0?index:Math.max(0,Math.min(first,entries.size()-1)),offset);}
             });
             return holder.row;
         }
     };
     list.setAdapter(adapter);updateEmpty.run();action(l,"Закрыть",d::dismiss);
     d.show();d.getWindow().setLayout(-1,-2);
 }
 private final class TabCard {
     final LinearLayout card;
     final TextView number,title,domain;
     final Button close;
     final ImageView image;
     final android.graphics.drawable.GradientDrawable surface;
     TabCard(){
         card=new LinearLayout(MainActivity.this);card.setOrientation(1);card.setPadding(dp(10),dp(8),dp(10),dp(10));
         surface=rounded(bg,18);
         card.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),surface,null));
         LinearLayout header=row();header.setBackgroundColor(Color.TRANSPARENT);header.setGravity(Gravity.CENTER_VERTICAL);
         LinearLayout info=new LinearLayout(MainActivity.this);info.setOrientation(1);info.setPadding(dp(2),dp(2),dp(8),dp(4));
         number=label("",11,muted);number.setMaxLines(1);info.addView(number,new LinearLayout.LayoutParams(-1,-2));
         title=label("",15,fg);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(0,dp(3),0,dp(2));info.addView(title,new LinearLayout.LayoutParams(-1,-2));
         domain=label("",12,muted);domain.setSingleLine(true);domain.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(domain,new LinearLayout.LayoutParams(-1,-2));
         header.addView(info,new LinearLayout.LayoutParams(0,-2,1));
         close=button("×",()->{});close.setTextSize(21);header.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));
         card.addView(header,new LinearLayout.LayoutParams(-1,-2));
         image=new ImageView(MainActivity.this);image.setBackground(rounded(panel,12));image.setClipToOutline(true);
         LinearLayout.LayoutParams imageLp=new LinearLayout.LayoutParams(-1,dp(136));imageLp.topMargin=dp(8);card.addView(image,imageLp);
         card.setFocusable(true);card.setTag(this);
         card.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
     }
     void bind(Tab t,int order,Runnable open,Runnable remove){
         boolean selected=t==current;
         surface.setStroke(dp(selected?2:1),selected?teal:line);
         number.setText((order<10?"0":"")+order+(selected?"  ·  Активная":""));
         number.setTextColor(selected?accentText():muted);
         String host=site(t.url);title.setText(t.title==null||t.title.trim().isEmpty()?host:t.title);domain.setText(host);
         close.setContentDescription("Закрыть вкладку "+order);close.setOnClickListener(v->remove.run());
         image.setContentDescription("Превью вкладки "+order);
         android.graphics.Bitmap bm=previews.get(t);
         // Reset recycled image state before binding the next tab.
         if(bm!=null){image.setPadding(0,0,0,0);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(bm);}
         else{image.setPadding(0,dp(24),0,dp(24));image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);image.setImageResource(R.drawable.logo);}
         card.setOnClickListener(v->open.run());
     }
 }
 void tabMenu(){
     captureOnSwitch(current,true);Dialog d=new Dialog(this);
     LinearLayout outer=new LinearLayout(this);outer.setOrientation(1);outer.setPadding(dp(16),dp(14),dp(16),dp(12));outer.setBackground(rounded(panel,24));
     LinearLayout top=row();top.setBackgroundColor(Color.TRANSPARENT);top.setGravity(Gravity.CENTER_VERTICAL);
     TextView heading=label("Вкладки · "+pages.size(),22,teal);top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
     Button done=button("Готово",d::dismiss);done.setTextSize(14);top.addView(done,new LinearLayout.LayoutParams(dp(88),dp(44)));outer.addView(top,new LinearLayout.LayoutParams(-1,-2));
     action(outer,"+ Новая вкладка",()->{d.dismiss();newTab();});
     ListView list=new ListView(this);list.setBackgroundColor(Color.TRANSPARENT);list.setCacheColorHint(Color.TRANSPARENT);
     list.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(dp(9));
     list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setVerticalScrollBarEnabled(false);
     list.setItemsCanFocus(true);list.setClipToPadding(false);list.setPadding(0,0,0,dp(9));
     outer.addView(list,new LinearLayout.LayoutParams(-1,0,1));
     BaseAdapter adapter=new BaseAdapter(){
         @Override public int getCount(){return pages.size();}
         @Override public Tab getItem(int position){return pages.get(pages.size()-1-position);}
         @Override public long getItemId(int position){return position;}
         @Override public View getView(int position,View convertView,android.view.ViewGroup parent){
             Tab t=getItem(position);
             TabCard holder=convertView!=null&&convertView.getTag() instanceof TabCard?(TabCard)convertView.getTag():new TabCard();
             holder.bind(t,pages.size()-position,()->{d.dismiss();select(t);},()->{
                 if(!pages.contains(t)||destroying)return;
                 int first=list.getFirstVisiblePosition();
                 View firstView=list.getChildAt(0);int offset=firstView==null?0:firstView.getTop();
                 Tab anchor=first>=0&&first<getCount()?getItem(first):null;
                 closeTab(t);
                 if(current==null||pages.isEmpty()){d.dismiss();return;}
                 heading.setText("Вкладки · "+pages.size());notifyDataSetChanged();
                 int anchorIndex=pages.indexOf(anchor);
                 int target=anchorIndex>=0?pages.size()-1-anchorIndex:Math.min(first,pages.size()-1);
                 list.setSelectionFromTop(Math.max(0,target),offset);
             });
             return holder.card;
         }
     };
     list.setAdapter(adapter);
     d.setContentView(outer);d.show();Window win=d.getWindow();if(win!=null){win.setBackgroundDrawableResource(android.R.color.transparent);win.setGravity(Gravity.BOTTOM);win.setLayout(-1,aTabSheetHeight());if(fullScreen)applyFullScreen(win,true);}
     outer.setFocusableInTouchMode(true);outer.requestFocus();
 }
 int aTabSheetHeight(){int h=root!=null&&root.getHeight()>0?root.getHeight():getResources().getDisplayMetrics().heightPixels;return Math.max(dp(240),(int)(h*.83f));}
 void menuAction(LinearLayout l,String text,String icon,Runnable run){Button v=button(text,run);v.setTextSize(16);v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);Glyph glyph=new Glyph(icon);glyph.setBounds(0,0,dp(26),dp(26));v.setCompoundDrawablesRelative(glyph,null,null,null);v.setCompoundDrawablePadding(dp(16));v.setPadding(dp(10),0,dp(12),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));lp.bottomMargin=dp(4);l.addView(v,lp);}
 // The HTTP resource cache belongs to the entire application, not to a tab.
 private boolean clearResourceCache(){
     WebView web=active;
     if(web==null)for(Tab t:pages)if(t.web!=null){web=t.web;break;}
     if(web==null)return false;
     web.clearCache(true);
     return true;
 }
 private boolean clearHistoryJournal(){
     try{journalVault.replace("history",Collections.emptyList());return true;}
     catch(Exception e){warnJournalVault();return false;}
 }
 private boolean privateSweepScheduled,privateSweepCompleted;
 private final Runnable privateSweepTask=()->{if(!destroying&&!isFinishing()&&!stopped){PrivateActivity.sweep();privateSweepCompleted=true;}else privateSweepScheduled=false;};
 private void openPrivateWindow(){
     if(destroying||exitCleaning||isFinishing())return;
     if(!PrivateActivity.supported()){Toast.makeText(this,"Приватный профиль недоступен. Обновите Android System WebView.",Toast.LENGTH_LONG).show();return;}
     if(cleanerBusy){Toast.makeText(this,"Дождитесь завершения очистки",Toast.LENGTH_SHORT).show();return;}
     // Reclaim idle normal-tab resources via the existing Eco policy.
     trimBackground(true,false);
     startActivity(new Intent(this,PrivateActivity.class));
 }
 private void privacySettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Avrora Privacy",this::settings);
     LinearLayout privateMode=settingsGroup(l,"Приватный просмотр");
     settingsLink(privateMode,"shield","Приватное окно",PrivateActivity.supported()?"Отдельный профиль · закрывается при сворачивании":"Недоступно в текущем WebView",()->{d.dismiss();openPrivateWindow();});
     LinearLayout group=settingsGroup(l,"История посещений");
     settingsToggle(group,"history","Сохранять историю","Записывать новые посещения в журнал браузера",recordHistory,on->{
         recordHistory=on;prefs.edit().putBoolean("privacy_record_history",on).apply();
     });
     settingsLink(group,"trash","Очистить журнал истории","Не удаляет закладки, cookies и открытые вкладки",()->{
         new android.app.AlertDialog.Builder(this).setTitle("Очистить журнал истории?")
             .setMessage("Список посещений будет удалён. Открытые вкладки и их история переходов останутся.")
             .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(dialog,which)->{
                 if(clearHistoryJournal())Toast.makeText(this,"Журнал истории очищен",Toast.LENGTH_SHORT).show();
             }).show();
     });
     TextView note=label("Отключение журнала не является режимом инкогнито: адреса открытых вкладок, история переходов, cookies и данные сайтов сохраняются. Ранее записанная история удаляется отдельно.",13,muted);
     note.setPadding(dp(6),dp(10),dp(6),dp(8));l.addView(note);
     LinearLayout links=settingsGroup(l,"Конфиденциальность ссылок");
     settingsToggle(links,"shield","Очищать введённые ссылки","Удалять известные рекламные параметры из адресной строки",cleanEnteredLinks,on->{
         cleanEnteredLinks=on;prefs.edit().putBoolean("privacy_clean_links",on).apply();
     });
     TextView linkNote=label("Работает только для введённых или вставленных адресов. Обычные переходы, перенаправления и известные подписанные ссылки не изменяются. Если адрес работает неправильно, отключите очистку.",12,muted);
     linkNote.setPadding(dp(6),dp(8),dp(6),dp(6));l.addView(linkNote);
     LinearLayout fingerprint=settingsGroup(l,"Цифровой отпечаток");
     boolean supported=supportsFingerprint();
     if(supported){
         settingsToggle(fingerprint,"shield","Ограничить цифровой отпечаток","Ограничить подробные идентификаторы GPU и список медиоустройств",antiFingerprint,on->{
             antiFingerprint=on;prefs.edit().putBoolean("privacy_anti_fingerprint",on).apply();
             fingerprintUnavailable=false;
             for(Tab tab:pages)configureFingerprint(tab);
             Toast.makeText(this,fingerprintUnavailable?"Не удалось применить защиту в одной или нескольких вкладках":"Изменение применяется при следующей загрузке страницы",Toast.LENGTH_LONG).show();
         });
         if(fingerprintUnavailable)shieldCheck(fingerprint,"shield","Состояние","Не удалось подключить защиту во всех вкладках","i",muted);
         settingsLink(fingerprint,"refresh","Перезагрузить текущую страницу","Применить выбранный режим",()->{d.dismiss();if(current!=null&&active!=null&&secureUrl(current.url)){current.navigationTiming.reset();active.reload();}});
     }else shieldCheck(fingerprint,"shield","Защита недоступна","Обновите Android System WebView","i",muted);
     TextView fpNote=label("Экспериментальная защита: не изменяет User-Agent и не скрывает IP. Ограничивает отдельные JavaScript API, но не обеспечивает анонимность. Может быть обнаружена сайтами или нарушить их работу. Изменения действуют после новой загрузки документа.",12,muted);
     fpNote.setPadding(dp(6),dp(8),dp(6),dp(6));l.addView(fpNote);
     LinearLayout permissions=settingsGroup(l,"Разрешения");
     settingsLink(permissions,"shield","Разрешения сайтов","Камера, микрофон, геолокация и выбор файлов",()->{d.dismiss();sitePermissionsSettings();});
     LinearLayout data=settingsGroup(l,"Локальные данные");
     settingsLink(data,"trash","Очистить данные","Управление кэшем и данными сайтов",()->{d.dismiss();clearDataMenu(this::privacySettings);});
     settingsLink(data,"shield","Управление cookies",acceptSiteCookies?"Cookies сайтов разрешены · сторонние заблокированы":"Приём cookies отключён",()->{d.dismiss();cookieSettings();});
     settingsLink(data,"trash","Автоочистка при выходе",autoCleanEnabled?"Включена · выбранных категорий: "+Integer.bitCount(autoCleanMask):"Выключена",()->{d.dismiss();autoCleanSettings();});
     action(l,"Готово",d::dismiss);d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private void sitePermissionsSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Разрешения сайтов",this::privacySettings);
     LinearLayout device=settingsGroup(l,"Функции устройства");
     shieldCheck(device,"shield","Камера","Запрещена для сайтов","×",muted);
     shieldCheck(device,"mic","Микрофон","Запрещён для сайтов; голосовой поиск AVRORA отдельно","×",muted);
     shieldCheck(device,"shield","Геолокация","Запрещена для сайтов","×",muted);
     LinearLayout files=settingsGroup(l,"Выбор файлов");
     settingsToggle(files,"shield","Разрешать выбор файлов","Только через системное окно и явный выбор пользователя",allowSiteFiles,on->{
         allowSiteFiles=on;prefs.edit().putBoolean("privacy_site_files",on).apply();
         if(!on)cancelWebFile();
     });
     String url=current==null?"":current.url;
     String key=SitePermissionPolicy.origin(url);
     if(!key.isEmpty()){
         LinearLayout site=settingsGroup(l,"Текущий сайт");
         TextView originLabel=label(key,13,teal);originLabel.setPadding(dp(12),dp(10),dp(12),dp(4));site.addView(originLabel);
         settingsToggle(site,"shield","Выбор файлов на сайте","Действует при включённом общем разрешении",!blockedFileOrigins.contains(key),on->{
             blockedFileOrigins=SitePermissionPolicy.changed(blockedFileOrigins,key,on);
             prefs.edit().putStringSet("privacy_blocked_file_origins",new HashSet<>(blockedFileOrigins)).apply();
             if(!on&&key.equals(fileOrigin))cancelWebFile();
         });
     }else{
         TextView empty=label("Откройте HTTPS-сайт для индивидуальной настройки.",13,muted);empty.setPadding(dp(6),dp(8),dp(6),dp(8));l.addView(empty);
     }
     LinearLayout reset=settingsGroup(l,"Исключения");
     settingsLink(reset,"refresh","Сбросить запреты выбора файлов","Удалить индивидуальные запреты",()->{
         blockedFileOrigins=Collections.emptySet();prefs.edit().remove("privacy_blocked_file_origins").apply();d.dismiss();sitePermissionsSettings();
     });
     TextView note=label("Правило выбора файлов действует для адреса верхней страницы (с учётом порта), а не для отдельных встроенных фреймов. Ранее переданные файлы оно не отзывает. Камера, микрофон и геолокация остаются заблокированы независимо от Shield.",13,muted);
     note.setPadding(dp(6),dp(10),dp(6),dp(8));l.addView(note);
     action(l,"Готово",()->{d.dismiss();privacySettings();});d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private void cookieSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Управление cookies",this::privacySettings);
     LinearLayout policy=settingsGroup(l,"Политика cookies");
     settingsToggle(policy,"shield","Разрешать cookies сайтов","Для входа в аккаунты и сохранения настроек",acceptSiteCookies,on->{
         acceptSiteCookies=on;
         CookieManager.getInstance().setAcceptCookie(on);
         prefs.edit().putBoolean("privacy_accept_cookies",on).apply();
         Toast.makeText(this,on?"Приём cookies разрешён":"Приём cookies отключён. Ранее сохранённые cookies не удалены.",Toast.LENGTH_LONG).show();
     });
     shieldCheck(policy,"shield","Сторонние cookies","Запрещены во всех вкладках","✓",teal);
     TextView note=label("Политика применяется ко всем вкладкам WebView. Отключение cookies может нарушить вход на сайты. Оно не удаляет ранее сохранённые cookies и не блокирует все способы отслеживания.",13,muted);
     note.setPadding(dp(6),dp(10),dp(6),dp(8));l.addView(note);
     LinearLayout clean=settingsGroup(l,"Очистка cookies");
     settingsLink(clean,"trash","Удалить сеансовые cookies","Cookies без постоянного срока хранения",()->confirmCookieRemoval(false));
     settingsLink(clean,"trash","Удалить все cookies","Может потребоваться повторный вход",()->confirmCookieRemoval(true));
     action(l,"Готово",()->{d.dismiss();privacySettings();});d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private void confirmCookieRemoval(boolean all){
     if(cleanerBusy||exitCleaning||destroying){Toast.makeText(this,"Очистка уже выполняется",Toast.LENGTH_SHORT).show();return;}
     new android.app.AlertDialog.Builder(this).setTitle(all?"Удалить все cookies?":"Удалить сеансовые cookies?")
         .setMessage("Это может привести к выходу из аккаунтов. История и закладки сохранятся. Открытые сайты могут снова создавать cookies, если их приём разрешён.")
         .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dialog,which)->{
             if(cleanerBusy||exitCleaning||destroying)return;
             cleanerBusy=true;
             android.webkit.ValueCallback<Boolean> callback=removed->{
                 requestCookieFlush();cleanerBusy=false;
                 if(!destroying&&!isFinishing()&&!isDestroyed())
                     Toast.makeText(this,Boolean.TRUE.equals(removed)?"Cookies удалены":"Cookies для удаления не найдены",Toast.LENGTH_LONG).show();
             };
             if(all)CookieManager.getInstance().removeAllCookies(callback);
             else CookieManager.getInstance().removeSessionCookies(callback);
         }).show();
 }
 private void autoCleanSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Автоочистка",this::privacySettings);
     LinearLayout group=settingsGroup(l,"При подтверждённом выходе");
     settingsToggle(group,"trash","Автоочистка", "Только при выходе через AVRORA, не при сворачивании",autoCleanEnabled,on->{
         autoCleanEnabled=on;prefs.edit().putBoolean("privacy_auto_clean",on).apply();
     });
     int[] bits={AutoCleanPolicy.JOURNAL,AutoCleanPolicy.CACHE,AutoCleanPolicy.COOKIES,AutoCleanPolicy.STORAGE,AutoCleanPolicy.BACK};
     String[] names={"Журнал посещений","Кэш страниц","Cookies","Хранилища сайтов","История переходов вкладок"};
     String[] descriptions={"Удалить список посещений","Удалить временные ресурсы","Возможен выход из аккаунтов","Запросить очистку WebStorage","Удалить переходы назад"};
     for(int i=0;i<bits.length;i++){
         final int feature=bits[i];
         settingsToggle(group,"trash",names[i],descriptions[i],AutoCleanPolicy.selected(autoCleanMask,feature),on->{
             autoCleanMask=AutoCleanPolicy.changed(autoCleanMask,feature,on);
             prefs.edit().putInt("privacy_auto_mask",autoCleanMask).apply();
         });
     }
     TextView note=label("Закладки, загрузки и адреса открытых вкладок сохраняются. При повторном открытии сайтов данные могут появиться снова. Принудительная остановка Android не запускает автоочистку.",13,muted);
     note.setPadding(dp(6),dp(10),dp(6),dp(8));l.addView(note);
     action(l,"Готово",()->{d.dismiss();privacySettings();});d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 String exitPrivacyNote(){
     int mask=AutoCleanPolicy.effective(autoCleanEnabled,autoCleanMask);
     if(mask==0)return "";
     ArrayList<String> names=new ArrayList<>();
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.JOURNAL))names.add("журнал посещений");
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.CACHE))names.add("кэш");
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.COOKIES))names.add("cookies");
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.STORAGE))names.add("WebStorage");
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.BACK))names.add("история переходов");
     return "\n\nАвтоочистка: "+android.text.TextUtils.join(", ",names)+".";
 }
 private void clearTabNavigationHistory(boolean persist){
     for(Tab t:pages){
         t.sessionHistoryValid=false;t.archivedBack.clear();t.lastKnownBack.clear();t.openerId="";
         t.resetNativeBack=false;if(t.web!=null)t.web.clearHistory();
     }
     if(persist)saveSession();
 }
 private boolean cleanerBusy;
 private void cleanSelectedData(boolean[] selected){
     if(cleanerBusy||destroying)return;
     // Journal, cached resources, cookies, WebStorage and tab back history
     // are independent. Never delete bookmarks, downloads or open tabs.
     cleanerBusy=true;
     boolean journalOk=!selected[0]||clearHistoryJournal();
     boolean cacheOk=!selected[1]||clearResourceCache();
     if(selected[3])WebStorage.getInstance().deleteAllData();
     if(selected[4])clearTabNavigationHistory(true);
     if(selected[0]||selected[1]||selected[4])previews.evictAll();
     String status="Выбранная очистка выполнена";
     if(!journalOk)status+="; очистка истории не подтверждена";
     if(!cacheOk)status+="; кэш недоступен";
     if(selected[3])status+="; удаление хранилищ запрошено";
     final String message=status;
     if(selected[2]){
         CookieManager.getInstance().removeAllCookies(removed->{
             requestCookieFlush();cleanerBusy=false;
             if(!destroying&&!isFinishing()&&!isDestroyed())
                 Toast.makeText(this,message+(Boolean.TRUE.equals(removed)?" · cookies удалены":" · cookies не найдены"),Toast.LENGTH_LONG).show();
         });
     }else{
         cleanerBusy=false;Toast.makeText(this,message,Toast.LENGTH_LONG).show();
     }
 }
 void clearDataMenu(){clearDataMenu(this::menu);}
 private void clearDataMenu(Runnable back){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Очистить данные",back);
     TextView note=label("Выберите, какие данные удалить. Закладки, загрузки и открытые вкладки сохраняются.",14,fg);note.setPadding(dp(6),dp(6),dp(6),dp(12));l.addView(note);
     action(l,"Очистить только кэш",()->{
         if(cleanerBusy)return;
         if(!clearResourceCache()){Toast.makeText(this,"Кэш недоступен. Откройте вкладку.",Toast.LENGTH_SHORT).show();return;}
         d.dismiss();Toast.makeText(this,"Кэш очищен. История и аккаунты сохранены.",Toast.LENGTH_SHORT).show();
     });
     boolean[] selected=new boolean[5];
     LinearLayout group=settingsGroup(l,"Выборочная очистка");
     settingsToggle(group,"history","Журнал посещений","Список посещённых страниц",false,on->selected[0]=on);
     settingsToggle(group,"trash","Кэш страниц","Временные ресурсы WebView",false,on->selected[1]=on);
     settingsToggle(group,"shield","Cookies","Может привести к выходу из аккаунтов",false,on->selected[2]=on);
     settingsToggle(group,"settings","Хранилища сайтов","Локальные данные сайтов WebStorage",false,on->selected[3]=on);
     settingsToggle(group,"tab-count","История переходов вкладок","Удаляет доступные переходы назад, но не закрывает вкладки",false,on->selected[4]=on);
     TextView warning=label("Открытые сайты могут снова записать данные. Очистка WebStorage запрашивается у Android и не гарантирует удаление всех типов хранилищ.",12,muted);
     warning.setPadding(dp(6),dp(8),dp(6),dp(8));l.addView(warning);
     Button remove=button("Удалить выбранное",()->{
         if(cleanerBusy){Toast.makeText(this,"Очистка уже выполняется",Toast.LENGTH_SHORT).show();return;}
         boolean any=false;for(boolean value:selected)any|=value;
         if(!any){Toast.makeText(this,"Выберите хотя бы один пункт",Toast.LENGTH_SHORT).show();return;}
         final boolean[] requested=selected.clone();
         new android.app.AlertDialog.Builder(this).setTitle("Удалить выбранные данные?")
             .setMessage(requested[2]||requested[3]?"Некоторые сайты могут потребовать повторного входа.":"Выбранные данные будут удалены.")
             .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(dialog,which)->{
                 if(cleanerBusy)return;d.dismiss();cleanSelectedData(requested);
             }).show();
     });remove.setTextSize(16);remove.setTextColor(0xffffb4b4);l.addView(remove,new LinearLayout.LayoutParams(-1,dp(48)));
     action(l,"Отмена",()->{d.dismiss();back.run();});d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private static final String[] MENU_NAMES={"Обновить страницу","Добавить закладку","Закладки","История","Загрузки","Настройки","Очистить данные","Выйти из браузера","Приватное окно"};
 private static final String[] MENU_ICONS={"refresh","bookmark-add","bookmark","history","download","settings","trash","exit","shield"};
 void menu(){Dialog d=new Dialog(this);LinearLayout l=sheet(d,"AVRORA · Меню");for(int i=0;i<MENU_NAMES.length;i++){final int k=i;menuAction(l,MENU_NAMES[i],MENU_ICONS[i],()->{d.dismiss();switch(k){case 0:retrySecurityPage();break;case 1:if(active!=null)save("bookmarks",active.getUrl());break;case 2:showList("bookmarks","Закладки");break;case 3:showList("history","История");break;case 4:downloads().show();break;case 5:settings();break;case 6:clearDataMenu();break;case 7:confirmExit();break;case 8:openPrivateWindow();break;}});}d.show();d.getWindow().setLayout(-1,-2);}
 private View themePreview(boolean black,android.graphics.Bitmap photo){
     View preview=new View(this){
         final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG|android.graphics.Paint.FILTER_BITMAP_FLAG);
         void rect(android.graphics.Canvas c,float x,float y,float w,float h,float r,int color){paint.setStyle(android.graphics.Paint.Style.FILL);paint.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,paint);}
         void outline(android.graphics.Canvas c,float x,float y,float w,float h,float r,int color){paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(1f);paint.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,paint);paint.setStyle(android.graphics.Paint.Style.FILL);}
         @Override protected void onDraw(android.graphics.Canvas c){
             super.onDraw(c);if(getWidth()==0||getHeight()==0)return;
             c.save();c.scale(getWidth()/112f,getHeight()/76f);
             int base=black?Color.BLACK:0xff0e131b,chrome=black?0xe6040607:0xe614212b,edge=black?0x8055d6d5:0x8055d6d5;
             android.graphics.Path clip=new android.graphics.Path();clip.addRoundRect(0,0,112,76,12,12,android.graphics.Path.Direction.CW);c.clipPath(clip);
             rect(c,0,0,112,76,12,base);
             if(photo!=null){
                 float scale=Math.max(112f/photo.getWidth(),76f/photo.getHeight());
                 float w=photo.getWidth()*scale,h=photo.getHeight()*scale;
                 paint.setColor(Color.WHITE);c.drawBitmap(photo,null,new android.graphics.RectF((112-w)/2,(76-h)/2,(112+w)/2,(76+h)/2),paint);
                 rect(c,0,0,112,76,0,black?0x55000000:0x25000000);
             }else{
                 paint.setShader(new android.graphics.LinearGradient(0,20,0,76,base,black?0xff092327:0xff204657,android.graphics.Shader.TileMode.CLAMP));c.drawRect(0,0,112,76,paint);paint.setShader(null);
             }
             rect(c,0,0,112,19,0,base);
             paint.setColor(teal);for(int i=0;i<3;i++)c.drawCircle(85+i*8,9,2,paint);
             rect(c,6,22,100,21,10,chrome);outline(c,6,22,100,21,10,edge);
             rect(c,23,26,78,13,6,black?0xff162326:0xff213b48);
             paint.setColor(teal);paint.setStrokeWidth(1.3f);c.drawLine(13,28,13,37,paint);c.drawLine(9,32.5f,17,32.5f,paint);
             outline(c,.7f,.7f,110.6f,74.6f,12,0x704c7981);c.restore();
         }
     };
     preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return preview;
 }
 void themeSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Тема оформления",this::settings);l.setPadding(dp(16),dp(12),dp(16),dp(16));
     int selected=prefs.getInt("theme",0);
     TextView note=label("Выберите стиль интерфейса",14,muted);note.setPadding(dp(2),0,0,dp(14));l.addView(note);
     String[] names={"Тёмная","AMOLED Black"};
     String[] descriptions={"Глубокий тёмно-синий интерфейс","Максимально чёрный фон для OLED"};
     int[] values={0,2};
     for(int i=0;i<names.length;i++){
         final int value=values[i];boolean chosen=selected==value;
         LinearLayout card=row();card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(10),dp(12),dp(10),dp(12));card.setMinimumHeight(dp(104));
         android.graphics.drawable.GradientDrawable surface=rounded(chosen?(amoled()?0xff091719:0xff142b34):bg,19);surface.setStroke(dp(chosen?2:1),chosen?teal:line);
         card.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),surface,null));
         View preview=themePreview(value==2,wallpaperThumbnail(value==2?5:2));
         LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(104),dp(72));pp.rightMargin=dp(12);card.addView(preview,pp);
         LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);
         TextView name=label(names[i],16,teal);name.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);labels.addView(name);
         TextView description=label(descriptions[i],12,muted);description.setPadding(0,dp(5),0,0);labels.addView(description);
         card.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
         if(chosen){
             TextView tick=label("✓",17,bg);tick.setGravity(Gravity.CENTER);tick.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);tick.setBackground(rounded(teal,14));
             LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(26),dp(26));cp.leftMargin=dp(6);card.addView(tick,cp);
         }
         card.setContentDescription(names[i]+". "+descriptions[i]+(chosen?". Выбрано":""));card.setSelected(chosen);card.setFocusable(true);
         card.setOnClickListener(v->{d.dismiss();if(selected!=value){prefs.edit().putInt("theme",value).apply();recreate();}else settings();});
         LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);l.addView(card,lp);
     }
     Button cancel=button("Отмена",()->{d.dismiss();settings();});cancel.setTextSize(15);cancel.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
     cancel.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),rounded(Color.TRANSPARENT,14),rounded(Color.WHITE,14)));
     l.addView(cancel,new LinearLayout.LayoutParams(-1,dp(46)));d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private final FrameStats frameStats=new FrameStats();
 private long activityStarted, firstLayoutMs=-1L,restoreMetadataMs=-1L,firstWebCreationMs=-1L;
 private int restoredTabCount;
 private int rendererStops;
 private void measureFirstLayout(){
     root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
         @Override public boolean onPreDraw(){
             if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnPreDrawListener(this);
             if(firstLayoutMs<0)firstLayoutMs=SystemClock.elapsedRealtime()-activityStarted;
             scheduleJournalInitialization();
             return true;
         }
     });
 }
 private void recordPageTiming(Tab t,boolean finished){
     if(t.loadStarted<0)return;
     long elapsed=Math.max(0,SystemClock.elapsedRealtime()-t.loadStarted);
     if(!finished){
         if(!t.loadCommitted)t.visiblePageMs=elapsed;
         t.loadCommitted=true;
     }else{
         t.finishedPageMs=elapsed;
         t.loadStarted=-1L;
     }
 }
 private String elapsedText(long ms){return ms<0?"Нет замера":ms+" мс";}
 private void diagnosticRow(LinearLayout group,String name,String value,boolean timing){
     if(group.getChildCount()>0){
         View divider=new View(this);divider.setBackgroundColor(line);
         LinearLayout.LayoutParams sep=new LinearLayout.LayoutParams(-1,dp(1));sep.leftMargin=dp(14);sep.rightMargin=dp(14);group.addView(divider,sep);
     }
     LinearLayout item=row();item.setBackgroundColor(Color.TRANSPARENT);item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(14),dp(11),dp(14),dp(11));
     TextView title=label(name,13,muted);title.setPadding(0,0,dp(12),0);
     item.addView(title,new LinearLayout.LayoutParams(0,-2,1));
     TextView data=label(value,timing?19:14,timing?teal:fg);data.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
     data.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
     data.setMaxWidth(dp(145));item.addView(data,new LinearLayout.LayoutParams(-2,-2));
     group.addView(item,new LinearLayout.LayoutParams(-1,-2));
 }
 private void diagnosticButton(LinearLayout parent,String name,boolean primary,Runnable run){
     Button b=button(name,run);b.setTextSize(15);b.setGravity(Gravity.CENTER);b.setMinHeight(0);b.setMinimumHeight(0);
     android.graphics.drawable.GradientDrawable surface=rounded(primary?(amoled()?0xff10282a:0xff183c40):bg,16);surface.setStroke(dp(1),primary?0x8055d6d5:line);
     b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2255d6d5),surface,null));
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.topMargin=dp(8);parent.addView(b,lp);
 }
 private void performanceSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Диагностика скорости",this::settings);l.setPadding(dp(16),dp(12),dp(16),dp(16));
     Tab measured=current;boolean site=measured!=null&&!measured.url.isEmpty()&&!measured.homeRequested;
     TextView summary=label(site?"Текущая вкладка · "+(measured.loadStarted>=0?"Загрузка…":"Последний переход"):"Домашняя страница",12,muted);summary.setPadding(dp(4),0,dp(4),dp(4));l.addView(summary);
     LinearLayout times=settingsGroup(l,"Время загрузки");
     diagnosticRow(times,"Подготовка первого кадра",elapsedText(firstLayoutMs),true);
     diagnosticRow(times,"Чтение сессии · "+restoredTabCount+" вкладок",elapsedText(restoreMetadataMs),true);
     diagnosticRow(times,"Создание первого WebView",elapsedText(firstWebCreationMs),true);
     diagnosticRow(times,"Подготовка перехода",site?elapsedText(measured.navigationTiming.dispatchMs()):"—",true);
     diagnosticRow(times,"До начала навигации WebView",site?elapsedText(measured.navigationTiming.startMs()):"—",true);
     diagnosticRow(times,"Первый видимый контент",site?elapsedText(measured.visiblePageMs):"—",true);
     diagnosticRow(times,"Завершение загрузки",site?(measured.loadStarted>=0?"Загрузка…":elapsedText(measured.finishedPageMs)):"—",true);
     LinearLayout network=settingsGroup(l,"Сетевой фильтр · текущий запуск");
     NetworkDiagnostics.Snapshot requests=networkDiagnostics.snapshot();
     diagnosticRow(network,"Запросы ресурсов в WebView",Long.toString(requests.observed()),false);
     diagnosticRow(network,"Проверено Shield",Long.toString(requests.checked()),false);
     diagnosticRow(network,"Пропущено фильтром",Long.toString(requests.allowed),false);
     diagnosticRow(network,"Заблокировано",Long.toString(requests.blocked),false);
     diagnosticRow(network,"Без проверки Shield",Long.toString(requests.bypassed),false);
     diagnosticRow(network,"Доля блокировки",requests.checked()==0?"—":String.format(java.util.Locale.US,"%.1f%%",requests.blockedPercent()),false);
     TextView networkNote=label("Учитываются только запросы ресурсов, полученные через shouldInterceptRequest, без основных навигаций. Доля блокировки рассчитана от проверенных запросов. Это не объём трафика, не скорость интернета и не оценка всей рекламы. Счётчики относятся ко всем вкладкам за текущий запуск.",12,muted);
     networkNote.setPadding(dp(4),dp(8),dp(4),dp(8));l.addView(networkNote);
     LinearLayout resources=settingsGroup(l,"Ресурсы");
     int live=0;for(Tab t:pages)if(t.web!=null)live++;
     Runtime runtime=Runtime.getRuntime();long heap=(runtime.totalMemory()-runtime.freeMemory())/1048576L;
     diagnosticRow(resources,"Вкладки / WebView",pages.size()+" / "+live,false);
     diagnosticRow(resources,"Java-память",heap+" МБ",false);
     diagnosticRow(resources,"Остановки WebView",Integer.toString(rendererStops),false);
     diagnosticRow(resources,"Профиль Eco",ecoProfileName(),false);
     diagnosticRow(resources,"ОЗУ устройства",totalRamBytes>0?(totalRamBytes/1048576L)+" МБ":"—",false);
     diagnosticRow(resources,"Лимит Java heap",heapClassMb>0?heapClassMb+" МБ":"—",false);
     refreshMemoryProfile();
     diagnosticRow(resources,"Кэш превью",previewLimit()+" · "+previewWidth()+" px",false);
     diagnosticRow(resources,"Кэш миниатюр обоев",String.format(java.util.Locale.US,"%.1f МБ",wallpaperThumbs.size()/1048576d),false);
     diagnosticRow(resources,"Давление на память",memoryPressureLevel==0?"Норма":memoryPressureLevel==1?"Повышенное":"Критическое",false);
     diagnosticRow(resources,"Тепловой статус Android",thermalStatusLabel(),false);
     diagnosticRow(resources,"Адаптивный профиль",optionalWorkTier()==0?"Экономный":optionalWorkTier()==1?"Сбалансированный":"Стандартный",false);
     diagnosticRow(resources,"Сигналы нехватки памяти",Integer.toString(memoryPressureEvents),false);
     diagnosticRow(resources,"Освобождено фоновых WebView",Integer.toString(backgroundWebViewsReleased),false);
     LinearLayout frames=settingsGroup(l,"Плавность интерфейса");
     diagnosticRow(frames,"Текущая частота экрана",frameStats.rate(),false);
     diagnosticRow(frames,"Бюджет кадра",frameStats.budget(),true);
     diagnosticRow(frames,"Измеренные кадры окна",frameStats.count(),false);
     diagnosticRow(frames,"Среднее время кадра",frameStats.average(),true);
     diagnosticRow(frames,"Максимальное время кадра",frameStats.maximum(),true);
     diagnosticRow(frames,"Кадры сверх бюджета",frameStats.lateShare(),false);
     diagnosticRow(frames,"Пропущенные отчёты",frameStats.dropped(),false);
     TextView note=label("Подготовка перехода — от команды открытия до loadUrl; начало навигации — до соответствующего onPageStarted. Замеры доступны для прямых переходов без смены адреса. Время сайта измеряется от начала навигации WebView. Java-память не включает всю память движка. Кадры окна — не FPS видео. Данные не отправляются.",12,muted);note.setPadding(dp(4),dp(12),dp(4),dp(4));l.addView(note);
     diagnosticButton(l,"Обновить показатели",true,()->{d.dismiss();performanceSettings();});
     diagnosticButton(l,"Готово",false,d::dismiss);d.show();d.getWindow().setLayout(-1,-2);
 }
 void settings(){
     Dialog d=new Dialog(this);
     LinearLayout l=sheet(d,"Настройки",this::menu);
     l.setPadding(dp(16),dp(10),dp(16),dp(16));
     LinearLayout protection=settingsGroup(l,"Защита и производительность");
     settingsLink(protection,"settings","Внешние приложения",EXTERNAL_MODE_LABELS[externalMode()],()->{d.dismiss();externalLinkSettings();});
     settingsToggle(protection,"shield","Shield 3.0","Блокировка рекламы и всплывающих окон",shield,on->{
         shield=on;prefs.edit().putBoolean("shield",on).apply();
         if(current!=null&&active!=null)applyShieldCosmetics(current,active);
     });
     settingsLink(protection,"settings","Настройки Shield 3.0","Фильтры и исключения",()->{d.dismiss();shieldSettings();});
     settingsLink(protection,"shield","Центр безопасности ссылок","Переходы, загрузки и APK",()->{d.dismiss();linkSecurityCenter(this::settings);});
     settingsToggle(protection,"leaf","Eco","Адаптивная экономия ресурсов",eco,on->{
         eco=on;applyEco();prefs.edit().putBoolean("eco",on).apply();
     });
     settingsLink(protection,"settings","Диагностика скорости","Время запуска, загрузка и память",()->{d.dismiss();performanceSettings();});
     settingsLink(protection,"shield","Конфиденциальность","История и локальные данные",()->{d.dismiss();privacySettings();});
     LinearLayout appearance=settingsGroup(l,"Интерфейс");
     settingsToggle(appearance,"tab-count","Динамическая панель","Адаптивная навигация",dynamicNavigation,on->{
         dynamicNavigation=on;prefs.edit().putBoolean("dynamic_navigation",on).apply();revealChrome();
     });
     settingsToggle(appearance,"fullscreen","Полный экран","Скрыть системные панели Android",fullScreen,on->{
         fullScreen=on;cancelFullscreenRehide();prefs.edit().putBoolean("full_screen",on).apply();applyFullScreen(getWindow(),on);applyFullScreen(d.getWindow(),on);if(root!=null)root.requestApplyInsets();
     });
     settingsLink(appearance,"moon","Тема оформления",amoled()?"Black AMOLED":"Dark",()->{d.dismiss();themeSettings();});
     settingsLink(appearance,"wallpaper","Обои","Фон главного экрана",()->{d.dismiss();wallpapers();});
     LinearLayout app=settingsGroup(l,"Приложение");
     settingsLink(app,"refresh","Обновление AVRORA","Проверка новой версии",()->{d.dismiss();if(updater==null)updater=new AvroraUpdater(this);updater.settings();});
     Button done=button("Готово",d::dismiss);
     done.setTextSize(15);done.setGravity(Gravity.CENTER);done.setMinimumHeight(0);done.setMinHeight(0);
     android.graphics.drawable.GradientDrawable doneBg=rounded(bg,18);doneBg.setStroke(dp(1),line);
     done.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2255d6d5),doneBg,null));
     LinearLayout.LayoutParams finish=new LinearLayout.LayoutParams(-1,dp(46));finish.topMargin=dp(12);l.addView(done,finish);
     d.show();d.getWindow().setLayout(-1,-2);
 }
 private LinearLayout settingsGroup(LinearLayout parent,String name){
     TextView title=new TextView(this);title.setText(name);title.setTextColor(accentText());title.setTextSize(13);
     title.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
     title.setPadding(dp(4),dp(10),dp(4),dp(7));parent.addView(title);
     LinearLayout group=new LinearLayout(this);group.setOrientation(1);
     android.graphics.drawable.GradientDrawable shape=rounded(bg,18);shape.setStroke(dp(1),line);
     group.setBackground(shape);group.setClipToOutline(true);
     parent.addView(group,new LinearLayout.LayoutParams(-1,-2));return group;
 }
 private LinearLayout settingsRow(LinearLayout group,String glyph,String name,String description){
     if(group.getChildCount()>0){
         View divider=new View(this);divider.setBackgroundColor(line);
         LinearLayout.LayoutParams sep=new LinearLayout.LayoutParams(-1,dp(1));sep.leftMargin=dp(58);sep.rightMargin=dp(12);group.addView(divider,sep);
     }
     LinearLayout item=row();item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(10),dp(8),dp(10),dp(8));
     item.setMinimumHeight(dp(58));item.setBackground(chromeRipple());
     View icon=new View(this);icon.setBackground(rounded(panel,12));icon.setForeground(new Glyph(glyph));
     icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
     LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(36),dp(36));ip.rightMargin=dp(10);item.addView(icon,ip);
     LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);
     TextView primary=new TextView(this);primary.setText(name);primary.setTextColor(fg);primary.setTextSize(15);
     TextView secondary=new TextView(this);secondary.setText(description);secondary.setTextColor(muted);secondary.setTextSize(12);secondary.setPadding(0,dp(3),0,0);
     labels.addView(primary);labels.addView(secondary);
     item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
     group.addView(item,new LinearLayout.LayoutParams(-1,-2));return item;
 }
 private android.content.res.ColorStateList settingsThumbTint,settingsTrackTint;
 private void settingsToggle(LinearLayout group,String glyph,String name,String description,boolean checked,java.util.function.Consumer<Boolean> change){
     LinearLayout item=settingsRow(group,glyph,name,description);
     Switch sw=new Switch(this);sw.setContentDescription(name);sw.setChecked(checked);sw.setShowText(false);
     if(settingsThumbTint==null){settingsThumbTint=new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{teal,muted});settingsTrackTint=new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0x6655d6d5,line});}
     sw.setThumbTintList(settingsThumbTint);sw.setTrackTintList(settingsTrackTint);
     sw.setOnCheckedChangeListener((view,on)->change.accept(on));
     LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2);sp.leftMargin=dp(8);item.addView(sw,sp);
     item.setOnClickListener(v->sw.setChecked(!sw.isChecked()));
 }
 private LinearLayout settingsLink(LinearLayout group,String glyph,String name,String description,Runnable run){
     LinearLayout item=settingsRow(group,glyph,name,description);
     View chevron=new View(this);chevron.setForeground(new Glyph("›"));chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
     item.addView(chevron,new LinearLayout.LayoutParams(dp(28),dp(32)));
     item.setOnClickListener(v->run.run());item.setFocusable(true);return item;
 }
 private void shieldStat(LinearLayout parent,String name,long count,boolean last){
     LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER);card.setPadding(dp(6),dp(10),dp(6),dp(10));
     android.graphics.drawable.GradientDrawable surface=rounded(bg,16);surface.setStroke(dp(1),line);card.setBackground(surface);
     TextView value=label(Long.toString(count),23,teal);value.setGravity(Gravity.CENTER);value.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);card.addView(value);
     TextView caption=label(name,11,muted);caption.setGravity(Gravity.CENTER);caption.setPadding(0,dp(4),0,0);card.addView(caption,new LinearLayout.LayoutParams(-1,-2));
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(!last)lp.rightMargin=dp(7);parent.addView(card,lp);
 }
 private void shieldCheck(LinearLayout group,String glyph,String name,String description,String mark,int color){
     LinearLayout item=settingsRow(group,glyph,name,description);item.setBackgroundColor(Color.TRANSPARENT);
     TextView state=label(mark,17,color);state.setGravity(Gravity.CENTER);state.setContentDescription(mark.equals("✓")?"Включено":"Информация");
     item.addView(state,new LinearLayout.LayoutParams(dp(26),dp(32)));
 }
 private void loadExtraShieldHosts(){
     try{extraShieldHosts=ShieldFilterList.parse(prefs.getString("shield_extra_hosts",""));}
     catch(IOException|RuntimeException e){extraShieldHosts=Collections.emptySet();}
 }
 private void updateShieldFilters(){
     if(filterUpdateBusy||destroying)return;
     filterUpdateBusy=true;
     Toast.makeText(this,"Проверяем список фильтров…",Toast.LENGTH_SHORT).show();
     new Thread(()->{
         String raw=null;Set<String> hosts=null;
         try{raw=ShieldFilterList.download();hosts=ShieldFilterList.parse(raw);}catch(IOException|RuntimeException ignored){}
         final String result=raw;final Set<String> parsed=hosts;
         runOnUiThread(()->{
             filterUpdateBusy=false;if(destroying||isFinishing()||isDestroyed())return;
             if(parsed!=null){
                 prefs.edit().putString("shield_extra_hosts",result).putLong("shield_filter_updated",System.currentTimeMillis()).apply();
                 extraShieldHosts=parsed;
             }
             if(!stopped)Toast.makeText(this,parsed==null?"Не удалось обновить фильтры. Прежний список сохранён.":"Фильтры обновлены: "+parsed.size(),Toast.LENGTH_LONG).show();
         });
     },"avrora-shield-update").start();
 }
 private String shieldStatus(String host){
     if(!shield)return "Рекламный фильтр выключен";
     if(!host.isEmpty()&&shieldExceptions.contains(host))return "Защита сайта отключена";
     if(!host.isEmpty()&&siteDisabled.containsKey(host))return "Индивидуальные правила";
     return "Рекламный фильтр активен";
 }
 private void linkSecurityCenter(Runnable back){
     Dialog d=new Dialog(this);
     LinearLayout l=sheet(d,"Центр безопасности ссылок",back);
     l.setPadding(dp(14),dp(10),dp(14),dp(16));
     LinearLayout hero=settingsGroup(l,"AVRORA · LINK SECURITY");
     shieldCheck(hero,"shield","Защита ссылок и файлов","Независимо от рекламных фильтров Shield","✓",teal);
     TextView note=label("События за текущий запуск обычного окна. Адреса, имена файлов и пакетов не записываются. Приватное окно не включено в статистику.",13,muted);
     note.setPadding(dp(4),dp(10),dp(4),dp(8));l.addView(note);
     LinkSecurityStats.Snapshot snapshot=linkSecurityStats.snapshot();
     LinearLayout links=settingsGroup(l,"Заблокированные переходы");
     securityEventRow(links,"Подмена домена",snapshot,LinkSecurityStats.Event.DECEPTIVE_LINK);
     securityEventRow(links,"Вложенные адреса",snapshot,LinkSecurityStats.Event.NESTED_LINK);
     securityEventRow(links,"Цепочки перенаправлений",snapshot,LinkSecurityStats.Event.REDIRECT_LIMIT);
     securityEventRow(links,"Неподдерживаемые ссылки",snapshot,LinkSecurityStats.Event.UNSUPPORTED_LINK);
     LinearLayout files=settingsGroup(l,"Загрузки и файлы");
     securityEventRow(files,"Заблокированные источники и данные",snapshot,LinkSecurityStats.Event.DOWNLOAD_BLOCK);
     securityEventRow(files,"Предупреждения о скачивании",snapshot,LinkSecurityStats.Event.DOWNLOAD_WARNING);
     securityEventRow(files,"Предупреждения об открытии",snapshot,LinkSecurityStats.Event.FILE_OPEN_WARNING);
     LinearLayout apps=settingsGroup(l,"Проверка APK");
     securityEventRow(apps,"Совпадение сертификатов",snapshot,LinkSecurityStats.Event.APK_MATCH);
     securityEventRow(apps,"Издатель не подтверждён",snapshot,LinkSecurityStats.Event.APK_UNKNOWN);
     securityEventRow(apps,"Установка заблокирована",snapshot,LinkSecurityStats.Event.APK_BLOCK);
     LinearLayout controls=settingsGroup(l,"Управление");
     settingsLink(controls,"settings","Внешние приложения","Режим открытия ссылок",()->{d.dismiss();externalLinkSettings();});
     settingsLink(controls,"download","Загрузки","Список скачанных файлов",()->{d.dismiss();downloads().show();});
     settingsLink(controls,"refresh","Обновить статистику","Перечитать счётчики",()->{d.dismiss();linkSecurityCenter(back);});
     settingsLink(controls,"refresh","Сбросить счётчики","Только статистика этого центра",()->{linkSecurityStats.reset();d.dismiss();linkSecurityCenter(back);});
     TextView disclaimer=label("Счётчики отражают срабатывания правил, а не число подтверждённых угроз. Проверка APK не заменяет антивирус.",12,muted);
     disclaimer.setPadding(dp(4),dp(10),dp(4),dp(8));l.addView(disclaimer);
     diagnosticButton(l,"Готово",false,()->{d.dismiss();back.run();});
     d.show();d.getWindow().setLayout(-1,-2);
 }
 private void securityEventRow(LinearLayout group,String name,LinkSecurityStats.Snapshot snapshot,LinkSecurityStats.Event event){
     LinearLayout item=settingsRow(group,"shield",name,"За текущий запуск");item.setBackgroundColor(Color.TRANSPARENT);
     String count=Long.toString(snapshot.get(event));
     TextView value=label(count,16,teal);value.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
     value.setContentDescription(name+": "+count);
     value.setMaxWidth(dp(112));value.setPadding(dp(6),0,dp(4),0);
     item.addView(value,new LinearLayout.LayoutParams(-2,-2));
 }
 void shieldSettings(){
     Dialog d=new Dialog(this);LinearLayout l=sheet(d,"Shield 3.0",this::settings);l.setPadding(dp(14),dp(10),dp(14),dp(14));
     l.removeViewAt(0);
     LinearLayout header=row();header.setBackgroundColor(Color.TRANSPARENT);header.setGravity(Gravity.CENTER_VERTICAL);
     Button back=button("‹",()->{d.dismiss();settings();});back.setContentDescription("Назад");header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(48)));
     View titleIcon=new View(this);titleIcon.setForeground(new Glyph("shield"));header.addView(titleIcon,new LinearLayout.LayoutParams(dp(30),dp(30)));
     TextView title=label("Shield 3.0",23,fg);title.setPadding(dp(8),0,0,0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));l.addView(header,new LinearLayout.LayoutParams(-1,dp(52)));
     String host=shieldHost(current==null?"":current.url);
     LinearLayout hero=row();hero.setGravity(Gravity.CENTER_VERTICAL);hero.setPadding(dp(14),dp(14),dp(14),dp(14));
     android.graphics.drawable.GradientDrawable heroBg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{shield?0xff123237:0xff20282b,bg});heroBg.setCornerRadius(dp(20));heroBg.setStroke(dp(1),shield?0x9955d6d5:line);hero.setBackground(heroBg);
     View shieldIcon=new View(this);shieldIcon.setBackground(rounded(shield?0x2455d6d5:line,18));shieldIcon.setForeground(new Glyph("shield"));LinearLayout.LayoutParams iconLp=new LinearLayout.LayoutParams(dp(54),dp(54));iconLp.rightMargin=dp(12);hero.addView(shieldIcon,iconLp);
     LinearLayout heroText=new LinearLayout(this);heroText.setOrientation(1);
     TextView status=label(shieldStatus(host),17,shield?teal:muted);heroText.addView(status);
     TextView description=label("HTTPS и защита разрешений действуют независимо",12,muted);description.setPadding(0,dp(5),0,0);heroText.addView(description);hero.addView(heroText,new LinearLayout.LayoutParams(0,-2,1));
     LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.topMargin=dp(5);hp.bottomMargin=dp(12);l.addView(hero,hp);
     TextView session=label("За текущий запуск",13,muted);session.setPadding(dp(3),0,0,dp(8));l.addView(session);
     NetworkDiagnostics.Snapshot snapshot=networkDiagnostics.snapshot();
     LinearLayout stats=new LinearLayout(this);stats.setOrientation(0);stats.setBaselineAligned(false);
     shieldStat(stats,"Реклама и трекеры",snapshot.blocked,false);shieldStat(stats,"Всплывающие окна",popupBlocked.get(),true);
     l.addView(stats,new LinearLayout.LayoutParams(-1,dp(86)));
     LinearLayout statsBottom=new LinearLayout(this);statsBottom.setOrientation(0);statsBottom.setBaselineAligned(false);
     shieldStat(statsBottom,"Рекламные переходы",redirectBlocked.get(),false);shieldStat(statsBottom,"Ресурсы / TLS",unsafeBlocked.get(),true);
     LinearLayout.LayoutParams statsLp=new LinearLayout.LayoutParams(-1,dp(86));statsLp.topMargin=dp(7);l.addView(statsBottom,statsLp);
     TextView ratio=label("Проверено сетевых запросов: "+snapshot.checked()+(snapshot.checked()==0?"":" · Блокировка: "+String.format(Locale.ROOT,"%.1f%%",snapshot.blockedPercent())),12,muted);ratio.setPadding(dp(3),dp(8),0,dp(6));l.addView(ratio);
     settingsLink(l,"refresh","Обновить статистику","Локальные данные всех вкладок",()->{d.dismiss();shieldSettings();});
     settingsLink(l,"shield","Центр безопасности ссылок","Отдельная статистика ссылок, файлов и APK",()->{d.dismiss();linkSecurityCenter(this::shieldSettings);});
     LinearLayout filters=settingsGroup(l,"Фильтры и блокировка");
     settingsToggle(filters,"tab-count","Всплывающие окна","Блокировать автоматическое открытие и рекламные переходы",shieldPopups,on->{shieldPopups=on;prefs.edit().putBoolean("shield_popups",on).apply();});
     settingsToggle(filters,"wallpaper","Рекламные блоки","Скрывать элементы рекламы на сайтах",shieldCosmetic,on->{shieldCosmetic=on;prefs.edit().putBoolean("shield_cosmetic",on).apply();if(current!=null&&active!=null)applyShieldCosmetics(current,active);});
     if(!host.isEmpty()){
         LinearLayout siteGroup=settingsGroup(l,"Текущий сайт");
         LinearLayout item=settingsRow(siteGroup,"shield",host,shield?"Защита на этом сайте":"Сначала включите Shield");
         Switch site=new Switch(this);site.setShowText(false);site.setContentDescription("Защита на "+host);site.setChecked(!shieldExceptions.contains(host));site.setEnabled(shield);
         site.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{teal,muted}));
         site.setTrackTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0x6655d6d5,line}));
         site.setOnCheckedChangeListener((w,on)->{HashSet<String> next=new HashSet<>(shieldExceptions);if(on)next.remove(host);else next.add(host);shieldExceptions=Collections.unmodifiableSet(next);prefs.edit().putStringSet("shield_exceptions",new HashSet<>(next)).apply();status.setText(shieldStatus(host));if(current!=null&&active!=null){current.navigationTiming.reset();applyShieldCosmetics(current,active);active.reload();}});
         LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2);sp.leftMargin=dp(8);item.addView(site,sp);item.setOnClickListener(v->{if(site.isEnabled())site.setChecked(!site.isChecked());});
         int mask=siteDisabled.containsKey(host)?siteDisabled.get(host):0;
         settingsToggle(siteGroup,"shield","Сетевой фильтр сайта","Реклама и трекеры · при включённом Shield",(mask&SiteProtection.NETWORK)==0,on->{changeSiteFeature(host,SiteProtection.NETWORK,on);status.setText(shieldStatus(host));});
         settingsToggle(siteGroup,"wallpaper","Рекламные элементы сайта","Скрытие баннеров · при включённом общем фильтре",(mask&SiteProtection.COSMETIC)==0,on->{changeSiteFeature(host,SiteProtection.COSMETIC,on);status.setText(shieldStatus(host));});
         settingsToggle(siteGroup,"tab-count","Окна и переходы сайта","При включённой общей защите",(mask&SiteProtection.POPUPS)==0,on->{changeSiteFeature(host,SiteProtection.POPUPS,on);status.setText(shieldStatus(host));});
         settingsLink(siteGroup,"refresh","Применить и перезагрузить","Обновить страницу с выбранными правилами",()->{d.dismiss();if(current!=null&&active!=null&&host.equals(shieldHost(current.url))){current.navigationTiming.reset();active.reload();}});
         settingsLink(siteGroup,"refresh","Сбросить настройки сайта","Вернуть общие правила",()->{
             Map<String,Integer> next=new HashMap<>(siteDisabled);next.remove(host);siteDisabled=Collections.unmodifiableMap(next);
             prefs.edit().putStringSet("shield_site_disabled",SiteProtection.encode(siteDisabled)).apply();
             if(current!=null&&active!=null&&host.equals(shieldHost(current.url)))applyShieldCosmetics(current,active);
             d.dismiss();shieldSettings();
         });
     }
     LinearLayout protection=settingsGroup(l,"Независимая защита браузера");
     shieldCheck(protection,"shield","HTTPS и сертификаты","Только защищённые соединения","✓",teal);
     shieldCheck(protection,"shield","Safe Browsing",Build.VERSION.SDK_INT>=26?"Запрошена системная защита":"Недоступно на этой версии Android","i",muted);
     shieldCheck(protection,"mic","Конфиденциальность","Камера, микрофон и геолокация запрещены","✓",teal);
     shieldCheck(protection,"shield","Cookies и HTTP","Сторонние cookies и смешанный контент заблокированы","✓",teal);
     LinearLayout updates=settingsGroup(l,"Обновляемые фильтры");
     long updated=prefs.getLong("shield_filter_updated",0);
     String last=updated>0?java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(updated)):"Не загружались";
     settingsLink(updates,"refresh","Обновить фильтры","Дополнительные хосты: "+extraShieldHosts.size()+" · "+last,()->{updateShieldFilters();});
     settingsLink(updates,"refresh","Вернуть встроенные правила","Удалить загруженный список",()->{
         if(filterUpdateBusy){Toast.makeText(this,"Дождитесь завершения обновления",Toast.LENGTH_SHORT).show();return;}
         extraShieldHosts=Collections.emptySet();prefs.edit().remove("shield_extra_hosts").remove("shield_filter_updated").apply();d.dismiss();shieldSettings();
     });
     LinearLayout details=settingsGroup(l,"Дополнительно");
     LinearLayout about=settingsRow(details,"settings","О работе Shield","Фильтры, исключения и разрешения");
     TextView expand=label("⌄",20,teal);expand.setGravity(Gravity.CENTER);about.addView(expand,new LinearLayout.LayoutParams(dp(28),dp(32)));
     TextView note=label("Защита блокирует известные рекламные домены и URL рекламных систем, включая РСЯ. Полноэкранная и закреплённая реклама проверяется на всех сайтах; для поиска Яндекса, zaycev.net и новостных разделов Mail.ru действуют дополнительные правила. Окна по вашему нажатию разрешены, кроме слишком частых открытий. Защита HTTPS и разрешений действует независимо от рекламного фильтра. Если сайт работает неправильно, отключите Shield для него.",13,muted);
     note.setPadding(dp(12),dp(2),dp(12),dp(14));note.setVisibility(View.GONE);details.addView(note);
     about.setOnClickListener(v->{boolean open=note.getVisibility()!=View.VISIBLE;note.setVisibility(open?View.VISIBLE:View.GONE);expand.setText(open?"⌃":"⌄");});about.setFocusable(true);
     if(!shieldExceptions.isEmpty())settingsLink(details,"refresh","Сбросить исключения","Сайтов в списке: "+shieldExceptions.size(),()->{shieldExceptions=Collections.emptySet();prefs.edit().remove("shield_exceptions").apply();d.dismiss();if(active!=null&&current!=null&&secureUrl(current.url)){current.navigationTiming.reset();active.reload();}shieldSettings();});
     if(!siteDisabled.isEmpty())settingsLink(details,"refresh","Сбросить индивидуальные правила","Сайтов с настройками: "+siteDisabled.size(),()->{
         siteDisabled=Collections.emptyMap();prefs.edit().remove("shield_site_disabled").apply();
         if(current!=null&&active!=null)applyShieldCosmetics(current,active);
         d.dismiss();shieldSettings();
     });
     Button done=button("Готово",d::dismiss);done.setTextSize(15);done.setGravity(Gravity.CENTER);
     android.graphics.drawable.GradientDrawable doneBg=rounded(0x1955d6d5,16);doneBg.setStroke(dp(1),teal);done.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2355d6d5),doneBg,null));
     LinearLayout.LayoutParams dpDone=new LinearLayout.LayoutParams(-1,dp(46));dpDone.topMargin=dp(14);l.addView(done,dpDone);
     d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-2);
 }
 private DownloadPanel downloadPanel;
 DownloadPanel downloads(){if(downloadPanel==null)downloadPanel=new DownloadPanel(this);return downloadPanel;}
 private long lastBackTime=-1000;
 private Dialog exitDialog;
 // Retain a small per-tab prefix when WebView is released or recreated.
 private ArrayList<String> sessionHistory(Tab t){
     // Only reuse a verified snapshot for a settled, paused background tab.
     if(t!=current&&t.web!=null&&t.webPaused&&t.loadStarted<0&&t.sessionHistoryValid)return t.lastKnownBack;
     return backSnapshot(t);
 }
 ArrayList<String> backSnapshot(Tab t){
     t.sessionHistoryValid=false;
     ArrayList<String> out=new ArrayList<>(t.archivedBack);
     if(t.web!=null&&!t.rendererLost&&!t.resetNativeBack&&!t.homeRequested&&!t.url.isEmpty()){
         try{
             WebBackForwardList stack=t.web.copyBackForwardList();int index=stack.getCurrentIndex();
             WebHistoryItem here=index>=0?stack.getItemAtIndex(index):null;
             if(here!=null&&t.url.equals(here.getUrl())){
                 // Scan only as far back as needed for the persisted twenty-entry window.
                 ArrayDeque<String> recent=new ArrayDeque<>();
                 for(int i=index-1;i>=0&&recent.size()<20;i--){
                     WebHistoryItem item=stack.getItemAtIndex(i);String url=item==null?"":safeUrl(item.getUrl());
                     if(!url.isEmpty()&&!url.equals(recent.peekFirst()))recent.addFirst(url);
                 }
                 for(String url:recent)if(out.isEmpty()||!url.equals(out.get(out.size()-1)))out.add(url);
                 t.sessionHistoryValid=t!=current&&t.webPaused&&t.loadStarted<0;
             }
         }catch(RuntimeException e){if(!t.lastKnownBack.isEmpty())out=new ArrayList<>(t.lastKnownBack);}
     }
     if(out.size()>20)out=new ArrayList<>(out.subList(out.size()-20,out.size()));
     t.lastKnownBack.clear();t.lastKnownBack.addAll(out);
     return out;
 }
 boolean navigatePageBack(){
     if(active==null||current==null)return false;
     Tab tab=current;boolean blocked=!tab.securityError.isEmpty()||tab.rendererLost;
     if(!blocked&&tab.url.isEmpty())return false;
     // A back press while restoring a retained page must not reverse the
     // pending transition or expose an old generated start page.
     if(tab.resetNativeBack)return true;
     WebBackForwardList stack=active.copyBackForwardList();int index=stack.getCurrentIndex();
     ArrayList<String> urls=new ArrayList<>();
     for(int i=0;i<stack.getSize();i++){WebHistoryItem item=stack.getItemAtIndex(i);urls.add(item==null?"":item.getUrl());}
     int target=BackNavigation.previous(urls,index,tab.url);
     if(target>=0&&active.canGoBackOrForward(target-index)){
         clearSecurityError(tab);tab.homeRequested=false;active.goBackOrForward(target-index);return true;
     }
     String retained=BackNavigation.popPrevious(tab.archivedBack,tab.url);
     if(retained!=null){
         tab.resetNativeBack=true;go(retained);return true;
     }
     // Links opened in another window return to their source tab, not Home.
     if(!tab.openerId.isEmpty())for(Tab parent:pages){
         if(parent!=tab&&tab.openerId.equals(parent.id)){select(parent);return true;}
     }
     if(blocked){home();return true;}
     return false;
 }
 boolean acceptBack(){
     long now=SystemClock.elapsedRealtime();
     if(destroying||isFinishing()||now-lastBackTime<350)return false;
     lastBackTime=now;return true;
 }
 void revealChrome(){if(dynamicChrome!=null)dynamicChrome.showImmediately();}
 void navigateBack(){revealChrome();if(acceptBack())navigatePageBack();}
 void systemBack(){
     revealChrome();
     if(address!=null&&address.cancelEditing())return;
     if(exitDialog!=null&&exitDialog.isShowing())return;
     if(!acceptBack())return;
     if(navigatePageBack())return;
     if(current!=null&&!current.url.isEmpty()){home();return;}
     confirmExit();
 }
 private void exitWithPrivacy(){
     if(exitCleaning||destroying||isFinishing())return;
     if(cleanerBusy){Toast.makeText(this,"Дождитесь завершения очистки",Toast.LENGTH_SHORT).show();return;}
     int mask=AutoCleanPolicy.effective(autoCleanEnabled,autoCleanMask);
     if(mask==0){saveSession();flushJournalVisits();finishAndRemoveTask();return;}
     exitCleaning=true;
     // Persist the session before destroying WebViews, preventing live pages
     // from immediately recreating cookies or storage during cleanup.
     for(Tab t:pages)if(t.web!=null)t.web.stopLoading();
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.JOURNAL))clearHistoryJournal();else flushJournalVisits();
     boolean cacheOk=!AutoCleanPolicy.selected(mask,AutoCleanPolicy.CACHE)||clearResourceCache();
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.BACK))clearTabNavigationHistory(false);
     syncWebTimers(false);saveSession();
     for(Tab t:pages)release(t);
     active=null;previews.evictAll();
     if(AutoCleanPolicy.selected(mask,AutoCleanPolicy.STORAGE))WebStorage.getInstance().deleteAllData();
     if(!cacheOk)Toast.makeText(this,"Кэш был недоступен",Toast.LENGTH_SHORT).show();
     if(!AutoCleanPolicy.selected(mask,AutoCleanPolicy.COOKIES)){finishAndRemoveTask();return;}
     // Block further browsing while the asynchronous cookie API completes.
     android.app.AlertDialog progressDialog=new android.app.AlertDialog.Builder(this)
         .setTitle("Автоочистка").setMessage("Удаление cookies перед выходом…").setCancelable(false).create();
     progressDialog.show();
     final boolean[] completed={false};
     Runnable finish=()->{
         if(completed[0])return;completed[0]=true;
         if(progressDialog.isShowing())progressDialog.dismiss();
         if(!destroying&&!isFinishing()&&!isDestroyed())finishAndRemoveTask();
     };
     Runnable timeout=()->{
         if(completed[0])return;
         Toast.makeText(this,"Завершение очистки cookies не подтверждено",Toast.LENGTH_LONG).show();
         finish.run();
     };
     android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
     handler.postDelayed(timeout,10000L);
     CookieManager.getInstance().removeAllCookies(removed->{
         requestCookieFlush();handler.removeCallbacks(timeout);finish.run();
     });
 }
 void confirmExit(){
     if(exitCleaning||destroying||isFinishing()||(exitDialog!=null&&exitDialog.isShowing()))return;
     Dialog d=ExitConfirm.create(this,this::exitWithPrivacy);
     exitDialog=d;d.setOnDismissListener(x->{if(exitDialog==d)exitDialog=null;lastBackTime=SystemClock.elapsedRealtime();});ExitConfirm.show(this,d);
 }
 // Both the Android edge gesture and the legacy back button share browser navigation.
 private Runnable unregisterSystemBack;
 @android.annotation.TargetApi(33)
 private static final class SystemBackApi33 {
     static Runnable register(MainActivity activity){
         android.window.OnBackInvokedDispatcher dispatcher=activity.getOnBackInvokedDispatcher();
         android.window.OnBackInvokedCallback callback=activity::systemBack;
         dispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);
         return ()->dispatcher.unregisterOnBackInvokedCallback(callback);
     }
 }
 @Override public void onBackPressed(){systemBack();}
 @Override protected void onDestroy(){stopThermalMonitor();frameStats.stop();if(root!=null){root.removeCallbacks(idleHomeTrim);root.removeCallbacks(startupUpdateCheck);root.removeCallbacks(journalInitialization);root.removeCallbacks(privateSweepTask);}cancelFullscreenRehide();if(dynamicChrome!=null)dynamicChrome.close();if(exitDialog!=null){exitDialog.dismiss();exitDialog=null;}if(unregisterSystemBack!=null){unregisterSystemBack.run();unregisterSystemBack=null;}if(downloadPanel!=null)downloadPanel.close();if(updater!=null)updater.close();cancelWebFile();clearSearchPhoto();if(photoSearch!=null)photoSearch.close();if(voicePanel!=null)voicePanel.close();saveSession();flushJournalVisits();destroying=true;syncWebTimers(false);for(Tab t:pages)release(t);previews.evictAll();clearWallpaperThumbs();clearHomeHtml();if(quickAccess!=null)quickAccess.trimCache();photoBackdrop=null;photoDrawable=null;cachedWallpaperCss="";cachedLogo=null;pages.clear();active=null;current=null;super.onDestroy();}
}
