package com.avrora.mobile;

import java.net.URI;

/** A narrow allowlist of public destinations. Never forward raw website intents. */
final class ExternalAppLink {
    final String label, packageName, appUrl, webUrl;
    private ExternalAppLink(String label,String packageName,String appUrl,String webUrl){
        this.label=label;this.packageName=packageName;this.appUrl=appUrl;this.webUrl=webUrl;
    }
    private static boolean matches(String s,String regex){return s!=null&&s.matches(regex);}
    // Only canonical app details; no fragments, encoded keys, duplicate IDs,
    // user info, alternate ports or opaque URI forms.
    static String playAppId(String raw){
        if(raw==null||raw.length()>2048||raw.indexOf('\\')>=0)return null;
        try{
            URI uri=new URI(raw);
            String scheme=uri.getScheme(),host=uri.getRawAuthority(),path=uri.getRawPath();
            if(uri.getRawFragment()!=null||uri.getRawUserInfo()!=null)return null;
            boolean market="market".equals(scheme)&&"details".equals(host)&&(path==null||path.isEmpty()||"/".equals(path));
            boolean web="https".equals(scheme)&&"play.google.com".equals(host)&&"/store/apps/details".equals(path)&&BrowserSecurity.validHttps(raw);
            if(!market&&!web)return null;
            String query=uri.getRawQuery(),id=null;
            if(query==null)return null;
            java.util.HashSet<String> seen=new java.util.HashSet<>();
            for(String part:query.split("&",-1)){
                int equals=part.indexOf('=');
                if(equals<=0)return null;
                String key=part.substring(0,equals),value=part.substring(equals+1);
                if(!matches(key,"[A-Za-z][A-Za-z0-9_]{0,63}")||!seen.add(key))return null;
                if("id".equals(key))id=value;
            }
            return matches(id,"[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")&&id.length()<=255?id:null;
        }catch(Exception ignored){return null;}
    }
    // Detect explicit impersonation of supported service hosts in the authority,
    // not in a page path or query. This is a local heuristic, not a reputation list.
    static boolean suspiciousDestination(String raw){
        if(raw==null||raw.length()>16384)return false;
        try{
            URI uri=new URI(raw);
            if(!"https".equalsIgnoreCase(uri.getScheme())&&!"http".equalsIgnoreCase(uri.getScheme()))return false;
            String authority=uri.getRawAuthority();
            if(authority==null)return false;
            String lower=authority.toLowerCase(java.util.Locale.ROOT);
            if(lower.indexOf('@')>=0||lower.indexOf('%')>=0)return true;
            String host=uri.getHost();
            if(host==null)host=authority;
            host=java.net.IDN.toASCII(host,java.net.IDN.USE_STD3_ASCII_RULES).toLowerCase(java.util.Locale.ROOT);
            if(host.endsWith("."))host=host.substring(0,host.length()-1);
            String[] trusted={"google.com","youtube.com","youtu.be","t.me","telegram.org","wa.me","whatsapp.com","rustore.ru"};
            for(String domain:trusted){
                if(host.equals(domain)||host.endsWith("."+domain))return false;
            }
            for(String domain:trusted){
                if(host.startsWith(domain+".")||host.contains("."+domain+"."))return true;
            }
        }catch(Exception ignored){}
        return false;
    }
    static boolean directUserAction(boolean gesture,boolean popupGesture,boolean redirect){
        return !redirect&&(gesture||popupGesture);
    }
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
