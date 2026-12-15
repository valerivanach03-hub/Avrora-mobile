package com.avrora.mobile;

import java.net.URI;
import java.net.URLDecoder;
import java.util.*;

/** Optional cleaning of explicitly entered HTTPS addresses, not redirects. */
final class LinkPrivacy {
    private static final Set<String> TRACKERS=new HashSet<>(Arrays.asList(
        "utm_source","utm_medium","utm_campaign","utm_term","utm_content","utm_id",
        "utm_source_platform","utm_creative_format","utm_marketing_tactic",
        "gclid","dclid","fbclid","msclkid","yclid","ttclid","twclid","gbraid","wbraid"));
    private LinkPrivacy(){}
    static String clean(String raw){
        if(raw==null||raw.length()>16384||raw.indexOf('?')<0||!BrowserSecurity.validHttps(raw))return raw;
        try{
            URI uri=new URI(raw);
            String query=uri.getRawQuery();
            if(query==null||query.isEmpty()||query.indexOf(';')>=0)return raw;
            String path=uri.getPath();
            if(path==null)return raw;
            // Do not change likely authentication, payment or download URLs.
            if(path.toLowerCase(Locale.ROOT).matches(".*(?:^|/)(?:oauth[^/]*|auth[^/]*|login|signin|sso|callback|checkout|payment|download[^/]*|reset-password|verify)(?:/|$).*"))return raw;
            String[] parts=query.split("&",-1);
            if(parts.length>128)return raw;
            ArrayList<String> kept=new ArrayList<>(parts.length);
            boolean changed=false;
            for(String part:parts){
                if(part.isEmpty())return raw;
                int eq=part.indexOf('=');
                String key=URLDecoder.decode(eq<0?part:part.substring(0,eq),"UTF-8").toLowerCase(Locale.ROOT);
                // Ambiguous keys and known signing/credential schemes: leave the entire URL alone.
                if(!key.matches("[a-z0-9_.-]+")||key.matches(".*(?:sig|token|secret|credential|password|auth|nonce|hmac|hash|expires|expiry|session|saml|assertion|ticket).*")
                    ||key.equals("code")||key.equals("state")||key.equals("key")||key.equals("policy")||key.equals("sp")||key.equals("sv")||key.equals("se")||key.startsWith("x-amz-")||key.startsWith("x-goog-"))return raw;
                if(TRACKERS.contains(key))changed=true;else kept.add(part);
            }
            if(!changed)return raw;
            int q=raw.indexOf('?'),fragment=raw.indexOf('#');
            if(fragment>=0&&fragment<q)return raw;
            StringBuilder cleanedQuery=new StringBuilder();
            for(String part:kept){if(cleanedQuery.length()>0)cleanedQuery.append('&');cleanedQuery.append(part);}
            String cleaned=raw.substring(0,q)+(kept.isEmpty()?"":"?"+cleanedQuery)+(fragment<0?"":raw.substring(fragment));
            return BrowserSecurity.validHttps(cleaned)?cleaned:raw;
        }catch(Exception e){return raw;}
    }
}
