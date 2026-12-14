package com.avrora.mobile;
import android.webkit.WebView;

final class BlobCapture {
    // Preserve only files offered through a download anchor, for the browser's
    // confirmation dialog. Do not extend the lifetime of the URL itself.
    private static final String SCRIPT = """
        (function(){
          if(location.protocol!=='https:'||window.__avroraBlobCapture)return;
          var create=URL.createObjectURL,revoke=URL.revokeObjectURL,click=HTMLAnchorElement.prototype.click;
          var known=new Map(),pending=new Map(),limit=32*1024*1024,budget=48*1024*1024;
          var ttl=120000,timer=null,due=0;
          function trim(map,now){
            var bytes=0;
            map.forEach(function(v,k){if(now-v.time>=ttl)map.delete(k);else bytes+=v.blob.size;});
            while(map.size>6||bytes>budget){var k=map.keys().next().value;bytes-=map.get(k).blob.size;map.delete(k);}
          }
          // One cleanup timer for all retained blobs, rather than a timer per
          // object URL. MediaSource objects and oversized blobs are not retained.
          function cleanup(){
            var now=Date.now(),next=Infinity;
            trim(known,now);trim(pending,now);
            known.forEach(function(v){next=Math.min(next,v.time+ttl);});
            pending.forEach(function(v){next=Math.min(next,v.time+ttl);});
            if(timer!==null&&due===next)return;
            if(timer!==null){clearTimeout(timer);timer=null;}
            due=next;
            if(next!==Infinity)timer=setTimeout(function(){timer=null;cleanup();},Math.max(1,next-now));
          }
          function remember(a){
            if(!a||!a.hasAttribute('download'))return;
            var url=a.href;if(!url||url.indexOf('blob:'+location.origin+'/')!==0)return;
            cleanup();var entry=known.get(url);if(!entry)return;
            pending.set(url,{blob:entry.blob,time:Date.now()});cleanup();
          }
          URL.createObjectURL=function(value){
            var url=create.apply(this,arguments);
            if(value instanceof Blob&&value.size>0&&value.size<=limit){
              known.set(url,{blob:value,time:Date.now()});cleanup();
            }return url;
          };
          URL.revokeObjectURL=function(url){if(known.delete(String(url)))cleanup();return revoke.apply(this,arguments);};
          HTMLAnchorElement.prototype.click=function(){remember(this);return click.apply(this,arguments);};
          document.addEventListener('click',function(e){var a=e.target&&e.target.closest?e.target.closest('a[download]'):null;remember(a);},true);
          window.__avroraBlobCapture={take:function(url){cleanup();var entry=pending.get(url);if(pending.delete(url))cleanup();return entry?entry.blob:null;}};
        })();
        """;
    static void install(WebView w){w.evaluateJavascript(SCRIPT,null);}
}
