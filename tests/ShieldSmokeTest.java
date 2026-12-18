package com.avrora.mobile;
public class ShieldSmokeTest {
    static void expect(boolean actual,boolean expected,String name){if(actual!=expected)throw new AssertionError(name);}
    public static void main(String[] args){
        if(args.length==1&&"download-filter".equals(args[0])){
            try{
                String raw=ShieldFilterList.download();
                java.util.Set<String> hosts=ShieldFilterList.parse(raw);
                System.out.println("Published Shield filter verified over HTTPS: "+hosts.size()+" hosts");
                return;
            }catch(java.io.IOException e){throw new AssertionError("Published filter download failed",e);}
        }
        expect(ShieldRules.blocked("doubleclick.net"),true,"ad domain");
        expect(ShieldRules.blocked("sub.doubleclick.net"),true,"ad subdomain");
        expect(ShieldRules.blocked("WWW.DOUBLECLICK.NET."),true,"case and trailing dot");
        expect(ShieldRules.blocked("doubleclick.net.example.org"),false,"suffix boundary");
        expect(ShieldRules.blocked("exampledoubleclick.net"),false,"prefix boundary");
        expect(ShieldRules.blocked("yandex.ru"),false,"normal search host");
        expect(ShieldRules.blocked("accounts.google.com"),false,"login host");
        expect(ShieldRules.blocked("bat.bing.com"),true,"tracker");
        expect(ShieldRules.blocked(null),false,"null");
        for(String scheme:new String[]{"https","data","blob","about"})expect(BrowserSecurity.allowedResourceScheme(scheme),true,"allowed resource "+scheme);
        for(String scheme:new String[]{"http","file","content","ftp","javascript","intent",null})expect(BrowserSecurity.allowedResourceScheme(scheme),false,"blocked resource "+scheme);
        expect(BrowserSecurity.allowPopup(true,true),true,"user initiated HTTPS popup");
        expect(BrowserSecurity.allowPopup(false,true),false,"automatic popup");
        expect(BrowserSecurity.allowPopup(true,false),false,"untrusted popup source");
        expect(BrowserSecurity.validHttps("https://example.org/a?b=c"),true,"valid HTTPS");
        expect(BrowserSecurity.validHttps("https://пример.рф/"),true,"internationalized domain");
        expect(BrowserSecurity.validHttps("https://[::1]:443/"),true,"IPv6");
        expect(BrowserSecurity.validHttps("http://example.org"),false,"cleartext");
        expect(BrowserSecurity.validHttps("https://example.org@evil.org"),false,"userinfo");
        expect(BrowserSecurity.validHttps("https://example.org\\@evil.org"),false,"backslash");
        expect(BrowserSecurity.validHttps("https://%65xample.org"),false,"encoded authority");
        expect(BrowserSecurity.validHttps("https://example.org:99999"),false,"port");
        expect(BrowserSecurity.validHttps("https://example.org:"),false,"empty port");
        expect(BrowserSecurity.validHttps("javascript:alert(1)"),false,"script scheme");
        expect(BrowserSecurity.validHttps("file:///data/local"),false,"local file");
        expect(BrowserSecurity.validHttps("https:///path"),false,"missing host");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads/system/context.js"),true,"YAN loader");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads/adfox/1092/getBulk/v2"),true,"adfox request");
        expect(ShieldRules.blockedRequest("yastatic.net","/pcode/adfox/loader.js"),true,"adfox loader");
        expect(ShieldRules.blockedRequest("yastatic.net","/partner-code-bundles/test.js"),true,"partner bundles");
        expect(ShieldRules.blockedRequest("sub.yandexadexchange.net","/"),true,"ad exchange");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads"),true,"exact ad endpoint");
        expect(ShieldRules.blockedRequest("yandex.ru","/adfox"),true,"exact adfox endpoint");
        expect(ShieldRules.blockedRequest("yandex.ru","/an/count/123"),true,"count descendant");
        expect(ShieldRules.blockedRequest("yandex.ru","/an/rtb"),true,"exact rtb endpoint");
        expect(ShieldRules.blockedRequest("yandex.ru","/an/counter-info"),false,"similar non-ad path");
        expect(ShieldRules.blockedRequest("yandex.ru","/an/rtb-help"),false,"similar rtb path");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads-settings"),false,"similar ads path");
        expect(ShieldRules.blockedRequest("yastatic.net","/pcode"),true,"exact CDN endpoint");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/adv"),true,"exact CDN ad directory");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/advancement/file.js"),false,"CDN segment boundary");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/ads-guide/file.js"),false,"CDN similar content path");
        expect(ShieldRules.blockedRequest("analytics.tiktok.com","/i18n/pixel/events.js"),true,"TikTok pixel");
        expect(ShieldRules.blockedRequest("analytics.tiktok.com","/i18n/pixel"),true,"TikTok pixel endpoint");
        expect(ShieldRules.blockedRequest("analytics.tiktok.com","/i18n/pixel-help"),false,"TikTok pixel path boundary");
        expect(ShieldRules.blockedRequest("www.tiktok.com","/i18n/pixel/events.js"),false,"TikTok main service");
        expect(ShieldRules.blockedRequest("analytics.tiktok.com.example.org","/i18n/pixel/events.js"),false,"TikTok host boundary");
        expect(ShieldRules.blockedRequest("px.ads.linkedin.com","/collect/"),true,"LinkedIn tracking pixel");
        expect(ShieldRules.blockedRequest("px.ads.linkedin.com","/collective"),false,"LinkedIn path boundary");
        expect(ShieldRules.blockedRequest("snap.licdn.com","/li.lms-analytics/insight.min.js"),true,"LinkedIn Insight Tag");
        expect(ShieldRules.blockedRequest("snap.licdn.com","/assets/image.png"),false,"ordinary LinkedIn CDN content");
        expect(ShieldRules.blockedRequest("www.linkedin.com","/login"),false,"LinkedIn login");
        for(int i=0;i<100;i++){
            expect(ShieldRules.blockedRequest("analytics.tiktok.com","/i18n/pixel/events.js"),true,"cached tracking path");
            expect(ShieldRules.blockedRequest("analytics.tiktok.com","/other"),false,"cache retains host policy, not path result");
        }
        String source="https://example.org/article";
        expect(ShieldRules.blockedRedirect(source,"https://popads.net/redirect",false),true,"automatic ad redirect");
        expect(ShieldRules.blockedRedirect(source,"https://sub.doubleclick.net/path",false),true,"ad redirect subdomain");
        expect(ShieldRules.blockedRedirect(source,"https://popads.net/redirect",true),false,"explicit user gesture");
        expect(ShieldRules.blockedRedirect(source,"https://popads.net.example.org/",false),false,"redirect host boundary");
        expect(ShieldRules.blockedRedirect(source,"https://accounts.google.com/login",false),false,"authentication redirect");
        expect(ShieldRules.blockedRedirect(source,"https://example.org/next",false),false,"same origin navigation");
        expect(ShieldRules.blockedRedirect(source,"https://payment.example.net/checkout",false),false,"payment redirect");
        expect(ShieldRules.blockedRedirect("https://yandex.ru/showcaptcha","https://doubleclick.net/",false),false,"verification compatibility");
        expect(ShieldRules.blockedRedirect("","https://popads.net/",false),false,"no confirmed source");
        expect(ShieldRules.blockedRedirect("https://sub.popads.net/","https://popads.net/next",false),false,"same ad domain deliberate browsing");
        expect(ShieldRules.blockedRedirect(source,"https://analytics.tiktok.com/i18n/pixel",false),false,"resource rule not applied to main navigation");
        expect(ShieldRules.blockedRedirect(source,"http://popads.net/",false),false,"HTTPS protection independent");
        expect(ShieldRules.blockedRequest("yandex.ru","/search/"),false,"search allowed");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/home/fonts/font.woff2"),false,"ordinary CDN allowed");
        expect(ShieldRules.blockedRequest("yandex.ru.example.org","/ads/system/context.js"),false,"domain boundary");
        expect(ShieldRules.blockedRequest("zaycev.net","/music/"),false,"site content allowed");
        expect(ShieldRules.blockedRequest("adserver.adriver.ru","/cgi-bin/erle.cgi"),true,"AdRiver");
        expect(ShieldRules.blockedRequest("ads.vk.com","/"),true,"VK ads");
        expect(ShieldRules.blockedRequest("vk.com","/feed"),false,"VK normal content");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/ads/file.js"),true,"ad CDN path");
        expect(ShieldRules.mailArticleHost("auto.mail.ru"),true,"Auto Mail targeted ads");
        expect(ShieldRules.mailArticleHost("lady.mail.ru"),true,"Lady Mail targeted ads");
        expect(ShieldRules.mailArticleHost("auto.mail.ru.example.org"),false,"target boundary");
        expect(ShieldRules.mailArticleHost("e.mail.ru"),false,"webmail excluded");
        expect(ShieldRules.blockedRequest("auto.mail.ru","/article/123"),false,"article allowed");
        expect(ShieldRules.blockedRequest("an.yandex.net","/"),true,"YAN network");
        expect(ShieldRules.blockedRequest("yabs.yandex.com","/"),true,"Yandex ad server");
        expect(ShieldRules.blockedRequest("yandex.net","/ads/system/context.js"),true,"YAN alternate domain");
        expect(ShieldRules.blockedRequest("yandex.net","/images/logo.png"),false,"regular image");
        expect(BackNavigation.previous(java.util.Arrays.asList("https://yandex.ru/search/?text=music","about:blank","https://zaycev.net/"),2,"https://zaycev.net/")==0,true,"back skips blank");
        expect(BackNavigation.previous(java.util.Arrays.asList("about:blank","https://zaycev.net/"),1,"https://zaycev.net/")==-1,true,"no prior page");
        expect(BackNavigation.previous(java.util.Arrays.asList("https://example.org/","https://zaycev.net/","https://zaycev.net/"),2,"https://zaycev.net/")==0,true,"skip duplicate");
        java.util.ArrayList<String> retained=new java.util.ArrayList<>(java.util.Arrays.asList("https://yandex.ru/search/?text=music","https://zaycev.net/"));
        expect("https://yandex.ru/search/?text=music".equals(BackNavigation.popPrevious(retained,"https://zaycev.net/")),true,"retained back");
        expect(retained.isEmpty(),true,"retained consumed");
        expect(PhotoSearchUrl.result("rpt=imageview&cbir_id=123%2F456")!=null,true,"photo search query");
        expect(PhotoSearchUrl.result("https://yandex.ru/images/search?rpt=imageview&cbir_id=123")!=null,true,"photo search URL");
        expect(PhotoSearchUrl.result("/images/search?cbir_id=123")!=null,true,"relative photo search URL");
        expect(PhotoSearchUrl.result("https://yandex.ru.example.org/images/search?cbir_id=123")==null,true,"photo host boundary");
        expect(PhotoSearchUrl.result("https://yandex.com/maps?cbir_id=123")==null,true,"photo path boundary");
        expect(PhotoSearchUrl.result("https://yandex.com/images/search?cbir_id=")==null,true,"missing photo id");
        expect(PhotoSearchUrl.result("http://yandex.com/images/search?cbir_id=123")==null,true,"photo HTTPS required");
        expect(PhotoSearchUrl.result("https://yandex.com:444/images/search?cbir_id=123")==null,true,"photo port");
        expect(ChromeScrollPolicy.decision(false,0,-45,35,36,24)==ChromeScrollPolicy.HIDE,true,"chrome hide after scroll");
        expect(ChromeScrollPolicy.decision(false,0,-45,0,36,24)==ChromeScrollPolicy.NONE,true,"no hide on non scrolling page");
        expect(ChromeScrollPolicy.decision(true,0,45,0,36,24)==ChromeScrollPolicy.SHOW,true,"chrome reveal on pull");
        expect(ChromeScrollPolicy.decision(false,80,-45,40,36,24)==ChromeScrollPolicy.NONE,true,"ignore horizontal gesture");
        expect(ChromeScrollPolicy.decision(false,0,-10,35,36,24)==ChromeScrollPolicy.NONE,true,"ignore tiny gesture");
        expect(ChromeScrollPolicy.decision(true,0,-45,35,36,24)==ChromeScrollPolicy.NONE,true,"remain hidden while reading");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-80,0,36,24,72)==ChromeScrollPolicy.HIDE,true,"nested site vertical swipe");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-45,0,36,24,72)==ChromeScrollPolicy.NONE,true,"nested short swipe ignored");
        expect(ChromeScrollPolicy.adaptiveDecision(false,60,-80,0,36,24,72)==ChromeScrollPolicy.NONE,true,"nested diagonal ignored");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-42,30,36,24,72)==ChromeScrollPolicy.HIDE,true,"regular scrolling retained");
        expect(ChromeScrollPolicy.adaptiveDecision(true,0,45,0,36,24,72)==ChromeScrollPolicy.SHOW,true,"reveal nested site");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,90,0,36,24,72)==ChromeScrollPolicy.NONE,true,"no hide on pull down");
        expect(ShieldRules.verificationPage("https://yandex.ru/showcaptcha?example=1"),true,"manual Yandex verification");
        expect(ShieldRules.verificationPage("https://www.yandex.com/showcaptcha"),true,"verification alternate host");
        expect(ShieldRules.filterPage("https://yandex.ru/search/?text=cat"),true,"normal search keeps filter");
        expect(ShieldRules.filterPage("https://yandex.ru/showcaptcha"),false,"verification compatibility");
        expect(ShieldRules.verificationPage("https://yandex.ru.example.org/showcaptcha"),false,"verification host boundary");
        expect(ShieldRules.verificationPage("https://yandex.ru/showcaptcha-other"),false,"verification path boundary");
        expect(ShieldRules.verificationPage("http://yandex.ru/showcaptcha"),false,"verification requires HTTPS");
        expect(ShieldRules.verificationPage("https://yandex.ru:444/showcaptcha"),false,"verification port boundary");
        expect(ChromeScrollPolicy.trackInputDismiss(true,false),true,"draft swipe works before keyboard insets or after keyboard hidden");
        expect(ChromeScrollPolicy.trackInputDismiss(false,true),true,"web input keyboard swipe remains enabled");
        expect(ChromeScrollPolicy.trackInputDismiss(true,true),true,"address and keyboard swipe tracked");
        expect(ChromeScrollPolicy.trackInputDismiss(false,false),false,"normal browsing does not track input dismissal");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(0,-36,24),true,"upward swipe hides keyboard");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(0,36,24),true,"downward swipe hides keyboard");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(3,10,24),false,"tap or short movement keeps keyboard");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(50,5,24),false,"horizontal swipe keeps keyboard");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(30,35,24),false,"diagonal swipe keeps keyboard");
        expect(ChromeScrollPolicy.keyboardDismissSwipe(10,24,24),true,"vertical swipe threshold");
        expect(ChromeScrollPolicy.hideLower(0,-45,36),true,"bottom upward swipe hides");
        expect(ChromeScrollPolicy.hideLower(0,45,36),false,"bottom downward swipe ignored");
        expect(ChromeScrollPolicy.hideLower(80,-45,36),false,"bottom horizontal swipe ignored");
        expect(ChromeScrollPolicy.hideLower(0,-12,36),false,"bottom short swipe ignored");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-30,80,56,32,96)==ChromeScrollPolicy.NONE,true,"stable chrome ignores tiny swipe");
        expect(ChromeScrollPolicy.adaptiveDecision(true,0,45,0,56,32,96)==ChromeScrollPolicy.NONE,true,"stable chrome ignores short reverse");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-70,50,56,32,96)==ChromeScrollPolicy.HIDE,true,"stable chrome deliberate scroll");
        expect(ChromeScrollPolicy.adaptiveDecision(true,0,70,0,56,32,96)==ChromeScrollPolicy.SHOW,true,"stable chrome deliberate reveal");
        expect(ChromeScrollPolicy.adaptiveDecision(false,0,-100,0,56,32,96)==ChromeScrollPolicy.HIDE,true,"stable chrome nested scroll");
        // Repeated same-host requests must still inspect their individual paths.
        for(int i=0;i<200;i++){
            expect(ShieldRules.blockedRequest("WWW.YANDEX.RU.","/ADS/file.js"),true,"cached Yandex advertising path");
            expect(ShieldRules.blockedRequest("WWW.YANDEX.RU.","/search/"),false,"cached host must not cache path");
            expect(ShieldRules.blockedRequest("yastatic.net","/pcode/file.js"),true,"cached CDN advertisement");
            expect(ShieldRules.blockedRequest("yastatic.net","/s3/font.woff2"),false,"cached CDN content");
            expect(ShieldRules.blockedRequest("ads.vk.com",null),true,"blocked host needs no path");
            expect(ShieldRules.blockedRequest("ads.vk.com.example.org","/ads/"),false,"cached suffix boundary");
            expect(ShieldRules.blockedRequest(null,"/ads/"),false,"null host");
        }
        // Force a cache-slot collision between a blocked and an allowed host.
        String blockedHost="doubleclick.net",collision=null;
        int blockedHash=blockedHost.hashCode();
        int bucket=(blockedHash^(blockedHash>>>16))&31;
        for(int i=0;i<10000;i++){
            String candidate="cdn"+i+".example.org";
            int hash=candidate.hashCode();
            if(((hash^(hash>>>16))&31)==bucket){collision=candidate;break;}
        }
        expect(collision!=null,true,"find cache collision");
        for(int i=0;i<100;i++){
            expect(ShieldRules.blockedRequest(blockedHost,"/script.js"),true,"blocked host after cache collision");
            expect(ShieldRules.blockedRequest(collision,"/script.js"),false,"allowed host after cache collision");
        }
        for(int i=0;i<128;i++)expect(ShieldRules.blockedRequest("static"+i+".example.org","/ads/file.js"),false,"bounded cache replacement");
        expect(ShieldRules.blockedRequest("doubleclick.net",null),true,"blocked host after eviction");
        expect(ShieldRules.blockedRequest("WWW.DOUBLECLICK.NET.",null),true,"case and trailing dot after eviction");
        expect(ShieldRules.blockedRequest("yastatic.net","/PCODE/loader.js"),true,"uppercase CDN advertising path");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/font.woff2"),false,"normal CDN path remains allowed");
        StringBuilder longHost=new StringBuilder();for(int i=0;i<260;i++)longHost.append('a');
        expect(ShieldRules.blockedRequest(longHost+".doubleclick.net","/"),true,"uncached long blocked host");
        expect(ShieldRules.blockedRequest(longHost+".example.org","/"),false,"uncached long allowed host");
        expect(ChromeScrollPolicy.rejectPull(0,-24,12),true,"upward scroll never starts refresh");
        expect(ChromeScrollPolicy.rejectPull(30,8,12),true,"horizontal gesture rejects refresh");
        expect(ChromeScrollPolicy.rejectPull(2,8,12),false,"small vertical movement remains candidate");
        expect(ChromeScrollPolicy.startPull(2,8,12),false,"small gesture does not refresh");
        expect(ChromeScrollPolicy.startPull(2,24,12),true,"deliberate downward pull");
        expect(ChromeScrollPolicy.startPull(24,30,12),false,"diagonal pull rejected");
        expect(ChromeScrollPolicy.abortPull(40,20,12),true,"horizontal drift aborts refresh");
        expect(ChromeScrollPolicy.abortPull(4,40,12),false,"vertical refresh remains armed");
        long gib=1073741824L;
        expect(DevicePerformancePolicy.baseTier(false,256,2*gib)==0,true,"2 GiB conservative budget");
        expect(DevicePerformancePolicy.baseTier(false,256,3*gib)==1,true,"3 GiB balanced budget");
        expect(DevicePerformancePolicy.baseTier(false,256,8*gib)==2,true,"large memory standard budget");
        expect(DevicePerformancePolicy.baseTier(true,512,8*gib)==0,true,"Android low RAM flag takes priority");
        expect(DevicePerformancePolicy.effectiveTier(true,2,2)==0,true,"critical pressure reduces preview budget");
        expect(DevicePerformancePolicy.effectiveTier(false,0,0)==2,true,"Eco disabled keeps normal budget without pressure");
        expect(DevicePerformancePolicy.effectiveTier(false,2,1)==1,true,"memory pressure reduces budget even with Eco disabled");
        expect(DevicePerformancePolicy.effectiveTier(false,2,2)==0,true,"critical pressure overrides Eco setting");
        expect(DevicePerformancePolicy.canReclaimBackground(false,true,false,false,false),true,"idle background WebView is reclaimable");
        expect(DevicePerformancePolicy.canReclaimBackground(true,true,false,false,true),false,"current tab is never reclaimed");
        expect(DevicePerformancePolicy.canReclaimBackground(false,true,true,false,true),false,"file and photo work is protected");
        expect(DevicePerformancePolicy.canReclaimBackground(false,true,false,true,false),false,"loading background page is retained outside critical pressure");
        expect(DevicePerformancePolicy.canReclaimBackground(false,true,false,true,true),true,"critical pressure can reclaim loading background page");
        expect(DevicePerformancePolicy.shouldKeepMostRecentBackground(2,false),true,"retain one recent background site with headroom");
        expect(DevicePerformancePolicy.shouldKeepMostRecentBackground(0,false),false,"release all eligible background sites at exhausted budget");
        expect(DevicePerformancePolicy.shouldKeepMostRecentBackground(2,true),false,"critical pressure does not retain extra WebViews");
        expect(DevicePerformancePolicy.shouldTrimBackgroundWebViews(10),true,"running-low signal triggers background reclamation");
        expect(DevicePerformancePolicy.shouldTrimBackgroundWebViews(15),true,"running-critical signal triggers background reclamation");
        expect(DevicePerformancePolicy.shouldTrimBackgroundWebViews(20),false,"ordinary app switch does not reclaim website tabs");
        expect(DevicePerformancePolicy.shouldTrimBackgroundWebViews(40),true,"background memory signal triggers reclamation");
        expect(DevicePerformancePolicy.previewLimit(0)==4&&DevicePerformancePolicy.previewWidth(0)==160,true,"economical preview size");
        expect(DevicePerformancePolicy.frameBudgetNs(60f)==16666667L,true,"60 Hz budget");
        expect(DevicePerformancePolicy.frameBudgetNs(90f)==11111111L,true,"90 Hz budget");
        expect(DevicePerformancePolicy.frameBudgetNs(120f)==8333333L,true,"120 Hz budget");
        expect(DevicePerformancePolicy.frameBudgetNs(Float.NaN)==16666667L,true,"invalid display rate fallback");
        expect(TabViewport.clamp(-20)==0,true,"negative saved scroll offset is rejected");
        expect(TabViewport.clamp(6000000)==5000000,true,"saved scroll offset is bounded");
        expect(TabViewport.cssOffset(240,2f)==120,true,"scroll offset normalized to CSS pixels");
        expect(TabViewport.cssOffset(240,Float.NaN)==240,true,"invalid zoom scale safely defaults to one");
        expect(TabViewport.cssOffset(240,0f)==240,true,"zero zoom scale safely defaults to one");
        expect(TabViewport.hasPosition(0,120),true,"vertical position requires restoration");
        expect(TabViewport.hasPosition(-10,0),false,"invalid position does not require restoration");
        String viewportScript=TabViewport.restoreScript(-10,6000000);
        expect(viewportScript.contains("var x=0,y=5000000"),true,"restore script clamps untrusted coordinates");
        expect(viewportScript.contains("window.scrollTo"),true,"restore script applies viewport position");
        expect(viewportScript.contains("setTimeout(r,420)"),true,"restore retries after late page layout");
        NavigationTiming timing=new NavigationTiming();
        expect(timing.dispatchMs()==-1&&timing.startMs()==-1,true,"initial navigation measurements absent");
        timing.dispatch("https://example.org/",100,107);
        expect(timing.dispatchMs()==7&&timing.startMs()==-1,true,"local dispatch measured before callback");
        timing.started("https://example.org/",132);
        expect(timing.dispatchMs()==7&&timing.startMs()==32,true,"matching direct navigation timing");
        timing.started("https://example.org/redirect",150);
        expect(timing.startMs()==-1&&timing.dispatchMs()==-1,true,"redirect clears stale timing");
        timing.dispatch("https://example.org/",200,205);
        timing.started("https://other.example/",220);
        expect(timing.startMs()==-1,true,"unrelated callback does not get direct timing");
        timing.dispatch("https://example.org/",300,305);
        timing.started("https://example.org/",30306);
        expect(timing.startMs()==-1,true,"expired callback not attributed");
        timing.dispatch("https://example.org/",500,499);
        expect(timing.dispatchMs()==-1,true,"invalid clock ordering rejected");
        timing.dispatch("https://example.org/",600,600);
        timing.reset();
        timing.started("https://example.org/",620);
        expect(timing.dispatchMs()==-1&&timing.startMs()==-1,true,"cancelled command cannot receive later timing");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,false,false,0,0,2),false,"critical pressure avoids automatic preview");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,false,5000,1,1),false,"pressure avoids stale preview redraw on switch");
        expect(DevicePerformancePolicy.shouldCapturePreview(true,false,false,0,0,2),true,"explicit tab picker may capture under pressure");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,true,2000,0,0),false,"economical tier reuses preview longer");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,true,2400,0,0),true,"economical preview expires");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,true,1200,1,0),false,"balanced tier reuses preview");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,true,800,2,0),true,"standard tier retains original refresh cadence");
        expect(DevicePerformancePolicy.shouldCapturePreview(false,true,false,1,2,0),true,"new navigation invalidates cached preview");
        expect(DevicePerformancePolicy.shouldCapturePreview(true,true,true,799,0,0),false,"explicit capture avoids duplicate fresh preview");
        expect(DevicePerformancePolicy.shouldCapturePreview(true,true,true,800,0,0),true,"explicit tab picker preserves original refresh interval");
        expect(DevicePerformancePolicy.sessionSaveDelay(false)==250L,true,"foreground session persistence stays responsive");
        expect(DevicePerformancePolicy.sessionSaveDelay(true)==1500L,true,"background session changes coalesce");
        expect(DevicePerformancePolicy.viewportIdleDelay(false)==900L,true,"foreground scroll save interval preserved");
        expect(DevicePerformancePolicy.viewportIdleDelay(true)==3000L,true,"background viewport wakeups reduced");
        expect(DevicePerformancePolicy.thermalPressure(-1)==0,true,"unsupported thermal API is neutral");
        expect(DevicePerformancePolicy.thermalPressure(1)==0,true,"light thermal load keeps optional work");
        expect(DevicePerformancePolicy.thermalPressure(2)==1&&DevicePerformancePolicy.thermalPressure(3)==1,true,"moderate and severe thermal load reduce optional work");
        expect(DevicePerformancePolicy.thermalPressure(4)==2&&DevicePerformancePolicy.thermalPressure(6)==2,true,"critical and emergency thermal load minimize optional work");
        expect(DevicePerformancePolicy.optionalWorkTier(false,0,0,3)==1,true,"thermal response works with Eco disabled");
        expect(DevicePerformancePolicy.optionalWorkTier(false,2,2,2)==0,true,"combined pressure uses stronger constraint");
        expect(DevicePerformancePolicy.optionalWorkTier(true,2,1,1)==1,true,"memory pressure remains effective");
        expect(DevicePerformancePolicy.optionalWorkTier(false,2,0,0)==2,true,"normal status restores full optional budget");
        expect(DevicePerformancePolicy.allowTabAnimation(false,false,0,0),true,"normal foreground permits switch animation");
        expect(DevicePerformancePolicy.allowTabAnimation(false,false,0,3),false,"thermal load suppresses optional switch animation");
        expect(DevicePerformancePolicy.allowTabAnimation(false,false,1,0),false,"memory pressure suppresses optional switch animation");
        expect(DevicePerformancePolicy.allowTabAnimation(true,false,0,0),false,"Eco animation behavior retained");
        expect(DevicePerformancePolicy.allowTabAnimation(false,true,0,0),false,"background animations disabled");
        expect(DevicePerformancePolicy.shouldTrimHomes(0,0),false,"no idle work on empty background");
        expect(DevicePerformancePolicy.shouldTrimHomes(1,0),true,"economical tier releases idle home");
        expect(DevicePerformancePolicy.shouldTrimHomes(1,1),false,"balanced tier retains one idle home");
        expect(DevicePerformancePolicy.shouldTrimHomes(1,2),false,"standard tier retains one idle home");
        expect(DevicePerformancePolicy.shouldTrimHomes(2,2),true,"excess idle home triggers reclamation");
        NetworkDiagnostics counters=new NetworkDiagnostics();
        expect(Double.isNaN(counters.snapshot().blockedPercent()),true,"no percentage without checked requests");
        Thread[] workers=new Thread[4];
        for(int i=0;i<workers.length;i++){
            workers[i]=new Thread(()->{
                for(int j=0;j<1000;j++){counters.allowed();counters.allowed();counters.blocked();counters.bypassed();}
            });
            workers[i].start();
        }
        for(Thread worker:workers)try{worker.join();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
        NetworkDiagnostics.Snapshot stats=counters.snapshot();
        expect(stats.allowed==8000&&stats.blocked==4000&&stats.bypassed==4000,true,"concurrent request outcomes");
        expect(stats.checked()==12000&&stats.observed()==16000,true,"bypassed requests excluded from checked total");
        expect(Math.abs(stats.blockedPercent()-100d/3)<0.00001,true,"blocked share uses checked requests");
        expect(counters.blockedCount()==4000,true,"Shield dashboard shares blocked counter");
        String filterFile="sha256 b81e7af2affc13d9344a100ce5e0917dc6559265dec7689e29e1298c58602ac4\nanalytics.twitter.com\nstatic.ads-twitter.com\n";
        try{
            java.util.Set<String> extra=ShieldFilterList.parse(filterFile);
            expect(extra.size()==2,true,"two valid filter hosts");
            expect(ShieldFilterList.blocks(extra,"STATIC.ADS-TWITTER.COM."),true,"exact normalized supplemental host");
            expect(ShieldFilterList.blocks(extra,"static.ads-twitter.com.example.org"),false,"host suffix attack rejected");
            expect(ShieldFilterList.blocks(extra,"sub.static.ads-twitter.com"),false,"no implicit subdomain rules");
            expect(ShieldFilterList.blocks(extra,"twitter.com"),false,"ordinary host unchanged");
            expect(ShieldFilterList.blocks(extra,null),false,"null host");
            java.util.Set<String> noExtra=java.util.Collections.emptySet();
            String cachedHost="static.ads-twitter.com";
            expect(ShieldRules.resourcePolicy(cachedHost,noExtra)==ShieldRules.ResourcePolicy.ALLOW,true,"host allowed before filter update");
            for(int i=0;i<100;i++)
                expect(ShieldRules.resourcePolicy(cachedHost,extra)==ShieldRules.ResourcePolicy.BLOCK,true,"updated supplemental decision reused");
            expect(ShieldRules.resourcePolicy("STATIC.ADS-TWITTER.COM.",extra)==ShieldRules.ResourcePolicy.BLOCK,true,"supplemental normalization preserved");
            expect(ShieldRules.resourcePolicy("sub."+cachedHost,extra)==ShieldRules.ResourcePolicy.ALLOW,true,"exact supplemental matching preserved");
            expect(ShieldRules.resourcePolicy(cachedHost,noExtra)==ShieldRules.ResourcePolicy.ALLOW,true,"removed filter immediately invalidates cache");
            expect(ShieldRules.resourcePolicy("doubleclick.net",noExtra)==ShieldRules.ResourcePolicy.BLOCK,true,"built-in block survives filter replacement");
            ShieldRules.ResourcePolicy pathPolicy=ShieldRules.resourcePolicy("yastatic.net",extra);
            expect(ShieldRules.blockedResource(pathPolicy,"/pcode/ad.js"),true,"cached host still checks ad path");
            expect(ShieldRules.blockedResource(pathPolicy,"/pcodebook"),false,"endpoint prefix boundary remains exact");
            expect(ShieldRules.blockedResource(pathPolicy,"/pcode"),true,"exact endpoint remains blocked");
            expect(ShieldRules.blockedResource(pathPolicy,"/ordinary.js"),false,"cached host still allows ordinary path");

            try{extra.clear();throw new AssertionError("mutable snapshot");}catch(UnsupportedOperationException expected){}
        }catch(java.io.IOException e){throw new AssertionError(e);}
        for(String invalid:new String[]{filterFile.replace("analytics","tracker"),filterFile.substring(0,filterFile.length()-1),"invalid"," ".repeat(65537)}){
            try{ShieldFilterList.parse(invalid);throw new AssertionError("invalid filter accepted");}catch(java.io.IOException expected){}
        }
        java.util.Map<String,Integer> siteRules=java.util.Collections.emptyMap();
        java.util.Set<String> noExceptions=java.util.Collections.emptySet();
        siteRules=SiteProtection.changed(siteRules,"example.org",SiteProtection.NETWORK,false);
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"example.org",SiteProtection.NETWORK),false,"site network opt out");
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"example.org",SiteProtection.COSMETIC),true,"independent cosmetics");
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"other.example.org",SiteProtection.NETWORK),true,"exact host scope");
        siteRules=SiteProtection.changed(siteRules,"example.org",SiteProtection.POPUPS,false);
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"example.org",SiteProtection.POPUPS),false,"site popup opt out");
        expect(SiteProtection.decode(SiteProtection.encode(siteRules)).equals(siteRules),true,"persistent site rule round trip");
        expect(SiteProtection.enabled(false,noExceptions,siteRules,"example.org",SiteProtection.COSMETIC),false,"global disable takes priority");
        expect(SiteProtection.enabled(true,java.util.Collections.singleton("example.org"),siteRules,"example.org",SiteProtection.COSMETIC),false,"whole site exception takes priority");
        siteRules=SiteProtection.changed(siteRules,"example.org",SiteProtection.NETWORK,true);
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"example.org",SiteProtection.NETWORK),true,"restore one feature");
        expect(SiteProtection.enabled(true,noExceptions,siteRules,"example.org",SiteProtection.POPUPS),false,"retain other feature");
        siteRules=SiteProtection.changed(siteRules,"example.org",SiteProtection.POPUPS,true);
        expect(siteRules.isEmpty(),true,"no redundant default entries");
        expect(SiteProtection.decode(new java.util.HashSet<>(java.util.Arrays.asList("9:example.org","x:example.org","1:","invalid"))).isEmpty(),true,"ignore malformed preferences");
        int autoMask=AutoCleanPolicy.changed(0,AutoCleanPolicy.JOURNAL,true);
        expect(AutoCleanPolicy.effective(false,autoMask)==0,true,"auto clean master switch defaults off");
        expect(AutoCleanPolicy.effective(true,0)==0,true,"no implicit cleanup");
        expect(AutoCleanPolicy.selected(autoMask,AutoCleanPolicy.JOURNAL),true,"journal selected");
        expect(AutoCleanPolicy.selected(autoMask,AutoCleanPolicy.COOKIES),false,"cookies not implicitly selected");
        autoMask=AutoCleanPolicy.changed(autoMask,AutoCleanPolicy.CACHE,true);
        expect(AutoCleanPolicy.selected(autoMask,AutoCleanPolicy.JOURNAL)&&AutoCleanPolicy.selected(autoMask,AutoCleanPolicy.CACHE),true,"independent categories");
        autoMask=AutoCleanPolicy.changed(autoMask,AutoCleanPolicy.JOURNAL,false);
        expect(autoMask==AutoCleanPolicy.CACHE,true,"disable one category");
        expect(AutoCleanPolicy.sanitize(255)==AutoCleanPolicy.ALL,true,"unknown bits ignored");
        expect(AutoCleanPolicy.changed(autoMask,128,true)==autoMask,true,"unknown category ignored");
        expect("https://example.org/article?q=a%20b#section".equals(LinkPrivacy.clean("https://example.org/article?utm_source=ad&q=a%20b&fbclid=123#section")),true,"remove tracking while preserving raw search and fragment");
        expect("https://example.org/".equals(LinkPrivacy.clean("https://example.org/?gclid=123")),true,"remove empty tracking-only query");
        expect("https://example.org/?q=a+b&q=c%2Fd".equals(LinkPrivacy.clean("https://example.org/?q=a+b&UTM_MEDIUM=ad&q=c%2Fd")),true,"preserve duplicates and encoding");
        expect("https://example.org/?q=abc".equals(LinkPrivacy.clean("https://example.org/?%75tm_source=x&q=abc")),true,"encoded tracking key");
        for(String unchanged:new String[]{
            "https://example.org/?q=abc",
            "https://example.org/oauth/callback?utm_source=x&code=abc&state=xyz",
            "https://example.org/download/file?utm_source=x",
            "https://example.org/?X-Amz-Signature=abc&utm_source=x",
            "https://example.org/?signature=abc&fbclid=123",
            "https://example.org/?token=abc&gclid=123",
            "https://example.org/?utm_source=x;id=2",
            "https://example.org/?utm_source=x&&q=1",
            "https://example.org/#fragment?utm_source=x",
            "https://example.org/?utm_source_extra=x",
            "http://example.org/?utm_source=x",
            "https://example.org@evil.org/?utm_source=x",
            "https://example.org/?utm_source=%ZZ"
        })expect(unchanged.equals(LinkPrivacy.clean(unchanged)),true,"preserve sensitive or ambiguous URL");
        expect(LinkPrivacy.clean(null)==null,true,"null link");
        java.util.Set<String> fileBlocks=SitePermissionPolicy.changed(java.util.Collections.emptySet(),"https://Example.org:443/path?q=1",false);
        expect(fileBlocks.contains("https://example.org"),true,"canonical HTTPS origin");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://example.org/next"),false,"blocked origin");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://example.org:443/next"),false,"default port equivalent");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://example.org:8443/next"),true,"distinct port");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://sub.example.org/"),true,"distinct subdomain");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://example.org.evil.org/"),true,"no suffix matching");
        expect(SitePermissionPolicy.allowsFiles(false,fileBlocks,"https://other.example/"),false,"global disable takes priority");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"http://example.org/"),false,"insecure origin");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,"https://example.org@evil.org/"),false,"userinfo rejected");
        expect(SitePermissionPolicy.allowsFiles(true,fileBlocks,null),false,"missing origin");
        expect(SitePermissionPolicy.changed(fileBlocks,"https://example.org/",true).isEmpty(),true,"restore site default");
        expect(SitePermissionPolicy.normalized(new java.util.HashSet<>(java.util.Arrays.asList("https://example.org","https://example.org/path","http://example.org","invalid"))).equals(fileBlocks),true,"reject malformed stored entries");
        expect("https://xn--e1afmkfd.xn--p1ai".equals(SitePermissionPolicy.origin("https://пример.рф/")),true,"IDN normalization");
        expect("".equals(ReleaseNotes.plain(null)),true,"missing release notes");
        expect("".equals(ReleaseNotes.plain("  \r\n ")),true,"empty release notes");
        expect("Новые функции\n• Privacy".equals(ReleaseNotes.plain("Новые функции\r\n• Privacy")),true,"preserve readable Russian changelog");
        expect("abc".equals(ReleaseNotes.plain("a\u202Eb\u0000c")),true,"remove direction override and control characters");
        expect("<script>x</script>".equals(ReleaseNotes.plain("<script>x</script>")),true,"notes remain plain text");
        StringBuilder oversizedNotes=new StringBuilder();for(int i=0;i<7000;i++)oversizedNotes.append('a');
        expect(ReleaseNotes.plain(oversizedNotes.toString()).length()==ReleaseNotes.LIMIT+2,true,"bound release notes");
        expect("Ожидает Wi-Fi".equals(DownloadStatus.paused(3)),true,"download waiting for Wi-Fi");
        expect("Нет подключения к сети".equals(DownloadStatus.paused(2)),true,"download waiting for network");
        expect("Ожидает повторной попытки".equals(DownloadStatus.paused(1)),true,"download retry scheduled");
        expect("Недостаточно места".equals(DownloadStatus.failed(1006)),true,"download disk full");
        expect("Сервер отказал в доступе".equals(DownloadStatus.failed(403)),true,"download forbidden");
        expect("Файл недоступен на сервере".equals(DownloadStatus.failed(404)),true,"download not found");
        expect("Ошибка сервера · HTTP 503".equals(DownloadStatus.failed(503)),true,"download unavailable");
        expect("Ошибка загрузки".equals(DownloadStatus.failed(0)),true,"unknown download error");
        expect(DownloadStatus.percent(5,10)==50,true,"download percent");
        expect(DownloadStatus.percent(-1,10)==0,true,"negative downloaded bytes");
        expect(DownloadStatus.percent(9,-1)==0,true,"unknown length");
        expect(DownloadStatus.percent(Long.MAX_VALUE,Long.MAX_VALUE)==100,true,"large download complete");
        expect(DownloadStatus.percent(20,10)==100,true,"download percentage bounded");
        expect("• Новая функция".equals(ReleaseNotes.description("Avrora Mobile 1.0.16 — Privacy 1.0\n\nЧто нового\n\n• Новая функция")),true,"remove duplicate changelog title");
        expect("• Новая функция".equals(ReleaseNotes.description("• Новая функция")),true,"preserve reconstructed history");
        expect("".equals(ReleaseNotes.description(null)),true,"missing description");
        expect("Что нового в браузере".equals(ReleaseNotes.description("Что нового в браузере")),true,"preserve ordinary text");
        DownloadRate meter=new DownloadRate();
        expect(meter.sample(0,1000)==0,true,"initial download rate unknown");
        expect(meter.sample(1000,2000)==1000,true,"transfer bytes per second");
        expect(meter.sample(3000,3000)==1350,true,"smooth changing throughput");
        expect(meter.sample(3000,4000)==0,true,"stall clears speed");
        expect(meter.sample(4000,5000)==1000,true,"resume measures fresh speed");
        expect(meter.sample(200,6000)==0,true,"restarted download clears sample");
        expect(meter.sample(1000,17000)==0,true,"long sample gap discarded");
        expect(meter.sample(2000,16000)==0,true,"clock discontinuity discarded");
        meter.reset();
        expect(meter.sample(2000,18000)==0,true,"panel reopen resets rate");
        expect(DownloadRate.remainingSeconds(200,1000,300)==3,true,"ETA rounded up");
        expect(DownloadRate.remainingSeconds(200,-1,300)==-1,true,"unknown total hides ETA");
        expect(DownloadRate.remainingSeconds(200,1000,0)==-1,true,"no speed hides ETA");
        expect(DownloadRate.remainingSeconds(1000,1000,300)==-1,true,"finished transfer hides ETA");
        expect(DownloadRate.remainingSeconds(0,Long.MAX_VALUE,1)==Long.MAX_VALUE,true,"large ETA avoids overflow");
        expect("2 мин 5 с".equals(DownloadRate.duration(125)),true,"format ETA");
        String own="com.avrora.mobile";
        expect(SitePermissionPolicy.pickerAuthorityAllowed("com.android.providers.media.documents",own,"com.android.providers.media",true),true,"granted document URI");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("com.android.providers.media.documents",own,"com.android.providers.media",false),false,"missing read grant");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("com.avrora.mobile.updates",own,own,true),false,"private update provider");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("com.avrora.mobile.inspectedapks",own,null,true),false,"private APK provider even if unresolved");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("COM.AVRORA.MOBILE.UPDATES",own,null,true),false,"case variant of own authority");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("custom.authority",own,own,true),false,"own provider with alternative authority");
        expect(SitePermissionPolicy.pickerAuthorityAllowed(null,own,null,true),false,"missing authority");
        expect(SitePermissionPolicy.pickerAuthorityAllowed("com.avrora.mobileother",own,"com.avrora.mobileother",true),true,"distinct provider");
        System.out.println("Shield rule and URL smoke tests passed");
    }
}
