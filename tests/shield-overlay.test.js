const assert=require("node:assert/strict");
const fs=require("node:fs"),vm=require("node:vm");
const source=fs.readFileSync("app/src/main/assets/shield_overlay.js","utf8");
// Cosmetic filtering must not synthesize website clicks or form submission.
assert.doesNotMatch(source,/\.\s*(?:click|submit|requestSubmit|dispatchEvent)\s*\(/);
const filter=vm.runInNewContext(source,{URL});
assert.equal(filter.adText("РЕКЛАМА\nСкачайте Яндекс Браузер",false,false),true);
assert.equal(filter.adText("РЕКЛАМА\nERID: abc123",false,false),true);
assert.equal(filter.adText("РЕКЛАМА",true,true),true);
assert.equal(filter.adText("РЕКЛАМА",false,true),false);
assert.equal(filter.adText("Скачать музыку",true,false),false);
assert.equal(filter.adText("Войти в аккаунт",true,false),false);
assert.equal(filter.adText("Статья про рекламу в интернете",true,false),false);
assert.equal(filter.adText("Скачать Яндекс Браузер",false,false),false);
assert.equal(filter.covers({left:0,top:0,right:400,bottom:750},400,800),true);
assert.equal(filter.covers({left:0,top:700,right:400,bottom:800},400,800),false);
assert.equal(filter.covers({left:450,top:0,right:850,bottom:800},400,800),false);
assert.equal(filter.explicitLabel("Реклама 12+"),true);
assert.equal(filter.explicitLabel("РЕКЛАМА 18+"),true);
assert.equal(filter.explicitLabel("Реклама автомобилей"),false);
assert.equal(filter.adText("dental-24.ru РЕКЛАМА\nПодробнее ↗",true,false),true);
assert.equal(filter.adText("Реклама 12+\nПодарок с запасом\nУзнать больше",true,false),true);
assert.equal(filter.adText("РЕКЛАМА 18+ LOTTEDRINKS.PROMO\nЗа призами",true,false),true);
assert.equal(filter.adText("Оформить заказ\nПодробнее",true,false),false);
assert.equal(filter.adText("Реклама 12+\nУзнать больше",false,false),false);
assert.equal(filter.bottomBanner({left:0,top:650,right:400,bottom:800},400,800),true);
assert.equal(filter.bottomBanner({left:0,top:520,right:400,bottom:800},400,800),true);
assert.equal(filter.bottomBanner({left:0,top:0,right:400,bottom:100},400,800),false);
assert.equal(filter.bottomBanner({left:0,top:760,right:400,bottom:800},400,800),false);
assert.equal(filter.bottomBanner({left:0,top:300,right:400,bottom:500},400,800),false);
assert.equal(filter.siteMode("yandex.ru","/search/touch/"),"search");
assert.equal(filter.siteMode("yandex.ru","/maps/"),"");
assert.equal(filter.siteMode("yandex.ru.example.org","/search/"),"");
assert.equal(filter.siteMode("zaycev.net","/"),"music");
assert.equal(filter.explicitLabel("Я Реклама"),true);
assert.equal(filter.alicePromo("Алиса, запиши в салон красоты\nНовый режим — «Действуй!»\nПодробнее"),true);
assert.equal(filter.alicePromo("Алиса, найди музыку\nПодробнее"),false);
assert.equal(filter.adGrid("Я Реклама\nfiesta-family.ru\nmendeleev-protez.ru\nНовогоднее шоу",false),true);
assert.equal(filter.adGrid("Реклама\nНовости музыкального портала",false),false);
assert.equal(filter.adGrid("Ссылки на fiesta-family.ru и example.com",false),false);
assert.equal(filter.promoCard({left:10,top:520,right:390,bottom:775},400,800),true);
assert.equal(filter.promoCard({left:0,top:0,right:400,bottom:800},400,800),false);
assert.equal(filter.siteMode("ya.ru","/search/"),"search");
assert.equal(filter.searchLabel("Промо · Быстрый и безопасный браузер"),true);
assert.equal(filter.searchLabel("Реклама 12+"),true);
assert.equal(filter.searchLabel("Яндекс.Директ"),true);
assert.equal(filter.searchLabel("Реклама в интернете — статья"),false);
assert.equal(filter.searchLabel("Без рекламы"),false);
assert.equal(filter.searchLabel("Скачать"),false);
assert.equal(filter.searchLabel("Промокод на покупку"),false);
assert.equal(filter.searchLabel("Рейтинг и отзывы"),false);
assert.equal(filter.searchLabel("О рекламе"),false);
const mockCard=(lines,marker=false,direct=false)=>({innerText:lines,matches:()=>direct,querySelector:()=>marker?{}:null,querySelectorAll:()=>[]});
assert.equal(filter.sponsoredCard(mockCard("Быстрый доступ к Почте Mail в Яндекс Браузере\nПромо · Быстрый и безопасный браузер\nСкачать")),true);
assert.equal(filter.sponsoredCard(mockCard("Новости Mail: картина дня\nnews.mail.ru")),false);
assert.equal(filter.sponsoredCard(mockCard("Купите CHANGAN",true)),true);
assert.equal(filter.sponsoredCard(mockCard("Купите CHANGAN",false,true)),true);
assert.equal(filter.sponsoredCard(mockCard("Яндекс Браузер\nplay.google.com\nСкачать")),false);
assert.equal(filter.sponsoredCard(mockCard("Как отключить рекламу\nСоветы")),false);
assert.equal(filter.searchAdLink("https://yabs.yandex.ru/count/123"),true);
assert.equal(filter.searchAdLink("https://yandex.ru/ads/example"),true);
assert.equal(filter.searchAdLink("https://yabs.yandex.ru.example.org/count/123"),false);
assert.equal(filter.searchAdLink("https://play.google.com/store/apps/details?id=example"),false);
assert.equal(filter.searchAdLink("https://yandex.ru/clck/jsredir"),false);
const aliceExplain="Алиса AI объяснит тему\nСложно? Нейросеть расскажет понятно и с примерами\nПопробовать";
assert.equal(filter.alicePromo(aliceExplain),true);
assert.equal(filter.alicePromo("Алиса AI объяснит тему. Нейросеть расскажет понятно и с примерами"),false);
assert.equal(filter.alicePromo("Алиса AI\nПопробовать"),false);
assert.equal(filter.alicePromo("Нейросеть расскажет понятно\nПопробовать"),false);
const aliceRect={left:10,top:520,right:390,bottom:775};
assert.equal(filter.aliceFloatingPromo(aliceExplain,aliceRect,400,800,true,false,false),true);
assert.equal(filter.aliceFloatingPromo(aliceExplain,aliceRect,400,800,false,true,false),true);
assert.equal(filter.aliceFloatingPromo(aliceExplain,aliceRect,400,800,false,false,false),false);
assert.equal(filter.aliceFloatingPromo(aliceExplain,aliceRect,400,800,true,true,true),false);
assert.equal(filter.aliceFloatingPromo(aliceExplain,{left:0,top:0,right:400,bottom:800},400,800,true,true,false),false);
const rutubeApp="Приложение RUTUBE\nВ нём удобнее. И есть скачивание видео\nУстановить";
const rutubeNotice="Блокировщик рекламы и VPN лучше выключить\nОни могут мешать работе RUTUBE";
assert.equal(filter.siteMode("rutube.ru","/"),"rutube");
assert.equal(filter.siteMode("m.rutube.ru","/video/"),"rutube");
assert.equal(filter.siteMode("rutube.ru.example.org","/"),"");
assert.equal(filter.rutubePromo(rutubeApp),true);
assert.equal(filter.rutubePromo(rutubeNotice),true);
assert.equal(filter.rutubePromo("Видео о блокировщиках рекламы и VPN"),false);
assert.equal(filter.rutubePromo("Приложение RUTUBE"),false);
assert.equal(filter.rutubePromoBox(rutubeApp,{left:0,top:0,right:400,bottom:56},400,800,false),true);
assert.equal(filter.rutubePromoBox(rutubeNotice,{left:24,top:660,right:376,bottom:735},400,800,false),true);
assert.equal(filter.rutubePromoBox(rutubeApp,{left:0,top:0,right:400,bottom:800},400,800,false),false);
assert.equal(filter.rutubePromoBox(rutubeNotice,{left:24,top:660,right:376,bottom:735},400,800,true),false);
const subscription="Смотрите в фоновом режиме с подпиской RUTUBE\nВнутри — видео без рекламы, просмотр без интернета и фоновый режим\nУзнать больше\nОформить";
assert.equal(filter.rutubeSubscription(subscription),true);
assert.equal(filter.rutubeSubscription("RUTUBE: видео без рекламы"),false);
assert.equal(filter.rutubeSubscription("Войдите, чтобы продолжить просмотр"),false);
assert.equal(filter.rutubeSubscriptionBox(subscription,{left:8,right:392,top:350,bottom:800},400,800,true,false),true);
assert.equal(filter.rutubeSubscriptionBox(subscription,{left:8,right:392,top:350,bottom:800},400,800,false,false),false);
assert.equal(filter.rutubeSubscriptionBox(subscription,{left:0,right:400,top:0,bottom:800},400,800,true,true),false);
assert.equal(filter.rutubeSubscriptionBox(subscription,{left:8,right:392,top:720,bottom:780},400,800,true,false),false);
const control=(attrs,textContent="")=>({getAttribute:k=>attrs[k]||null,textContent,click(){},disabled:false});
const subscribe=control({"aria-label":"Оформить"}),close=control({"aria-label":"Закрыть"}),more=control({},"Узнать больше");
assert.equal(filter.subscriptionClose({querySelectorAll:()=>[subscribe,more,close]}),close);
assert.equal(filter.subscriptionClose({querySelectorAll:()=>[subscribe,more]}),null);
assert.equal(filter.subscriptionClose({querySelectorAll:()=>[control({class:"modal-close"})]}).getAttribute("class"),"modal-close");
// Overlapping hit-test paths must not repeatedly traverse common ancestors.
// A selector-only path must still be upgraded when a viewport sample hits it.
{
  const body={},chain=Array.from({length:16},()=>({}));
  for(let i=0;i<chain.length;i++)chain[i].parent=chain[i+1]||body;
  const candidates=new Map(),coverage=new Map();
  let walks=0;
  const parent=el=>{walks++;return el.parent;};
  filter.addCandidate(candidates,coverage,chain[0],false,parent,body);
  assert.equal(candidates.size,12);
  const initialWalks=walks;
  for(let i=0;i<100;i++)filter.addCandidate(candidates,coverage,chain[0],false,parent,body);
  assert.equal(walks,initialWalks,"repeated candidates must not walk the same path");
  filter.addCandidate(candidates,coverage,chain[3],true,parent,body);
  assert.equal(candidates.size,15,"later starting point extends the bounded chain");
  assert.equal(candidates.get(chain[0]),false);
  assert.equal(candidates.get(chain[3]),true);
  assert.equal(candidates.get(chain[14]),true);
  filter.addCandidate(candidates,coverage,chain[0],true,parent,body);
  assert.equal(candidates.get(chain[0]),true,"hit-test upgrades prior selector candidates");
  assert.equal(candidates.has(chain[15]),false);
  assert.equal(candidates.has(body),false);
}
// Compact ads require both evidence and a visible positioned modal.
{
  const rect={left:60,top:250,right:340,bottom:490};
  const ad="Реклама\nERID: abc123\nПодробнее";
  assert.equal(filter.compactAdPopup(ad,rect,400,800,true,true,false),true);
  assert.equal(filter.compactAdPopup(ad,rect,400,800,false,true,false),false);
  assert.equal(filter.compactAdPopup(ad,rect,400,800,true,false,false),false);
  assert.equal(filter.compactAdPopup(ad,rect,400,800,true,true,true),false);
  assert.equal(filter.compactAdPopup("Реклама",rect,400,800,true,true,false),false);
  assert.equal(filter.compactAdPopup("Войти в аккаунт",rect,400,800,true,true,false),false);
  assert.equal(filter.compactAdPopup("Принять cookies",rect,400,800,true,true,false),false);
  assert.equal(filter.compactAdPopup(ad,{left:0,top:0,right:400,bottom:800},400,800,true,true,false),false);
  assert.equal(filter.compactAdPopup(ad,{left:0,top:0,right:100,bottom:40},400,800,true,true,false),false);
  assert.equal(filter.compactAdPopup(ad,{left:450,top:250,right:730,bottom:490},400,800,true,true,false),false);
}
// Video sites: slim edge advertisements, not video controls or content.
{
  const top={left:0,top:0,right:400,bottom:64};
  const bottom={left:0,top:738,right:400,bottom:800};
  const ad="Реклама\nERID: abc123\nПодробнее";
  assert.equal(filter.videoSite("m.youtube.com"),true);
  assert.equal(filter.videoSite("RUTUBE.RU."),true);
  assert.equal(filter.videoSite("youtube.com.example.org"),false);
  assert.equal(filter.videoSite("notrutube.ru"),false);
  assert.equal(filter.videoBannerBox(ad,top,400,800,true,false),true);
  assert.equal(filter.videoBannerBox(ad,bottom,400,800,true,false),true);
  assert.equal(filter.videoBannerBox(ad,top,400,800,true,true),false);
  assert.equal(filter.videoBannerBox(ad,top,400,800,false,false),false);
  assert.equal(filter.videoBannerBox("Реклама",top,400,800,true,false),false);
  assert.equal(filter.videoBannerBox("Пауза\nПолноэкранный режим",bottom,400,800,true,false),false);
  assert.equal(filter.videoBannerBox(ad,{left:0,top:300,right:400,bottom:364},400,800,true,false),false);
  assert.equal(filter.videoBannerBox(ad,{left:0,top:0,right:400,bottom:800},400,800,true,false),false);
  assert.equal(filter.videoBannerBox(ad,{left:0,top:0,right:120,bottom:64},400,800,true,false),false);
  assert.equal(filter.videoBannerBox(ad,{left:0,top:820,right:400,bottom:884},400,800,true,false),false);
}
// Music-site display advertising: never classify the audio player or queue.
{
  const strip={left:0,top:0,right:400,bottom:64};
  const card={left:20,top:300,right:380,bottom:580};
  const ad="Реклама\nERID: abc123\nПодробнее";
  const grid="Реклама\nexample.ru\nexample.net\nПерейти на сайт";
  assert.equal(filter.musicBannerBox(ad,strip,400,800,true,false),true);
  assert.equal(filter.musicBannerBox(ad,card,400,800,true,false),true);
  assert.equal(filter.musicBannerBox(grid,card,400,800,true,false),true);
  assert.equal(filter.musicBannerBox(grid,card,400,800,true,true),false);
  assert.equal(filter.musicBannerBox(ad,strip,400,800,true,true),false);
  assert.equal(filter.musicBannerBox(ad,strip,400,800,false,false),false);
  assert.equal(filter.musicBannerBox("Реклама",strip,400,800,true,false),false);
  assert.equal(filter.musicBannerBox("Реклама\nexample.ru\nexample.net",card,400,800,true,false),false);
  assert.equal(filter.musicBannerBox("Следующий трек\nПауза\nГромкость",strip,400,800,true,false),false);
  assert.equal(filter.musicBannerBox(ad,{left:0,top:0,right:400,bottom:800},400,800,true,false),false);
  assert.equal(filter.musicBannerBox(ad,{left:0,top:0,right:120,bottom:80},400,800,true,false),false);
  assert.equal(filter.musicBannerBox(ad,{left:0,top:820,right:400,bottom:900},400,800,true,false),false);
}
console.log("Shield overlay classifier smoke tests passed");


 // Exercise the real scheduling code without needing a browser or wall-clock delays.
 {
   let now=0,id=0,mutate,fullQueries=0;
   const pending=new Map(), listeners=new Map(), winListeners=new Map(), intervals=new Set(), observed=new Set();
   const doc={hidden:false,documentElement:{},body:{},elementFromPoint:()=>null,
     querySelectorAll:()=>{fullQueries++;return [];},
     addEventListener:(name,fn)=>listeners.set(name,fn),
     removeEventListener:(name,fn)=>{if(listeners.get(name)===fn)listeners.delete(name);}};
   const win={addEventListener:(name,fn)=>winListeners.set(name,fn),
     removeEventListener:(name,fn)=>{if(winListeners.get(name)===fn)winListeners.delete(name);}};
   const ctx={URL,document:doc,window:win,innerWidth:400,innerHeight:800,location:{hostname:"example.org",pathname:"/"},
     Date:{now:()=>now},
     setTimeout:(fn,delay)=>{const key=++id;pending.set(key,{fn,due:now+delay});return key;},
     clearTimeout:key=>pending.delete(key),setInterval:()=>{const key=++id;intervals.add(key);return key;},clearInterval:key=>intervals.delete(key),
     MutationObserver:class{constructor(fn){mutate=fn;}observe(target){observed.add(target);}disconnect(){observed.clear();}}};
   const scheduler=vm.runInNewContext(fs.readFileSync("app/src/main/assets/shield_overlay.js","utf8"),ctx);
   const due=()=>[...pending.values()].map(x=>x.due);
   const run=()=>{const [key,value]=pending.entries().next().value;now=value.due;pending.delete(key);value.fn();};
   scheduler.applyFilter(true,false);
   assert.deepEqual(due(),[120]);assert.equal(intervals.size,1);assert.equal(observed.has(doc.documentElement),true);run();
   listeners.get("scroll")();assert.deepEqual(due(),[360]);
   now=150;listeners.get("scroll")();assert.deepEqual(due(),[360]);
   mutate([{type:"childList",target:{}}]);assert.deepEqual(due(),[270]);run();
   listeners.get("scroll")();doc.hidden=true;listeners.get("visibilitychange")();
   assert.deepEqual(due(),[]);assert.equal(intervals.size,0);assert.equal(observed.size,0);listeners.get("scroll")();assert.deepEqual(due(),[]);
   doc.hidden=false;listeners.get("visibilitychange")();assert.deepEqual(due(),[390]);assert.equal(intervals.size,1);assert.equal(observed.has(doc.documentElement),true);
   run();const beforeScroll=fullQueries;assert.ok(beforeScroll>0);
   listeners.get("scroll")();run();assert.equal(fullQueries,beforeScroll,"scroll must not enumerate the DOM");
   listeners.get("scroll")();mutate([{type:"childList",target:{}}]);run();assert.ok(fullQueries>beforeScroll,"mutation must upgrade queued scroll scan");
   const filterState=win.__avroraOverlayFilter;
   filterState.setBackground(true);
   assert.deepEqual(due(),[]);assert.equal(intervals.size,0);assert.equal(observed.size,0);
   listeners.get("visibilitychange")();listeners.get("scroll")();mutate([{type:"childList",target:{}}]);
   assert.deepEqual(due(),[],"native background cannot restart scans");
   filterState.setBackground(false);
   assert.equal(intervals.size,1);assert.equal(observed.has(doc.documentElement),true);assert.equal(due().length,1);run();
   scheduler.applyFilter(true,false,true);
   assert.equal(intervals.size,0);assert.deepEqual(due(),[]);
   scheduler.applyFilter(true,false,false);
   assert.equal(intervals.size,1);assert.equal(due().length,1);
   run();
   const video={tagName:"VIDEO",isConnected:true,paused:false,ended:false};
   assert.equal(scheduler.playingVideo(video),true);
   assert.equal(scheduler.playingVideo({tagName:"AUDIO",isConnected:true,paused:false}),false);
   listeners.get("playing")({target:video});
   const playbackStart=now;
   mutate([{type:"childList",target:{}}]);
   assert.deepEqual(due(),[playbackStart+600],"active video limits full scan cadence");
   now=playbackStart+60;
   mutate([{type:"attributes",target:{},attributeName:"class"}]);
   assert.deepEqual(due(),[playbackStart+600],"player updates cannot defer the scheduled scan");
   run();
   listeners.get("scroll")();
   assert.deepEqual(due(),[now+240],"scroll-only scan retains normal delay");
   mutate([{type:"childList",target:{}}]);run();
   assert.deepEqual(due(),[playbackStart+1200],"promoted scroll waits for full scan budget");
   video.paused=true;listeners.get("pause")({target:video});
   assert.deepEqual(due(),[now+120],"pause restores standard scan scheduling");
   run();
   video.paused=false;listeners.get("playing")({target:video});
   win.__avroraOverlayFilter.setBackground(true);
   listeners.get("playing")({target:video});
   assert.deepEqual(due(),[],"background video cannot restart the scheduler");
   win.__avroraOverlayFilter.setBackground(false);
   assert.deepEqual(due(),[now+120],"foreground restoration performs initial scan normally");
   run();
   const audio={tagName:"AUDIO",isConnected:true,paused:false,ended:false};
   assert.equal(scheduler.playingAudio(audio),true);
   assert.equal(scheduler.playingAudio(video),false);
   listeners.get("playing")({target:audio});
   const audioStart=now;
   mutate([{type:"childList",target:{}}]);
   assert.deepEqual(due(),[audioStart+450],"audio playback limits full scan cadence");
   now=audioStart+40;
   mutate([{type:"attributes",target:{},attributeName:"class"}]);
   assert.deepEqual(due(),[audioStart+450],"audio updates cannot postpone scheduled scan");
   video.paused=false;
   listeners.get("playing")({target:video});
   run();
   assert.deepEqual(due(),[audioStart+600],"video budget takes priority over audio");
   run();
   video.paused=true;listeners.get("pause")({target:video});
   assert.deepEqual(due(),[now+450],"audio budget remains active after video pauses");
   audio.ended=true;listeners.get("ended")({target:audio});
   assert.deepEqual(due(),[now+120],"ending audio restores normal cadence");
   run();
   audio.ended=false;listeners.get("playing")({target:audio});
   win.__avroraOverlayFilter.setBackground(true);
   listeners.get("playing")({target:audio});
   assert.deepEqual(due(),[],"background audio does not restart scanning");
   win.__avroraOverlayFilter.setBackground(false);
   assert.deepEqual(due(),[now+120],"foreground audio resumes scanning");
   assert.equal(scheduler.playingAudio({...audio,isConnected:false}),false);
   win.__avroraOverlayFilter.stop();assert.deepEqual(due(),[]);assert.equal(listeners.size,0);assert.equal(intervals.size,0);assert.equal(observed.size,0);
   console.log("Shield scheduler smoke tests passed");
 }


 // A removed web component must not remain retained by the MutationObserver.
 {
   let id=0, disconnects=0;
   const pending=new Map(), observed=new Set(), listeners=new Map();
   const host={isConnected:true},shadow={host,querySelectorAll:()=>[]};
   const component={shadowRoot:shadow,childElementCount:0,textContent:""};
   const doc={hidden:false,body:{},documentElement:{},elementFromPoint:()=>null,
     querySelectorAll:selector=>selector==="*"&&host.isConnected?[component]:[],
     addEventListener:(name,fn)=>listeners.set(name,fn),removeEventListener:name=>listeners.delete(name)};
   const win={addEventListener:()=>{},removeEventListener:()=>{}};
   const ctx={URL,document:doc,window:win,innerWidth:400,innerHeight:800,
     location:{hostname:"rutube.ru",pathname:"/"},
     setTimeout:fn=>{const key=++id;pending.set(key,fn);return key;},clearTimeout:key=>pending.delete(key),
     setInterval:()=>1,clearInterval:()=>{},
     MutationObserver:class{observe(target){observed.add(target);}disconnect(){disconnects++;observed.clear();}}};
   const scheduler=vm.runInNewContext(fs.readFileSync("app/src/main/assets/shield_overlay.js","utf8"),ctx);
   const run=()=>{const [key,fn]=pending.entries().next().value;pending.delete(key);fn();};
   scheduler.applyFilter(true,false);run();
   assert.equal(observed.has(shadow),true);
   host.isConnected=false;win.__avroraOverlayFilter.scan();run();
   assert.equal(observed.has(shadow),false);assert.equal(observed.has(doc.documentElement),true);
   assert.equal(disconnects,1);
   win.__avroraOverlayFilter.stop();assert.equal(observed.size,0);
   console.log("Shield detached root cleanup test passed");
 }
