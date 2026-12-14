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
          function trim(map){
            var bytes=0,now=Date.now();
            map.forEach(function(v,k){if(now-v.time>120000)map.delete(k);else bytes+=v.blob.size;});
            while(map.size>6||bytes>budget){var k=map.keys().next().value;bytes-=map.get(k).blob.size;map.delete(k);}
          }
          function remember(a){
            if(!a||!a.hasAttribute('download'))return;
            var url=a.href;if(!url||url.indexOf('blob:'+location.origin+'/')!==0)return;
            var entry=known.get(url);if(!entry)return;
            pending.set(url,{blob:entry.blob,time:Date.now()});trim(pending);
            setTimeout(function(){trim(pending);},120100);
          }
          URL.createObjectURL=function(value){
            var url=create.apply(this,arguments);
            if(value instanceof Blob&&value.size>0&&value.size<=limit){
              known.set(url,{blob:value,time:Date.now()});trim(known);
              setTimeout(function(){trim(known);},120100);
            }return url;
          };
          URL.revokeObjectURL=function(url){known.delete(String(url));return revoke.apply(this,arguments);};
          HTMLAnchorElement.prototype.click=function(){remember(this);return click.apply(this,arguments);};
          document.addEventListener('click',function(e){var a=e.target&&e.target.closest?e.target.closest('a[download]'):null;remember(a);},true);
          window.__avroraBlobCapture={take:function(url){trim(pending);var entry=pending.get(url);pending.delete(url);return entry?entry.blob:null;}};
        })();
        """;
    static void install(WebView w){w.evaluateJavascript(SCRIPT,null);}
}
