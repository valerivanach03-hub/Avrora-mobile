package com.avrora.mobile;
import java.util.*;
final class ShieldRules {
    private static final Set<String> DOMAINS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com",
        "adnxs.com","adsrvr.org","adform.net","advertising.com","rubiconproject.com","pubmatic.com",
        "openx.net","criteo.com","criteo.net","casalemedia.com","smartadserver.com","bidswitch.net",
        "contextweb.com","demdex.net","bluekai.com","quantserve.com","scorecardresearch.com","moatads.com",
        "adroll.com","taboola.com","outbrain.com","mgid.com","revcontent.com","propellerads.com",
        "popads.net","popcash.net","adsterra.com","exoclick.com","trafficjunky.net","adfox.ru",
        "an.yandex.ru","mc.yandex.ru","google-analytics.com","analytics.google.com","hotjar.com",
        "hotjar.io","mouseflow.com","clarity.ms","mathtag.com","rlcdn.com","serving-sys.com","yieldmo.com","media.net",
        "adnxs-simple.com","lijit.com","smaato.net","smaato.com","inmobi.com","adcolony.com",
        "applovin.com","unityads.unity3d.com","adition.com","adscale.de","adtech.de","adtechus.com",
        "adsafeprotected.com","doubleverify.com","iasds01.com","teads.tv","spotxchange.com",
        "indexexchange.com","sharethrough.com","33across.com","advertising.yahoo.com",
        "bat.bing.com","stats.g.doubleclick.net","yandexadexchange.net","yabs.yandex.ru","yabs.yandex.net","awaps.yandex.net","adfstat.yandex.ru","ads.yandex.com","ads.yandex.ru","adfox.yandex.ru","an.yandex.com","mc.yandex.com","admetrica.ru","adriver.ru","adfox.net","adfox.com","ad.mail.ru","ads.vk.com","ad.adriver.ru","adserver.adriver.ru","an.yandex.net","yabs.yandex.com","ads.yandex.net"

    )));
    static String host(String input){
        if(input==null)return "";String h=input.toLowerCase(Locale.ROOT);
        while(h.endsWith("."))h=h.substring(0,h.length()-1);
        return h.startsWith("www.")?h.substring(4):h;
    }
    static boolean blocked(String input){
        return blockedHost(host(input));
    }
    private static boolean blockedHost(String h){
        while(!h.isEmpty()){
            if(DOMAINS.contains(h))return true;
            int dot=h.indexOf('.');if(dot<0)break;h=h.substring(dot+1);
        }
        return false;
    }
    static boolean matches(String h,String domain){return h.equals(domain)||h.endsWith("."+domain);}
    static boolean mailArticleHost(String h){return matches(h,"auto.mail.ru")||matches(h,"lady.mail.ru")||matches(h,"news.mail.ru")||matches(h,"sport.mail.ru")||matches(h,"hi-tech.mail.ru")||matches(h,"finance.mail.ru")||matches(h,"health.mail.ru")||matches(h,"horo.mail.ru")||matches(h,"deti.mail.ru");}
    // The verification page is not an advertisement. Do not interfere with
    // its user-facing challenge. This does not solve or submit the CAPTCHA.
    static boolean verificationPage(String raw){
        if(!BrowserSecurity.validHttps(raw))return false;
        try{
            java.net.URI u=new java.net.URI(raw);
            String h=host(u.getHost());
            if(u.getPort()!=-1&&u.getPort()!=443)return false;
            if(!(h.equals("yandex.ru")||h.equals("yandex.com")||h.equals("yandex.by")||h.equals("yandex.kz")||h.equals("ya.ru")||h.equals("m.yandex.ru")))return false;
            String p=u.getPath();
            return "/showcaptcha".equals(p)||"/showcaptcha/".equals(p);
        }catch(Exception e){return false;}
    }
    static boolean filterPage(String url){return !verificationPage(url);}
    enum ResourcePolicy { ALLOW, BLOCK, YANDEX_PATH, YASTATIC_PATH }
    private static final class HostDecision {
        final String rawHost;final ResourcePolicy policy;
        HostDecision(String rawHost,ResourcePolicy policy){this.rawHost=rawHost;this.policy=policy;}
    }
    // A one-entry cache per request worker avoids locks and unbounded retention.
    // Only host classifications are cached; never cache a page exception or a URL.
    private static final ThreadLocal<HostDecision> LAST_HOST=new ThreadLocal<>();
    static ResourcePolicy resourcePolicy(String hostname){
        if(hostname==null)return ResourcePolicy.ALLOW;
        HostDecision previous=LAST_HOST.get();
        if(previous!=null&&hostname.equals(previous.rawHost))return previous.policy;
        String h=host(hostname);ResourcePolicy policy;
        if(blockedHost(h))policy=ResourcePolicy.BLOCK;
        else if(matches(h,"yandex.ru")||matches(h,"yandex.com")||matches(h,"yandex.by")||matches(h,"yandex.kz")||matches(h,"ya.ru")||matches(h,"yandex.net"))policy=ResourcePolicy.YANDEX_PATH;
        else if(matches(h,"yastatic.net"))policy=ResourcePolicy.YASTATIC_PATH;
        else policy=ResourcePolicy.ALLOW;
        LAST_HOST.set(new HostDecision(hostname,policy));
        return policy;
    }
    static boolean blockedResource(ResourcePolicy policy,String path){
        if(policy==ResourcePolicy.BLOCK)return true;
        if(policy==ResourcePolicy.ALLOW)return false;
        String p=path==null?"":path.toLowerCase(Locale.ROOT);
        if(policy==ResourcePolicy.YANDEX_PATH)
            return p.startsWith("/ads/")||p.startsWith("/an/count")||p.startsWith("/an/rtb")||p.startsWith("/adfox/");
        return p.startsWith("/pcode/")||p.startsWith("/partner-code-bundles/")||p.startsWith("/s3/adv/")||p.startsWith("/s3/yandex-ad-network/")||p.startsWith("/s3/rtb/")||p.startsWith("/safeframe/")||p.startsWith("/s3/ads/");
    }
    static boolean blockedRequest(String hostname,String path){
        return blockedResource(resourcePolicy(hostname),path);
    }
    static final String COSMETIC_CSS="ins.adsbygoogle,iframe[src*='doubleclick.net/'],iframe[src*='googlesyndication.com/'],[data-ad-client][data-ad-slot],div[id^='google_ads_iframe_'],div[id^='div-gpt-ad-'],[id^='yandex_rtb_'],[id^='yandex-rtb-'],[data-adfox-id],iframe[src*='yandexadexchange.net/'],iframe[src*='an.yandex.ru/'],iframe[src*='yandex.ru/ads/'],iframe[src*='yastatic.net/pcode/'],iframe[src*='adriver.ru/'],iframe[src*='adfox.ru/'],[id^='adfox_'],[id^='adfox-']{display:none!important;}";
}
