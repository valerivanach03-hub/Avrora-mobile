package com.avrora.mobile;

import java.net.URI;
import java.net.IDN;
import java.util.*;

/** File chooser policy for the top-level HTTPS origin, not individual frames. */
final class SitePermissionPolicy {
    private SitePermissionPolicy(){}
    static boolean pickerAuthorityAllowed(String authority,String ownPackage,String providerPackage,boolean readGrant){
        if(!readGrant||authority==null||authority.isEmpty()||ownPackage==null||ownPackage.isEmpty())return false;
        String name=authority.toLowerCase(Locale.ROOT),own=ownPackage.toLowerCase(Locale.ROOT);
        return !name.equals(own)&&!name.startsWith(own+".")&&!ownPackage.equals(providerPackage);
    }
    static String origin(String raw){
        if(!BrowserSecurity.validHttps(raw))return "";
        try{
            URI uri=new URI(raw);
            String host=uri.getHost();
            if(host==null)host=IDN.toASCII(uri.getRawAuthority(),IDN.USE_STD3_ASCII_RULES);
            if(host==null||host.isEmpty())return "";
            int port=uri.getPort();
            return "https://"+host.toLowerCase(Locale.ROOT)+(port==-1||port==443?"":":"+port);
        }catch(Exception e){return "";}
    }
    static boolean allowsFiles(boolean enabled,Set<String> blocked,String url){
        String key=origin(url);
        return enabled&&!key.isEmpty()&&!blocked.contains(key);
    }
    static Set<String> normalized(Set<String> stored){
        Set<String> next=new HashSet<>();
        for(String raw:stored){String key=origin(raw);if(!key.isEmpty()&&key.equals(raw))next.add(key);}
        return Collections.unmodifiableSet(next);
    }
    static Set<String> changed(Set<String> old,String url,boolean allow){
        String key=origin(url);
        if(key.isEmpty())return old;
        Set<String> next=new HashSet<>(old);
        if(allow)next.remove(key);else next.add(key);
        return Collections.unmodifiableSet(next);
    }
}
