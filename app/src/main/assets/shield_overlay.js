(function(){
  "use strict";
  const KEY="__avroraOverlayFilter", MARK="data-avrora-hidden";
  const AD_SELECTOR='[id^="yandex_rtb_"],[id^="yandex-rtb-"],[id^="adfox_"],[id^="adfox-"],[data-adfox-id],[data-ad-slot][data-ad-unit],ins.adsbygoogle,[data-ad-client][data-ad-slot]';
  const AD_FRAME='iframe[src*="yandexadexchange.net/"],iframe[src*="an.yandex.ru/"],iframe[src*="yandex.ru/ads/"],iframe[src*="yastatic.net/pcode/"],iframe[src*="adfox.ru/"],iframe[src*="adriver.ru/"],iframe[src*="doubleclick.net/"],iframe[src*="googlesyndication.com/"]';
  const CANDIDATES='dialog,[role="dialog"],[aria-modal="true"],[style*="position"],[style*="z-index"],[class*="overlay" i],[class*="interstitial" i],[class*="fullscreen" i],[class*="modal" i],[class*="sticky" i],[class*="banner" i],[class*="bottom" i],[class*="trg-banners" i]';
  function explicitLabel(text){
    return /^(?:я\s+)?(?:реклама|advertisement)(?:\s*[\d]{1,2}\s*\+)?$/i.test(String(text||"").trim());
  }
  function adText(text,siteSpecific,standaloneLabel){
    const t=String(text||"").slice(0,6000);
    const label=standaloneLabel||/(?:^|[\n\r])\s*(?:реклама|advertisement)(?:\s*\d{1,2}\s*\+)?\s*(?:$|[\n\r])/i.test(t);
    const disclosure=/(?:^|\s)ERID\s*[:：]|О рекламодателе|Реклама на Яндексе|Скрыть объявление/i.test(t);
    const promo=/Яндекс\s*Браузер|Скачайте\s+Яндекс|Подробнее\s*[↗→]/i.test(t);
    const ageLabel=/(?:^|\s)реклама\s+\d{1,2}\s*\+(?:\s|$)/i.test(t);
    const domainLabel=/(?:\b[\w-]+(?:\.[\w-]+)+\s+реклама|реклама(?:\s+\d{1,2}\s*\+)?\s+[\w-]+(?:\.[\w-]+)+)/i.test(t);
    const cta=/(?:^|[\n\r])\s*(?:Подробнее|Узнать больше|Перейти на сайт|Смотреть каталог|Закрыть)\s*(?:[↗→×]?\s*)?(?:$|[\n\r])/i.test(t);
    return label&&(disclosure||promo||siteSpecific&&standaloneLabel)
      ||siteSpecific&&(ageLabel||domainLabel)&&(cta||ageLabel&&domainLabel);
  }
  function covers(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.60&&h>=height*.48;
  }
  function bottomBanner(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.65&&h>=height*.12&&rect.bottom>=height*.91&&rect.top>=height*.32&&h<=height*.68;
  }
  function siteMode(host,path){
    const h=String(host||"").toLowerCase().replace(/\.$/,"");
    if(h==="zaycev.net"||h.endsWith(".zaycev.net"))return "music";
    if(/^(?:www\.)?yandex\.(?:ru|com|by|kz)$/.test(h)&&/^\/search(?:\/|$)/.test(path||""))return "search";
    return "";
  }
  function alicePromo(text){
    const t=String(text||"").replace(/\s+/g," ").trim();
    return t.length<=550&&/Алиса\s*[,!]/i.test(t)&&/новый\s+режим/i.test(t)&&/действуй/i.test(t)&&/подробнее/i.test(t);
  }
  function adGrid(text,standalone){
    const t=String(text||"").slice(0,6000);
    if(!standalone&&!/(?:^|\n)\s*(?:я\s+)?реклама(?:\s*\n|$)/i.test(t))return false;
    const domains=new Set((t.match(/(?:[a-z0-9][a-z0-9-]*\.)+(?:ru|рф|com|net|site|shop|pro|promo|org|online)\b/gi)||[]).map(x=>x.toLowerCase()));
    return domains.size>=2&&t.length<=4000;
  }
  function promoCard(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.60&&h>=height*.12&&h<=height*.58&&rect.bottom>=height*.68&&rect.top>=height*.25;
  }
  function applyFilter(enabled,siteSpecific){
    const mode=siteMode(location.hostname,location.pathname);
    const old=window[KEY];
    if(old&&old.enabled===enabled&&old.siteSpecific===siteSpecific&&old.mode===mode&&typeof old.scan==="function"){old.scan();return;}
    if(old&&typeof old.stop==="function"){old.stop();delete window[KEY];}
    if(!enabled||!document.documentElement)return;
    const hidden=new Map(),observedRoots=new Set();
    let dead=false, timer=0, observer;
    function rememberHide(el){
      if(hidden.has(el)){
        if(el.style.getPropertyValue("display")!=="none"||el.style.getPropertyPriority("display")!=="important")el.style.setProperty("display","none","important");
        return;
      }
      if(hidden.size>=60)return;
      hidden.set(el,[el.style.getPropertyValue("display"),el.style.getPropertyPriority("display")]);
      el.setAttribute(MARK,"1");
      el.style.setProperty("display","none","important");
    }
    function visible(el){
      const s=getComputedStyle(el);
      return s.display!=="none"&&s.visibility!=="hidden"&&Number(s.opacity)!==0;
    }
    function hasLabel(el){
      if(explicitLabel(el.getAttribute("aria-label")||el.getAttribute("title")||""))return true;
      const nodes=el.querySelectorAll('span,div,p,small,b,strong,label,[aria-label]');
      for(let i=0;i<Math.min(nodes.length,800);i++){
        const n=nodes[i];
        if(n.childElementCount>2)continue;
        const t=(n.getAttribute("aria-label")||n.textContent||"").trim();
        if(explicitLabel(t)&&visible(n))return true;
      }
      return false;
    }
    // Inspect only accessible frame documents. Unknown cross-origin frames
    // are not treated as advertisements merely because they are large.
    function frameAd(el){
      if(el.tagName!=="IFRAME")return false;
      if(explicitLabel(el.getAttribute("title"))||explicitLabel(el.getAttribute("aria-label")))return true;
      try{
        const doc=el.contentDocument;
        if(!doc||!doc.body)return false;
        const text=(doc.body.innerText||"").trim();
        if(text.length>4000||doc.querySelector('main,article,input[type="password"],input[autocomplete="one-time-code"]'))return false;
        return !!doc.querySelector(AD_SELECTOR+","+AD_FRAME)||adText(text,siteSpecific,false)||mode==="music"&&adGrid(text,false)||mode==="search"&&alicePromo(text);
      }catch(e){return false;}
    }
    function isAd(el,topHit){
      if(!el||el===document.body||el===document.documentElement||hidden.has(el))return false;
      if(el.matches('html,body,main,article,nav,header,footer,[role="main"]')||el.querySelector('main,article,[role="main"],input[type="password"],input[autocomplete="one-time-code"]'))return false;
      const s=getComputedStyle(el);
      const rect=el.getBoundingClientRect();const full=covers(rect,innerWidth,innerHeight),bottom=bottomBanner(rect,innerWidth,innerHeight);
      const promo=mode==="search"&&promoCard(rect,innerWidth,innerHeight);
      if(!visible(el)||(!full&&!bottom&&!promo))return false;
      const positioned=["fixed","absolute","sticky"].includes(s.position)||el.matches('dialog[open],[role="dialog"],[aria-modal="true"]');
      const text=(el.innerText||"").trim();
      const standalone=hasLabel(el);
      if(promo&&topHit&&alicePromo(text)&&!el.querySelector('form,input,textarea,video,audio'))return true;
      if(mode==="music"&&full&&topHit&&adGrid(text,standalone)&&!el.querySelector('form,input,textarea,video,audio'))return true;
      if((full||bottom)&&frameAd(el)&&(positioned||topHit))return true;
      if(!positioned||(!full&&!bottom))return false;
      if(el.matches(AD_SELECTOR+","+AD_FRAME)||el.querySelector(AD_SELECTOR+","+AD_FRAME))return true;
      if(siteSpecific&&el.matches(".trg-banners"))return true;
      // Avoid interpreting an entire application shell as an ad.
      if(text.length>4000)return false;
      return adText(text,siteSpecific&&topHit,standalone);
    }
    function scan(){
      timer=0;if(dead||!document.body||document.hidden)return;
      for(const [el] of hidden){if(!el.isConnected)hidden.delete(el);else rememberHide(el);}
      const candidates=new Map();
      function parent(el){return el.parentElement||(el.getRootNode&&el.getRootNode().host)||null;}
      function add(el,hit){
        for(let i=0;el&&el!==document.body&&i<12;i++,el=parent(el)){
          if(!candidates.has(el)||hit)candidates.set(el,hit||candidates.get(el));
        }
      }
      // Start from what is actually covering the screen, including overlays
      // whose class name is randomized or whose HTML already existed.
      for(const x of [.15,.5,.85])for(const y of [.08,.25,.5,.75,.88,.96]){
        let el=document.elementFromPoint(Math.max(0,Math.min(innerWidth-1,innerWidth*x)),Math.max(0,Math.min(innerHeight-1,innerHeight*y)));
        if(el){
          for(let depth=0;depth<4&&el.shadowRoot&&typeof el.shadowRoot.elementFromPoint==="function";depth++){
            const inner=el.shadowRoot.elementFromPoint(innerWidth*x,innerHeight*y);
            if(!inner||inner===el)break;el=inner;
          }
          add(el,true);
        }
      }
      const selector=AD_SELECTOR+","+AD_FRAME+","+CANDIDATES+(siteSpecific?",.trg-banners":"")+(mode?",iframe,[aria-label],[title]":"");
      // Open shadow roots are scanned as separate DOM trees, with bounded work.
      const roots=[document],seen=new Set(roots);
      for(let i=0;i<roots.length&&i<16;i++){
        const root=roots[i];
        if(root!==document&&!observedRoots.has(root)){observer.observe(root,observerOptions);observedRoots.add(root);}
        const marked=root.querySelectorAll(selector);
        for(let n=0;n<Math.min(marked.length,350);n++)add(marked[n],false);
        if(mode||siteSpecific){
          const elements=root.querySelectorAll("*");
          for(let n=0;n<Math.min(elements.length,2500)&&roots.length<16;n++){
            const shadow=elements[n].shadowRoot;
            if(shadow&&!seen.has(shadow)){seen.add(shadow);roots.push(shadow);}
          }
        }
      }
      const hits=[];
      for(const [el,topHit] of candidates){if(isAd(el,topHit))hits.push(el);}
      // Prefer the ad container over its individual pieces, but not the main site.
      for(const el of hits){if(!hits.some(other=>other!==el&&other.contains(el)))rememberHide(el);}
    }
    function queue(){if(!dead&&!timer)timer=setTimeout(scan,120);}
    observer=new MutationObserver(records=>{
      if(records.some(r=>!(r.type==="attributes"&&hidden.has(r.target)&&r.attributeName==="style"&&r.target.style.getPropertyValue("display")==="none")))queue();
    });
    const observerOptions={subtree:true,childList:true,attributes:true,attributeFilter:["class","style","hidden","open","aria-hidden","src","title","aria-label"],characterData:true};
    observer.observe(document.documentElement,observerOptions);
    const interval=setInterval(()=>{if(!document.hidden)queue();},1500);
    document.addEventListener("visibilitychange",queue);
    document.addEventListener("scroll",queue,{capture:true,passive:true});
    window.addEventListener("resize",queue);
    window[KEY]={enabled,siteSpecific,mode,scan:queue,stop:function(){
      dead=true;observer.disconnect();clearTimeout(timer);clearInterval(interval);
      document.removeEventListener("visibilitychange",queue);document.removeEventListener("scroll",queue,true);window.removeEventListener("resize",queue);
      for(const [el,previous] of hidden){el.removeAttribute(MARK);if(previous[0])el.style.setProperty("display",previous[0],previous[1]);else el.style.removeProperty("display");}
      hidden.clear();
    }};
    queue();
  }
  return {applyFilter,adText,covers,bottomBanner,explicitLabel,siteMode,alicePromo,adGrid,promoCard};
})()
