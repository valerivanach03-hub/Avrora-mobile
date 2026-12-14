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
        "bat.bing.com","stats.g.doubleclick.net"

    )));
    static String host(String input){
        if(input==null)return "";String h=input.toLowerCase(Locale.ROOT);
        while(h.endsWith("."))h=h.substring(0,h.length()-1);
        return h.startsWith("www.")?h.substring(4):h;
    }
    static boolean blocked(String input){
        String h=host(input);
        while(!h.isEmpty()){
            if(DOMAINS.contains(h))return true;
            int dot=h.indexOf('.');if(dot<0)break;h=h.substring(dot+1);
        }
        return false;
    }
    static final String COSMETIC_CSS="ins.adsbygoogle,iframe[src*='doubleclick.net/'],iframe[src*='googlesyndication.com/'],[data-ad-client][data-ad-slot],div[id^='google_ads_iframe_'],div[id^='div-gpt-ad-']{display:none!important;}";
}
