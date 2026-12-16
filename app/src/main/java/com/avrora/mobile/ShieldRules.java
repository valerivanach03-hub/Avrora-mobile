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
    static boolean matches(String h,String domain){
        int offset=h.length()-domain.length();
        return offset>=0&&h.endsWith(domain)&&(offset==0||h.charAt(offset-1)=='.');
    }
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
    // Restrict automatic top-level navigation only to dedicated ad-network
    // destinations. Never reuse all resource rules for main-frame navigation.
    private static final String[] REDIRECT_AD_HOSTS={
        "popads.net","popcash.net","propellerads.com","adsterra.com","exoclick.com",
        "doubleclick.net","googleadservices.com","yabs.yandex.ru","yabs.yandex.net","yabs.yandex.com"
    };
    static boolean blockedRedirect(String source,String destination,boolean gesture){
        if(gesture||!BrowserSecurity.validHttps(source)||!BrowserSecurity.validHttps(destination)||verificationPage(source))return false;
        try{
            String from=host(new java.net.URI(source).getHost());
            String to=host(new java.net.URI(destination).getHost());
            if(from.isEmpty()||to.isEmpty()||from.equals(to))return false;
            for(String domain:REDIRECT_AD_HOSTS)
                if(matches(to,domain)&&!matches(from,domain))return true;
        }catch(Exception ignored){}
        return false;
    }
    enum ResourcePolicy { ALLOW, BLOCK, YANDEX_PATH, YASTATIC_PATH, TIKTOK_PIXEL, LINKEDIN_PIXEL, LINKEDIN_SCRIPT }
    // Pages typically alternate between several resource/CDN hosts.
    // Keep a small, bounded direct-mapped cache per request worker. No locks,
    // paths, URLs, page exceptions or response bodies are retained here.
    private static final int HOST_CACHE_SIZE=32;
    private static final class HostCache {
        final String[] keys=new String[HOST_CACHE_SIZE];
        final ResourcePolicy[] values=new ResourcePolicy[HOST_CACHE_SIZE];
        java.lang.ref.WeakReference<Set<String>> supplemental=new java.lang.ref.WeakReference<>(null);
        void useSnapshot(Set<String> hosts){
            if(supplemental.get()==hosts)return;
            Arrays.fill(keys,null);
            Arrays.fill(values,null);
            supplemental=new java.lang.ref.WeakReference<>(hosts);
        }
    }
    private static final ThreadLocal<HostCache> HOST_CACHE=new ThreadLocal<>();
    static ResourcePolicy resourcePolicy(String hostname){
        return resourcePolicy(hostname,Collections.emptySet());
    }
    // Supplemental lists are immutable snapshots. A replacement invalidates the
    // worker's cached decisions immediately, without retaining obsolete lists.
    static ResourcePolicy resourcePolicy(String hostname,Set<String> supplemental){
        if(hostname==null)return ResourcePolicy.ALLOW;
        HostCache cache=null;int index=0;
        // Never retain unusually long input, even if a caller supplies it.
        if(hostname.length()<=254){
            cache=HOST_CACHE.get();
            if(cache==null){cache=new HostCache();HOST_CACHE.set(cache);}
            cache.useSnapshot(supplemental);
            int hash=hostname.hashCode();index=(hash^(hash>>>16))&(HOST_CACHE_SIZE-1);
            if(hostname.equals(cache.keys[index]))return cache.values[index];
        }
        String h=host(hostname);ResourcePolicy policy;
        if(blockedHost(h)||ShieldFilterList.blocks(supplemental,hostname))policy=ResourcePolicy.BLOCK;
        else if(matches(h,"yandex.ru")||matches(h,"yandex.com")||matches(h,"yandex.by")||matches(h,"yandex.kz")||matches(h,"ya.ru")||matches(h,"yandex.net"))policy=ResourcePolicy.YANDEX_PATH;
        else if(matches(h,"yastatic.net"))policy=ResourcePolicy.YASTATIC_PATH;
        // Scope tracking rules to documented collection hosts and paths.
        else if(h.equals("analytics.tiktok.com"))policy=ResourcePolicy.TIKTOK_PIXEL;
        else if(h.equals("px.ads.linkedin.com"))policy=ResourcePolicy.LINKEDIN_PIXEL;
        else if(h.equals("snap.licdn.com"))policy=ResourcePolicy.LINKEDIN_SCRIPT;
        else policy=ResourcePolicy.ALLOW;
        if(cache!=null){cache.keys[index]=hostname;cache.values[index]=policy;}
        return policy;
    }
    // A path rule covers an endpoint or its descendants, not similarly
    // named content. WebView supplies the decoded path without the query.
    private static boolean endpoint(String path,String prefix){
        int n=prefix.length();
        return path.startsWith(prefix)&&(path.length()==n||path.charAt(n)=='/');
    }
    static boolean blockedResource(ResourcePolicy policy,String path){
        if(policy==ResourcePolicy.BLOCK)return true;
        if(policy==ResourcePolicy.ALLOW)return false;
        String p=path==null?"":path.toLowerCase(Locale.ROOT);
        if(policy==ResourcePolicy.YANDEX_PATH)
            return endpoint(p,"/ads")||endpoint(p,"/an/count")||endpoint(p,"/an/rtb")||endpoint(p,"/adfox");
        if(policy==ResourcePolicy.TIKTOK_PIXEL)return endpoint(p,"/i18n/pixel");
        if(policy==ResourcePolicy.LINKEDIN_PIXEL)return endpoint(p,"/collect");
        if(policy==ResourcePolicy.LINKEDIN_SCRIPT)return p.equals("/li.lms-analytics/insight.min.js");
        if(policy==ResourcePolicy.YASTATIC_PATH)return endpoint(p,"/pcode")||endpoint(p,"/partner-code-bundles")||endpoint(p,"/s3/adv")||endpoint(p,"/s3/yandex-ad-network")||endpoint(p,"/s3/rtb")||endpoint(p,"/safeframe")||endpoint(p,"/s3/ads");
        return false;
    }
    static boolean blockedRequest(String hostname,String path){
        return blockedResource(resourcePolicy(hostname),path);
    }
    static final String COSMETIC_CSS="ins.adsbygoogle,iframe[src*='doubleclick.net/'],iframe[src*='googlesyndication.com/'],[data-ad-client][data-ad-slot],div[id^='google_ads_iframe_'],div[id^='div-gpt-ad-'],[id^='yandex_rtb_'],[id^='yandex-rtb-'],[data-adfox-id],iframe[src*='yandexadexchange.net/'],iframe[src*='an.yandex.ru/'],iframe[src*='yandex.ru/ads/'],iframe[src*='yastatic.net/pcode/'],iframe[src*='adriver.ru/'],iframe[src*='adfox.ru/'],[id^='adfox_'],[id^='adfox-']{display:none!important;}";
}
