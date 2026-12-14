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
        "bat.bing.com","stats.g.doubleclick.net","yandexadexchange.net","yabs.yandex.ru","yabs.yandex.net","awaps.yandex.net","adfstat.yandex.ru","ads.yandex.com","ads.yandex.ru","adfox.yandex.ru","an.yandex.com","mc.yandex.com","admetrica.ru"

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
    static boolean matches(String h,String domain){return h.equals(domain)||h.endsWith("."+domain);}
    static boolean blockedRequest(String hostname,String path){
        if(blocked(hostname))return true;
        String h=host(hostname),p=path==null?"":path.toLowerCase(Locale.ROOT);
        if(matches(h,"yandex.ru")||matches(h,"yandex.com")||matches(h,"yandex.by")||matches(h,"yandex.kz")||matches(h,"ya.ru"))
            return p.startsWith("/ads/")||p.startsWith("/an/count")||p.startsWith("/an/rtb")||p.startsWith("/adfox/");
        if(matches(h,"yastatic.net"))
            return p.startsWith("/pcode/")||p.startsWith("/partner-code-bundles/")||p.startsWith("/s3/adv/")||p.startsWith("/s3/yandex-ad-network/")||p.startsWith("/s3/rtb/")||p.startsWith("/safeframe/");
        return false;
    }
    static final String COSMETIC_CSS="ins.adsbygoogle,iframe[src*='doubleclick.net/'],iframe[src*='googlesyndication.com/'],[data-ad-client][data-ad-slot],div[id^='google_ads_iframe_'],div[id^='div-gpt-ad-'],[id^='yandex_rtb_'],[id^='yandex-rtb-'],[data-adfox-id],iframe[src*='yandexadexchange.net/'],iframe[src*='an.yandex.ru/'],iframe[src*='yandex.ru/ads/'],iframe[src*='yastatic.net/pcode/']{display:none!important;}";
    // Site-local overlay filtering: require a large positioned element AND explicit ad evidence.
    // No blanket removal of dialogs, videos, iframes or cookie/login prompts.
    static final String OVERLAY_JS =
        "var key='__avroraOverlayFilter';if(window[key]){window[key].stop();delete window[key];}"+
        "if(!enabled||!document.documentElement)return;"+
        "var hidden=[],timer=0,dead=false,observer;"+
        "function scan(){timer=0;if(dead||!document.body)return;"+
        "var nodes=document.querySelectorAll('body *'),limit=Math.min(nodes.length,9000),hits=0;"+
        "for(var i=0;i<limit&&hits<12;i++){var el=nodes[i];if(el===document.body||el===document.documentElement||el.hasAttribute('data-avrora-hidden'))continue;"+
        "var box=el.getBoundingClientRect();if(box.width<innerWidth*.65||box.height<innerHeight*.55||box.right<=0||box.bottom<=0||box.left>=innerWidth||box.top>=innerHeight)continue;"+
        "var st=getComputedStyle(el);if(st.display==='none'||st.visibility==='hidden'||(st.position!=='fixed'&&st.position!=='absolute'))continue;"+
        "var mark=el.querySelector('[id^=\"yandex_rtb_\"],[id^=\"yandex-rtb-\"],[data-adfox-id],iframe[src*=\"yandexadexchange.net/\"],iframe[src*=\"an.yandex.ru/\"],iframe[src*=\"yandex.ru/ads/\"]');"+
        "var text=(el.innerText||'').slice(0,2500);"+
        "var labeled=/(^|\\n)\\s*реклама\\s*($|\\n)/i.test(text)&&(/\\bERID\\s*[:：]/i.test(text)||/О рекламодателе|Реклама на Яндексе|Скрыть объявление/i.test(text));"+
        "if(!mark&&!labeled)continue;"+
        "hidden.push([el,el.style.getPropertyValue('display'),el.style.getPropertyPriority('display')]);el.setAttribute('data-avrora-hidden','1');el.style.setProperty('display','none','important');hits++;"+
        "if(hidden.length>=80)break;}}"+
        "function queue(){if(!dead&&!timer&&hidden.length<80)timer=setTimeout(scan,350);}"+
        "observer=new MutationObserver(queue);observer.observe(document.documentElement,{childList:true,subtree:true});"+
        "window[key]={stop:function(){dead=true;observer.disconnect();clearTimeout(timer);for(var i=0;i<hidden.length;i++){var h=hidden[i];h[0].removeAttribute('data-avrora-hidden');if(h[1])h[0].style.setProperty('display',h[1],h[2]);else h[0].style.removeProperty('display');}}};queue();";
}
