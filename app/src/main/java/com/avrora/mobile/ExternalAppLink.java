package com.avrora.mobile;

import java.net.URI;

/** A narrow allowlist of public destinations. Never forward raw website intents. */
final class ExternalAppLink {
    final String label, packageName, appUrl, webUrl;
    private ExternalAppLink(String label,String packageName,String appUrl,String webUrl){
        this.label=label;this.packageName=packageName;this.appUrl=appUrl;this.webUrl=webUrl;
    }
    private static boolean matches(String s,String regex){return s!=null&&s.matches(regex);}
    static ExternalAppLink parse(String raw){
        if(raw==null||raw.length()>2048||raw.indexOf('\\')>=0)return null;
        try{
            URI uri=new URI(raw);
            String scheme=uri.getScheme(),host=uri.getRawAuthority(),path=uri.getRawPath(),query=uri.getRawQuery();
            if(uri.getRawFragment()!=null||host==null||uri.getRawUserInfo()!=null)return null;
            if("https".equals(scheme)&&!BrowserSecurity.validHttps(raw))return null;
            String user=null,phone=null,video=null,app=null;
            if("https".equals(scheme)&&"t.me".equals(host)&&query==null&&matches(path,"/[A-Za-z][A-Za-z0-9_]{3,31}"))user=path.substring(1);
            if("tg".equals(scheme)&&"resolve".equals(host)&&(path==null||path.isEmpty())&&matches(query,"domain=[A-Za-z][A-Za-z0-9_]{3,31}"))user=query.substring(7);
            if("https".equals(scheme)&&"wa.me".equals(host)&&query==null&&matches(path,"/[1-9][0-9]{6,14}"))phone=path.substring(1);
            if("whatsapp".equals(scheme)&&"send".equals(host)&&(path==null||path.isEmpty())&&matches(query,"phone=[1-9][0-9]{6,14}"))phone=query.substring(6);
            if("https".equals(scheme)&&("www.youtube.com".equals(host)||"youtube.com".equals(host)||"m.youtube.com".equals(host))&&"/watch".equals(path)&&matches(query,"v=[A-Za-z0-9_-]{11}"))video=query.substring(2);
            if("https".equals(scheme)&&("www.youtube.com".equals(host)||"youtube.com".equals(host)||"m.youtube.com".equals(host))&&matches(path,"/(shorts|live)/[A-Za-z0-9_-]{11}")&&(query==null||matches(query,"si=[A-Za-z0-9_-]{1,128}")))video=path.substring(path.lastIndexOf('/')+1);
            if("https".equals(scheme)&&"youtu.be".equals(host)&&(query==null||matches(query,"si=[A-Za-z0-9_-]{1,128}"))&&matches(path,"/[A-Za-z0-9_-]{11}"))video=path.substring(1);
            if("https".equals(scheme)&&("www.youtube.com".equals(host)||"youtube.com".equals(host)||"m.youtube.com".equals(host))&&"/watch".equals(path)&&matches(query,"v=[A-Za-z0-9_-]{11}&si=[A-Za-z0-9_-]{1,128}"))video=query.substring(2,13);
            if("vnd.youtube".equals(scheme)&&query==null&&matches(host,"[A-Za-z0-9_-]{11}")&&(path==null||path.isEmpty()))video=host;
            if("https".equals(scheme)&&("www.rustore.ru".equals(host)||"rustore.ru".equals(host))&&query==null&&path!=null&&path.startsWith("/catalog/app/"))app=path.substring(13);
            if("rustore".equals(scheme)&&"apps.rustore.ru".equals(host)&&query==null&&path!=null&&path.startsWith("/app/"))app=path.substring(5);
            if(user!=null)return new ExternalAppLink("Telegram","org.telegram.messenger","tg://resolve?domain="+user,"https://t.me/"+user);
            if(phone!=null)return new ExternalAppLink("WhatsApp","com.whatsapp","whatsapp://send?phone="+phone,"https://wa.me/"+phone);
            if(video!=null)return new ExternalAppLink("YouTube","com.google.android.youtube","https://www.youtube.com/watch?v="+video,"https://www.youtube.com/watch?v="+video);
            if(matches(app,"[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")&&app.length()<=255)return new ExternalAppLink("RuStore","ru.vk.store","rustore://apps.rustore.ru/app/"+app,"https://www.rustore.ru/catalog/app/"+app);
        }catch(Exception ignored){}
        return null;
    }
}
