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
  // A compact modal must have strong advertising evidence. Geometry alone
  // is never enough to distinguish it from a login or consent dialog.
  function compactAdPopup(text,rect,width,height,topHit,positioned,containsContent){
    if(!topHit||!positioned||containsContent||!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    if(w<width*.40||h<height*.12||h>height*.48)return false;
    const t=String(text||"").trim();
    if(!t||t.length>1200)return false;
    return adText(t,false,false);
  }
  function bottomBanner(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.65&&h>=height*.12&&rect.bottom>=height*.91&&rect.top>=height*.32&&h<=height*.68;
  }
  function videoSite(host){
    const h=String(host||"").toLowerCase().replace(/\.$/,"");
    return h==="youtube.com"||h.endsWith(".youtube.com")||h==="rutube.ru"||h.endsWith(".rutube.ru");
  }
  // Slim display banners near the viewport edges can escape the existing
  // fullscreen/bottom-overlay geometry rules. Require explicit ad evidence.
  function videoBannerGeometry(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.65&&h>=32&&h<=height*.22&&(rect.top<=height*.10||rect.bottom>=height*.90);
  }
  function videoBannerBox(text,rect,width,height,positioned,containsContent){
    if(!positioned||containsContent||!videoBannerGeometry(rect,width,height))return false;
    const t=String(text||"").trim();
    return t.length<=1200&&adText(t,false,false);
  }
  function siteMode(host,path){
    const h=String(host||"").toLowerCase().replace(/\.$/,"");
    if(h==="zaycev.net"||h.endsWith(".zaycev.net"))return "music";
    if(h==="rutube.ru"||h.endsWith(".rutube.ru"))return "rutube";
    if(/^(?:(?:www\.|m\.)?yandex\.(?:ru|com|by|kz)|ya\.ru)$/.test(h)&&/^\/search(?:\/|$)/.test(path||""))return "search";
    return "";
  }
  // A separate filter for in-flow sponsored results; not an overlay heuristic.
  const SEARCH_CARD='.serp-item,.Organic,li[data-fast-name],li[data-fast-subtype],div[id^="search-"] > div[class*="__card"],li.UniSearchList-Item';
  const SEARCH_DIRECT='.serp-adv,.serp-adv-item,.serp-adv__all,.direct-item,.direct-wrapper,[data-fast-name="direct"],[data-fast-subtype="product_tiles_adv"]';
  const SEARCH_MARK='.AdvLabel,.label_theme_direct,[data-testid="ad-label"],[data-test-id="ad-label"]';
  function searchLabel(value){
    const t=String(value||"").replace(/\s+/g," ").trim();
    return /^(?:реклама|промо|спонсировано|sponsored|advertisement|яндекс[.\s]+директ)(?:\s*\d{1,2}\s*\+)?$/i.test(t)
      ||/^(?:промо|реклама|спонсировано|sponsored)\s*[·•]\s*\S/i.test(t);
  }
  function searchAdLink(value){
    try{
      const u=new URL(value,"https://yandex.ru/");
      const h=u.hostname.toLowerCase(),p=u.pathname.toLowerCase();
      return /^https?:$/.test(u.protocol)&&(
        /^(?:[^.]+\.)*(?:yabs\.yandex\.(?:ru|net|com)|an\.yandex\.(?:ru|net|com)|yandexadexchange\.net)$/.test(h)
        ||/^(?:www\.)?yandex\.(?:ru|com|by|kz|net)$/.test(h)&&/^\/(?:ads\/|an\/(?:count|rtb)(?:\/|$)|adfox\/)/.test(p));
    }catch(e){return false;}
  }
  function sponsoredCard(card){
    if(card.matches(SEARCH_DIRECT)||card.querySelector(SEARCH_MARK))return true;
    const nodes=card.querySelectorAll('span,small,div,p,[aria-label],[title]');
    for(let i=0;i<Math.min(nodes.length,220);i++){
      const n=nodes[i];
      if(searchLabel(n.getAttribute("aria-label"))||searchLabel(n.getAttribute("title")))return true;
      if(n.childElementCount<=2&&searchLabel(n.textContent))return true;
    }
    const lines=String(card.innerText||"").slice(0,3500).split(/\r?\n/);
    if(lines.some(searchLabel))return true;
    const links=card.querySelectorAll('a[href]');
    for(let i=0;i<Math.min(links.length,24);i++)if(searchAdLink(links[i].getAttribute("href")))return true;
    return false;
  }
  function searchTargets(root){
    const out=new Set();
    function safe(el){return el&&!el.matches('html,body,main,article,nav,header,footer,[role="main"],.serp-list')&&!el.querySelector('form,input,textarea,[role="search"]');}
    const direct=root.querySelectorAll(SEARCH_DIRECT);
    for(let i=0;i<Math.min(direct.length,180);i++){
      const n=direct[i],card=n.closest(SEARCH_CARD)||n;
      if(safe(card))out.add(card);
    }
    const cards=root.querySelectorAll(SEARCH_CARD);
    for(let i=0;i<Math.min(cards.length,350);i++){
      const card=cards[i];
      // A card can contain an Organic sub-card. Hide the enclosing result
      // rather than leaving its empty shell, but not a whole results list.
      if(safe(card)&&sponsoredCard(card)){
        const outer=card.parentElement&&card.parentElement.closest('.serp-item,li[data-fast-name],li[data-fast-subtype]');
        out.add(safe(outer)&&!outer.querySelector('.serp-item .serp-item')?outer:card);
      }
    }
    return out;
  }
  function alicePromo(text){
    const t=String(text||"").replace(/\s+/g," ").trim();
    if(t.length>550)return false;
    const action=/Алиса\s*[,!]/i.test(t)&&/новый\s+режим/i.test(t)&&/действуй/i.test(t)&&/подробнее/i.test(t);
    const explain=/Алиса\s*(?:AI|АИ)?\s+объяснит\s+тем[уы]/i.test(t)&&/нейросеть\s+расскажет/i.test(t)&&/попробовать/i.test(t);
    return action||explain;
  }
  function aliceFloatingPromo(text,rect,width,height,topHit,positioned,containsContent){
    return !containsContent&&(topHit||positioned)&&promoCard(rect,width,height)&&alicePromo(text);
  }
  function adGrid(text,standalone){
    const t=String(text||"").slice(0,6000);
    if(!standalone&&!/(?:^|\n)\s*(?:я\s+)?реклама(?:\s*\n|$)/i.test(t))return false;
    const domains=new Set((t.match(/(?:[a-z0-9][a-z0-9-]*\.)+(?:ru|рф|com|net|site|shop|pro|promo|org|online)\b/gi)||[]).map(x=>x.toLowerCase()));
    return domains.size>=2&&t.length<=4000;
  }
  // Music pages may show a short, fixed advertising strip or card rather
  // than the full-screen advertising grid. Require strong textual evidence.
  const MUSIC_CONTROLS='video,audio,iframe,form,input,textarea,[contenteditable="true"],[role="slider"],[role="toolbar"],[role="listbox"],[role="menu"],nav,[role="navigation"]';
  function musicBannerBox(text,rect,width,height,positioned,containsContent){
    if(!positioned||containsContent||!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    if(w<width*.60||h<32||h>height*.48)return false;
    const t=String(text||"").trim();
    if(!t||t.length>1200)return false;
    return adText(t,false,false)||adGrid(t,false)&&/(?:^|\n)\s*(?:Подробнее|Узнать больше|Перейти на сайт)\s*(?:[↗→]?\s*)?(?:$|\n)/i.test(t);
  }
  function promoCard(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.60&&h>=height*.12&&h<=height*.58&&rect.bottom>=height*.68&&rect.top>=height*.25;
  }
  // Match only the compact RUTUBE app promotion and advisory shown in
  // the mobile UI, never the player, ordinary video cards or access checks.
  function rutubePromo(text){
    const t=String(text||"").replace(/\s+/g," ").trim();
    if(!t||t.length>260)return false;
    const install=/Приложение\s+RUTUBE/i.test(t)&&/В\s+н[её]м\s+удобнее/i.test(t)&&/Установить/i.test(t);
    const advisory=/Блокировщик\s+рекламы\s+и\s+VPN\s+лучше\s+выключить/i.test(t)&&/Они\s+могут\s+мешать\s+работе\s+RUTUBE/i.test(t);
    return install||advisory;
  }
  function rutubeGeometry(rect,width,height){
    if(!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.60&&h>=24&&h<=height*.26;
  }
  function rutubePromoBox(text,rect,width,height,containsContent){
    return !containsContent&&rutubeGeometry(rect,width,height)&&rutubePromo(text);
  }
  // Subscription upsell: require the actual promotional wording, not just
  // a reference to RUTUBE, subscriptions or background playback.
  function rutubeSubscription(text){
    const t=String(text||"").replace(/\s+/g," ").trim();
    return t.length<=700&&/смотрите\s+в\s+фоновом\s+режиме\s+с\s+подпиской\s+RUTUBE/i.test(t)
      &&/видео\s+без\s+рекламы/i.test(t)&&/просмотр\s+без\s+интернета/i.test(t)
      &&/(?:оформить|узнать\s+больше)/i.test(t);
  }
  function rutubeSubscriptionBox(text,rect,width,height,positioned,containsContent){
    if(!positioned||containsContent||!rect||width<=0||height<=0)return false;
    const w=Math.min(rect.right,width)-Math.max(rect.left,0);
    const h=Math.min(rect.bottom,height)-Math.max(rect.top,0);
    return w>=width*.60&&h>=height*.24&&rutubeSubscription(text);
  }
  const SUB_CONTENT='main,article,nav,header,footer,[role="main"],[role="navigation"],video,audio,iframe,form,input,textarea';
  function subscriptionClose(el){
    const controls=el.querySelectorAll('button,[role="button"],[aria-label],[title]');
    for(let i=0;i<Math.min(controls.length,40);i++){
      const b=controls[i];
      const labels=[b.getAttribute("aria-label"),b.getAttribute("title"),b.textContent].filter(Boolean).map(v=>v.trim()).filter(Boolean);
      const names=[b.getAttribute("class"),b.getAttribute("data-testid")].filter(Boolean).join(" ");
      if(labels.some(label=>/^(?:закрыть(?:\s+окно)?|close(?:\s+dialog)?|dismiss|[×✕✖✗])$/i.test(label))
          ||(!labels.length&&/(?:^|[\s_-])(?:close|dismiss)(?:$|[\s_-])/i.test(names))){
        if(typeof b.click==="function"&&!b.disabled)return b;
      }
    }
    return null;
  }
  // A candidate can be reached from many overlapping viewport samples.
  // Remember how much of its ancestor chain was already visited, while
  // allowing a later hit-test to upgrade a selector-only candidate.
  function addCandidate(candidates,coverage,el,hit,parent,boundary){
    for(let remaining=12;el&&el!==boundary&&remaining>0;remaining--,el=parent(el)){
      let seen=coverage.get(el);
      if(!seen){seen=[0,0];coverage.set(el,seen);}
      const slot=hit?1:0;
      if(seen[slot]>=remaining||!hit&&seen[1]>=remaining)break;
      seen[slot]=remaining;
      if(!candidates.has(el)||hit)candidates.set(el,!!hit);
    }
  }
  function playingVideo(el){
    return !!el&&el.tagName==="VIDEO"&&el.isConnected&&el.paused===false&&!el.ended;
  }
  function playingAudio(el){
    return !!el&&el.tagName==="AUDIO"&&el.isConnected&&el.paused===false&&!el.ended;
  }
  function applyFilter(enabled,siteSpecific,background=false){
    const mode=siteMode(location.hostname,location.pathname),videoPlatform=videoSite(location.hostname);
    const old=window[KEY];
    if(old&&old.enabled===enabled&&old.siteSpecific===siteSpecific&&old.mode===mode&&typeof old.scan==="function"){if(typeof old.setBackground==="function")old.setBackground(background);old.scan();return;}
    if(old&&typeof old.stop==="function"){old.stop();delete window[KEY];}
    if(!enabled||!document.documentElement)return;
    const hidden=new Map(),observedRoots=new Set(),searchHidden=new Set();
    let dead=false, timer=0, timerDue=0, interval=0, observing=false, observer, pendingFull=false, nativeBackground=!!background;
    let activeVideo=null,activeAudio=null,lastFullScan=-Infinity;
    const VIDEO_FULL_SCAN_GAP=600,AUDIO_FULL_SCAN_GAP=450;
    function mediaDelay(){
      if(!playingVideo(activeVideo))activeVideo=null;
      if(!playingAudio(activeAudio))activeAudio=null;
      // Preserve the video budget when both types of media are playing.
      const gap=activeVideo?VIDEO_FULL_SCAN_GAP:activeAudio?AUDIO_FULL_SCAN_GAP:0;
      return gap?Math.max(0,gap-(Date.now()-lastFullScan)):0;
    }
    function mediaChanged(event){
      if(dead||document.hidden||nativeBackground)return;
      const el=event.target;
      if(playingVideo(el))activeVideo=el;
      else if(playingAudio(el))activeAudio=el;
      else if(activeVideo===el||activeAudio===el){
        if(activeVideo===el)activeVideo=null;
        if(activeAudio===el)activeAudio=null;
        queue();
      }
    }
    function discoverMedia(){
      if(!playingVideo(activeVideo)){
        activeVideo=null;
        const videos=document.querySelectorAll("video");
        for(let i=0;i<Math.min(videos.length,12);i++)if(playingVideo(videos[i])){activeVideo=videos[i];break;}
      }
      if(!playingAudio(activeAudio)){
        activeAudio=null;
        const audio=document.querySelectorAll("audio");
        for(let i=0;i<Math.min(audio.length,12);i++)if(playingAudio(audio[i])){activeAudio=audio[i];break;}
      }
    }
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
    function visible(el,style){
      const s=style||getComputedStyle(el);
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
        if(text.length>4000||doc.querySelector('main,article,video,audio,form,input,textarea,[contenteditable="true"]'))return false;
        return !!doc.querySelector(AD_SELECTOR+","+AD_FRAME)||adText(text,siteSpecific,false)||mode==="music"&&adGrid(text,false)||mode==="search"&&alicePromo(text);
      }catch(e){return false;}
    }
    // These measurements are valid only within a single synchronous scan.
    // In particular, never reuse geometry after a modal has been dismissed.
    function measure(el,facts){
      let m=facts.get(el);
      if(!m){
        const style=getComputedStyle(el);
        m={style,visible:visible(el,style),rect:null,text:undefined};
        if(m.visible)m.rect=el.getBoundingClientRect();
        facts.set(el,m);
      }
      return m;
    }
    function renderedText(el,m){
      if(m.text===undefined)m.text=(el.innerText||"").trim();
      return m.text;
    }
    function isAd(el,topHit,facts){
      if(!el||el===document.body||el===document.documentElement||hidden.has(el))return false;
      if(el.matches('html,body,main,article,nav,header,footer,[role="main"]'))return false;
      const m=measure(el,facts),s=m.style,rect=m.rect;
      if(!m.visible)return false;
      const full=covers(rect,innerWidth,innerHeight),bottom=bottomBanner(rect,innerWidth,innerHeight);
      const promo=mode==="search"&&promoCard(rect,innerWidth,innerHeight);
      const rutube=mode==="rutube"&&rutubeGeometry(rect,innerWidth,innerHeight)&&rutubePromo(renderedText(el,m));
      const positioned=["fixed","absolute","sticky"].includes(s.position)||el.matches('dialog[open],[role="dialog"],[aria-modal="true"]');
      const compact=topHit&&(s.position==="fixed"||el.matches('dialog[open],[role="dialog"],[aria-modal="true"]'))&&positioned
        &&Math.min(rect.right,innerWidth)-Math.max(rect.left,0)>=innerWidth*.40
        &&Math.min(rect.bottom,innerHeight)-Math.max(rect.top,0)>=innerHeight*.12
        &&Math.min(rect.bottom,innerHeight)-Math.max(rect.top,0)<=innerHeight*.48;
      const videoBanner=videoPlatform&&topHit&&(s.position==="fixed"||s.position==="sticky")
        &&videoBannerGeometry(rect,innerWidth,innerHeight);
      const musicBanner=mode==="music"&&topHit&&(s.position==="fixed"||s.position==="sticky"||el.matches('dialog[open],[role="dialog"],[aria-modal="true"]'))
        &&Math.min(rect.right,innerWidth)-Math.max(rect.left,0)>=innerWidth*.60
        &&Math.min(rect.bottom,innerHeight)-Math.max(rect.top,0)>=32
        &&Math.min(rect.bottom,innerHeight)-Math.max(rect.top,0)<=innerHeight*.48;
      // Reject impossible geometry before walking large descendant trees.
      if(!full&&!bottom&&!promo&&!rutube&&!compact&&!videoBanner&&!musicBanner)return false;
      if(el.querySelector('main,article,[role="main"],input[type="password"],input[autocomplete="one-time-code"]'))return false;
      if(rutube&&!el.querySelector('video,audio,form,input,textarea,nav,[role="navigation"],[role="main"],iframe'))return true;
      // Never hide a player or an interactive form simply because its
      // enclosing container also contains an advertisement.
      if(el.matches('video,audio,form,input,textarea,[contenteditable="true"]')||el.querySelector('video,audio,form,input,textarea,[contenteditable="true"]'))return false;
      // Keep music controls and interactive queues out of all music-site
      // overlay heuristics, even when their parent also contains ad labels.
      if(mode==="music"&&(el.matches(MUSIC_CONTROLS)||el.querySelector(MUSIC_CONTROLS)))return false;
      if(musicBanner&&musicBannerBox(renderedText(el,m),rect,innerWidth,innerHeight,positioned,false))return true;
      // Never classify an embedded player or its surrounding navigation
      // as a new video-site banner; only independent display advertisements.
      if(videoBanner&&!el.querySelector('iframe,nav,header,footer,[role="navigation"],[role="slider"],[role="toolbar"]')
          &&!el.matches('iframe,nav,header,footer,[role="navigation"],[role="slider"],[role="toolbar"]')
          &&videoBannerBox(renderedText(el,m),rect,innerWidth,innerHeight,positioned,false))return true;
      if(compact&&!el.querySelector('iframe,nav,header,footer,[role="navigation"]')&&compactAdPopup(renderedText(el,m),rect,innerWidth,innerHeight,topHit,positioned,false))return true;
      if(!full&&!bottom&&!promo)return false;
      let text,standalone;
      // Read rendered text only when a text-based rule actually needs it.
      // Known ad selectors and iframe checks need no innerText traversal.
      if(mode==="search"&&promo&&(topHit||positioned)){
        text=renderedText(el,m);
        if(aliceFloatingPromo(text,rect,innerWidth,innerHeight,topHit,positioned,!!el.querySelector('form,input,textarea,video,audio,.serp-item,.Organic')))return true;
      }
      if(mode==="music"&&full&&topHit){text=renderedText(el,m);standalone=hasLabel(el);if(adGrid(text,standalone)&&!el.querySelector('form,input,textarea,video,audio'))return true;}
      if((full||bottom)&&frameAd(el)&&(positioned||topHit))return true;
      if(!positioned||(!full&&!bottom))return false;
      if(el.matches(AD_SELECTOR+","+AD_FRAME)||el.querySelector(AD_SELECTOR+","+AD_FRAME))return true;
      if(siteSpecific&&el.matches(".trg-banners"))return true;
      // Avoid interpreting an entire application shell as an ad.
      if(text===undefined)text=renderedText(el,m);
      if(text.length>4000)return false;
      return adText(text,siteSpecific&&topHit,standalone===undefined?hasLabel(el):standalone);
    }
    const dismissedSubscriptions=new WeakMap();
    function dismissSubscription(el,facts){
      if(mode!=="rutube"||!el||hidden.has(el)||el.matches("html,body,"+SUB_CONTENT))return false;
      const m=measure(el,facts),style=m.style,rect=m.rect;
      if(!m.visible||!rect||rect.right-rect.left<innerWidth*.60||rect.bottom-rect.top<innerHeight*.24)return false;
      const positioned=["fixed","absolute","sticky"].includes(style.position)||el.matches('dialog[open],[role="dialog"],[aria-modal="true"]');
      if(!positioned)return false;
      if(el.querySelector(SUB_CONTENT))return false;
      const text=renderedText(el,m);
      if(!rutubeSubscriptionBox(text,rect,innerWidth,innerHeight,positioned,false))return false;
      // Use the site's own close action when available. It also removes
      // the backdrop, focus trap and any scroll lock.
      const close=subscriptionClose(el);
      if(close){
        const now=Date.now(),last=dismissedSubscriptions.get(close);
        if(last===undefined||now-last>=2000){dismissedSubscriptions.set(close,now);close.click();}
        return true;
      }
      // Only hide a self-contained fixed dialog/overlay with the exact
      // promo text. Never hide a page shell or a separate, unrelated backdrop.
      if(covers(rect,innerWidth,innerHeight)&&style.position==="fixed"
          &&el.matches('dialog,[role="dialog"],[aria-modal="true"],[class*="overlay" i],[class*="modal" i]')){
        rememberHide(el);return true;
      }
      return false;
    }
    function pruneObservedRoots(){
      let changed=false;
      for(const root of observedRoots){
        if(!root.host||!root.host.isConnected){observedRoots.delete(root);changed=true;}
      }
      if(changed){
        // MutationObserver retains its observed targets until disconnected.
        // Reattach only live trees so removed components can be collected.
        observer.disconnect();observer.observe(document.documentElement,observerOptions);
        for(const root of observedRoots)observer.observe(root,observerOptions);
      }
    }
    function scan(){
      timer=0;timerDue=0;
      if(dead||!document.body||document.hidden||nativeBackground){pendingFull=false;return;}
      const full=pendingFull;
      // A previously queued scroll timer may have been promoted to a full
      // scan by player mutations. Respect the same minimum gap in that case.
      if(full){const wait=mediaDelay();if(wait>0){schedule(wait,true);return;}}
      pendingFull=false;
      if(full){lastFullScan=Date.now();discoverMedia();pruneObservedRoots();}
      const searching=siteMode(location.hostname,location.pathname)==="search";
      if(!searching){for(const el of searchHidden){const previous=hidden.get(el);if(previous){el.removeAttribute(MARK);if(previous[0])el.style.setProperty("display",previous[0],previous[1]);else el.style.removeProperty("display");hidden.delete(el);}}searchHidden.clear();}
      for(const [el] of hidden){if(!el.isConnected){hidden.delete(el);searchHidden.delete(el);}else rememberHide(el);}
      const candidates=new Map(),coverage=new Map();
      function parent(el){return el.parentElement||(el.getRootNode&&el.getRootNode().host)||null;}
      function add(el,hit){addCandidate(candidates,coverage,el,hit,parent,document.body);}
      // Start from what is actually covering the screen, including overlays
      // whose class name is randomized or whose HTML already existed.
      for(const x of [.15,.5,.85])for(const y of (videoPlatform||mode==="music"?[.02,.04,.08,.25,.5,.75,.82,.88,.92,.96]:[.08,.25,.5,.75,.88,.96])){
        let el=document.elementFromPoint(Math.max(0,Math.min(innerWidth-1,innerWidth*x)),Math.max(0,Math.min(innerHeight-1,innerHeight*y)));
        if(el){
          for(let depth=0;depth<4&&el.shadowRoot&&typeof el.shadowRoot.elementFromPoint==="function";depth++){
            const inner=el.shadowRoot.elementFromPoint(innerWidth*x,innerHeight*y);
            if(!inner||inner===el)break;el=inner;
          }
          add(el,true);
        }
      }
      // Scroll-only work examines visible overlays; mutations and periodic scans
      // still run the complete DOM and shadow-root discovery pass.
      if(full){
      const selector=AD_SELECTOR+","+AD_FRAME+","+CANDIDATES+(siteSpecific?",.trg-banners":"")+(mode?",iframe,[aria-label],[title]":"");
      // Open shadow roots are scanned as separate DOM trees, with bounded work.
      const roots=[document],seen=new Set(roots);
      for(let i=0;i<roots.length&&i<16;i++){
        const root=roots[i];
        if(root!==document&&!observedRoots.has(root)){observer.observe(root,observerOptions);observedRoots.add(root);}
        if(searching)for(const card of searchTargets(root)){if(!hidden.has(card)){rememberHide(card);if(hidden.has(card))searchHidden.add(card);}}
        if(mode==="rutube"){
          // Find exact short labels even if the banner is not at a sample
          // point. Inspect bounded text candidates and their ancestors.
          const labels=root.querySelectorAll('span,p,strong,b,h2,h3,div');
          for(let n=0;n<Math.min(labels.length,2200);n++){
            const el=labels[n];
            if(el.childElementCount>3)continue;
            const t=String(el.textContent||"").trim();
            if(t.length<=260&&/Приложение\s+RUTUBE|Блокировщик\s+рекламы|Смотрите\s+в\s+фоновом\s+режиме/i.test(t))add(el,false);
          }
        }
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
      }
      // Attempt native dismissal before generic hiding, so the modal backdrop is released.
      const facts=new Map();
      if(mode==="rutube")for(const [el] of candidates)if(dismissSubscription(el,facts))return;
      const hits=[];
      for(const [el,topHit] of candidates){if(isAd(el,topHit,facts))hits.push(el);}
      // Prefer the ad container over its individual pieces, but not the main site.
      for(const el of hits){if(!hits.some(other=>other!==el&&other.contains(el)))rememberHide(el);}
    }
    function schedule(delay,full){
      if(dead||document.hidden||nativeBackground)return;
      pendingFull=pendingFull||full;
      if(pendingFull)delay=Math.max(delay,mediaDelay());
      const due=Date.now()+delay;
      // A mutation can advance a pending scroll scan; continuous events
      // cannot postpone an already scheduled scan indefinitely.
      if(timer&&timerDue<=due)return;
      if(timer)clearTimeout(timer);
      timerDue=due;timer=setTimeout(scan,delay);
    }
    function queue(){schedule(120,true);}
    function queueScroll(){schedule(240,false);}
    function suspend(){
      clearTimeout(timer);timer=0;timerDue=0;pendingFull=false;
      if(interval){clearInterval(interval);interval=0;}
      if(observing){observer.disconnect();observing=false;}
      observedRoots.clear();activeVideo=activeAudio=null;lastFullScan=-Infinity;
    }
    function resume(){
      if(dead||document.hidden||nativeBackground)return;
      if(!observing){observer.observe(document.documentElement,observerOptions);observing=true;}
      if(!interval)interval=setInterval(queue,1500);
      // A full scan rediscovers shadow trees and changes made while hidden.
      queue();
    }
    function visibilityChanged(){if(document.hidden||nativeBackground)suspend();else resume();}
    function setBackground(value){
      value=!!value;if(nativeBackground===value)return;
      nativeBackground=value;visibilityChanged();
    }
    observer=new MutationObserver(records=>{
      if(records.some(r=>!(r.type==="attributes"&&hidden.has(r.target)&&r.attributeName==="style"&&r.target.style.getPropertyValue("display")==="none")))queue();
    });
    const observerOptions={subtree:true,childList:true,attributes:true,attributeFilter:["class","style","hidden","open","aria-hidden","src","title","aria-label"],characterData:true};

    document.addEventListener("visibilitychange",visibilityChanged);
    document.addEventListener("scroll",queueScroll,{capture:true,passive:true});
    window.addEventListener("resize",queue);
    const mediaEvents=["playing","pause","ended","emptied"];
    for(const event of mediaEvents)document.addEventListener(event,mediaChanged,true);
    window[KEY]={enabled,siteSpecific,mode,scan:queue,setBackground,stop:function(){
      dead=true;suspend();
      document.removeEventListener("visibilitychange",visibilityChanged);document.removeEventListener("scroll",queueScroll,true);window.removeEventListener("resize",queue);
      for(const event of mediaEvents)document.removeEventListener(event,mediaChanged,true);
      for(const [el,previous] of hidden){el.removeAttribute(MARK);if(previous[0])el.style.setProperty("display",previous[0],previous[1]);else el.style.removeProperty("display");}
      hidden.clear();observedRoots.clear();searchHidden.clear();
    }};
    resume();
  }
  return {applyFilter,adText,covers,bottomBanner,explicitLabel,siteMode,alicePromo,adGrid,promoCard,searchLabel,searchAdLink,sponsoredCard,searchTargets,aliceFloatingPromo,rutubePromo,rutubePromoBox,rutubeSubscription,rutubeSubscriptionBox,subscriptionClose,addCandidate,playingVideo,playingAudio,compactAdPopup,videoSite,videoBannerGeometry,videoBannerBox,musicBannerBox};
})()
