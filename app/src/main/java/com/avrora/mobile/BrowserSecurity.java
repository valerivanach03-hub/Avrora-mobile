package com.avrora.mobile;
import java.net.URI;
import java.net.IDN;
import java.util.Locale;
final class BrowserSecurity {
    static boolean validHttps(String raw){
        if(raw==null||raw.length()>16384||!raw.startsWith("https://")||raw.indexOf('\\')>=0)return false;
        for(int i=0;i<raw.length();i++)if(Character.isISOControl(raw.charAt(i))||Character.isWhitespace(raw.charAt(i)))return false;
        try{
            URI u=new URI(raw);
            String authority=u.getRawAuthority();
            if(authority==null||authority.isEmpty()||authority.indexOf('@')>=0||authority.indexOf('%')>=0||u.getRawUserInfo()!=null)return false;
            if(u.getHost()!=null)return u.getPort()>=-1&&u.getPort()<=65535&&u.getPort()!=0&&!authority.endsWith(":");
            // Java URI does not parse internationalized domain names as hosts.
            if(authority.indexOf(':')>=0||authority.indexOf('[')>=0||authority.indexOf(']')>=0)return false;
            String ascii=IDN.toASCII(authority,IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
            if(ascii.length()>253||ascii.isEmpty()||ascii.startsWith(".")||ascii.endsWith(".."))return false;
            return new URI("https://"+ascii).getHost()!=null;
        }catch(Exception e){return false;}
    }
}
