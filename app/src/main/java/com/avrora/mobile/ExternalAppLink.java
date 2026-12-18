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
    private static final String[] PROTECTED_HOSTS={"google.com","youtube.com","youtu.be","t.me","telegram.org","wa.me","whatsapp.com","rustore.ru"};
    // Deliberately limited confusable mapping; ordinary international domains
    // remain usable. Never treat a matching skeleton as a trusted host.
    private static String skeleton(String host){
        String normalized=java.text.Normalizer.normalize(host,java.text.Normalizer.Form.NFKC).toLowerCase(java.util.Locale.ROOT);
        StringBuilder out=new StringBuilder();
        String lookalikes="аеорсхуіјѕӏԁԛαεορικτυχ";
        String latin="aeopcxyijsldqaeopiktyx";
        for(int i=0;i<normalized.length();i++){
            char c=normalized.charAt(i);int n=lookalikes.indexOf(c);
            out.append(n>=0?latin.charAt(n):c);
        }
        return out.toString();
    }
    private static boolean under(String host,String domain){return host.equals(domain)||host.endsWith("."+domain);}
    private static boolean embedded(String host,String domain){return host.startsWith(domain+".")||host.contains("."+domain+".");}
    static boolean suspiciousDestination(String raw){
        if(raw==null||raw.length()>16384)return false;
        try{
            URI uri=new URI(raw);
            if(!"https".equalsIgnoreCase(uri.getScheme())&&!"http".equalsIgnoreCase(uri.getScheme()))return false;
            String authority=uri.getRawAuthority();
            if(authority==null)return false;
            if(authority.indexOf('@')>=0||authority.indexOf('%')>=0)return true;
            String host=uri.getHost();
            if(host==null)host=authority;
            String ascii=java.net.IDN.toASCII(host,java.net.IDN.USE_STD3_ASCII_RULES).toLowerCase(java.util.Locale.ROOT);
            if(ascii.endsWith("."))ascii=ascii.substring(0,ascii.length()-1);
            for(String domain:PROTECTED_HOSTS)if(under(ascii,domain))return false;
            String unicode=java.net.IDN.toUnicode(ascii);
            String folded=skeleton(unicode);
            for(String domain:PROTECTED_HOSTS){
                if(embedded(ascii,domain)||under(folded,domain)||embedded(folded,domain))return true;
            }
        }catch(Exception ignored){}
        return false;
    }
    // Display only the authority in a warning, never query strings or credentials.
    static String warningHost(String raw){
        try{
            URI uri=new URI(raw);
            String host=uri.getHost();
            if(host==null){
                String authority=uri.getRawAuthority();
                if(authority==null)return "";
                host=authority.substring(authority.lastIndexOf('@')+1);
            }
            return java.net.IDN.toASCII(host,java.net.IDN.USE_STD3_ASCII_RULES).toLowerCase(java.util.Locale.ROOT);
        }catch(Exception ignored){return "";}
    }
    // Inspect explicit redirect parameters only. No network lookup and no URL retention.
    static String suspiciousNestedHost(String raw){
        if(raw==null||raw.length()>16384)return null;
        try{
            String query=new URI(raw).getRawQuery();
            if(query==null)return null;
            for(String part:query.split("&",65)){
                int eq=part.indexOf('=');
                if(eq<=0)continue;
                String key=java.net.URLDecoder.decode(part.substring(0,eq),"UTF-8").toLowerCase(java.util.Locale.ROOT);
                if(!key.matches("url|redirect|redirect_url|redirect_uri|next|target|destination|continue|return_url"))continue;
                String value=part.substring(eq+1);
                for(int i=0;i<3;i++){
                    if(value.startsWith("//"))value="https:"+value;
                    if(suspiciousDestination(value))return warningHost(value);
                    String decoded=java.net.URLDecoder.decode(value,"UTF-8");
                    if(decoded.equals(value)||decoded.length()>16384)break;
                    value=decoded;
                }
            }
        }catch(Exception ignored){}
        return null;
    }
    // Count only redirects reported by WebView, within a bounded time window.
    static final class RedirectBudget {
        private long started=-1L;
        private int count;
        void reset(){started=-1L;count=0;}
        boolean blocked(boolean redirect,boolean gesture,long now){
            if(!redirect){if(gesture)reset();return false;}
            if(started<0||now<started||now-started>=10000L){started=now;count=0;}
            if(count<13)count++;
            return count>=13;
        }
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
