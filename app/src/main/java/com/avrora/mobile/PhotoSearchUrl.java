package com.avrora.mobile;
import java.net.URI;
import java.util.Locale;
final class PhotoSearchUrl {
    static final String BASE="https://yandex.com/images/search";
    // Accept only image-search result URLs with a nonempty CBIR identifier.
    static String result(String value){
        if(value==null||value.length()>12000)return null;
        try{
            String v=value.trim();
            if(v.startsWith("?"))v=BASE+v;
            else if(v.startsWith("/images/search?"))v="https://yandex.com"+v;
            else if(v.startsWith("rpt=")||v.startsWith("cbir_id="))v=BASE+"?"+v;
            if(!BrowserSecurity.validHttps(v))return null;
            URI u=new URI(v);
            String host=u.getHost();if(host==null)return null;host=host.toLowerCase(Locale.ROOT);
            if(!host.equals("yandex.com")&&!host.equals("yandex.ru")&&!host.equals("www.yandex.com")&&!host.equals("www.yandex.ru"))return null;
            if(u.getPort()!=-1&&u.getPort()!=443)return null;
            String path=u.getPath();if(!"/images/search".equals(path)&&!"/images/touch/search".equals(path))return null;
            String query=u.getRawQuery();if(query==null)return null;
            for(String pair:query.split("&"))if(pair.startsWith("cbir_id=")&&pair.length()>8)return v;
        }catch(Exception ignored){}
        return null;
    }
}
