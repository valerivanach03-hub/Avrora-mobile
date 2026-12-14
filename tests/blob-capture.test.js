const assert=require("node:assert/strict");
const fs=require("node:fs"),vm=require("node:vm");
const source=fs.readFileSync("app/src/main/java/com/avrora/mobile/BlobCapture.java","utf8");
const script=source.split('"""')[1];
assert.ok(script);
let now=0,id=0,sequence=0;
const timers=new Map(),revoked=[];
class Blob {constructor(size){this.size=size;}}
class MediaSource {}
class Anchor {constructor(href,download=true){this.href=href;this.download=download;}hasAttribute(key){return key==="download"&&this.download;}click(){return "clicked";}}
const ctx={Blob,HTMLAnchorElement:Anchor,location:{protocol:"https:",origin:"https://example.org"},
  window:{},document:{addEventListener(){}},Date:{now:()=>now},
  URL:{createObjectURL:()=>"blob:https://example.org/"+(++sequence),revokeObjectURL:url=>revoked.push(url)},
  setTimeout:(fn,delay)=>{const key=++id;timers.set(key,{fn,due:now+delay});return key;},clearTimeout:key=>timers.delete(key)};
const advance=to=>{for(;;){const next=[...timers].filter(([,v])=>v.due<=to).sort((a,b)=>a[1].due-b[1].due)[0];if(!next)break;now=next[1].due;timers.delete(next[0]);next[1].fn();}now=to;};
vm.runInNewContext(script,ctx);
const take=url=>ctx.window.__avroraBlobCapture.take(url);
const media=ctx.URL.createObjectURL(new MediaSource());
assert.equal(timers.size,0);
new Anchor(media).click();assert.equal(take(media),null);
const huge=ctx.URL.createObjectURL(new Blob(33*1024*1024));
assert.equal(timers.size,0);
for(let i=0;i<100;i++){ctx.URL.createObjectURL(new Blob(32));assert.equal(timers.size,1);}
const blob=new Blob(128),url=ctx.URL.createObjectURL(blob);
assert.equal(new Anchor(url).click(),"clicked");
ctx.URL.revokeObjectURL(url);
assert.deepEqual(revoked,[url]);assert.equal(take(url),blob);assert.equal(take(url),null);
const later=ctx.URL.createObjectURL(new Blob(64));
advance(119000);new Anchor(later).click();assert.equal(timers.size,1);
advance(120000);assert.equal(timers.size,1);
advance(239000);assert.equal(timers.size,0);assert.equal(take(later),null);
const last=ctx.URL.createObjectURL(new Blob(16));ctx.URL.revokeObjectURL(last);assert.equal(timers.size,0);
console.log("Blob cleanup and download retention tests passed");
