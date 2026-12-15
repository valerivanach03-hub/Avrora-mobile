package com.avrora.mobile;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Data-only, exact-host supplemental filter list. No executable rules. */
final class ShieldFilterList {
    static final int MAX_BYTES=65536, MAX_HOSTS=2048;
    private static final String URL_STRING="https://raw.githubusercontent.com/valerivanach03-hub/Avrora-mobile/shield-filters/filters/hosts-v1.txt";
    private ShieldFilterList(){}
    static Set<String> parse(String raw) throws IOException {
        if(raw==null||raw.length()>MAX_BYTES||!raw.matches("[\\x20-\\x7e\\n]*"))throw new IOException("Invalid filter encoding");
        int split=raw.indexOf('\n');
        if(split!=71||!raw.substring(0,split).matches("sha256 [0-9a-f]{64}"))throw new IOException("Invalid filter header");
        String payload=raw.substring(split+1);
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.US_ASCII));
            StringBuilder hex=new StringBuilder(64);
            for(byte b:digest)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            if(!hex.toString().equals(raw.substring(7,split)))throw new IOException("Checksum mismatch");
        }catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
        Set<String> hosts=new HashSet<>();
        if(!payload.isEmpty()&&!payload.endsWith("\n"))throw new IOException("Incomplete filter");
        if(!payload.isEmpty())for(String h:payload.substring(0,payload.length()-1).split("\n",-1)){
            if(h.length()>253||!h.matches("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.){2,}[a-z]{2,63}")||!hosts.add(h)||hosts.size()>MAX_HOSTS)
                throw new IOException("Invalid host list");
        }
        return Collections.unmodifiableSet(hosts);
    }
    static boolean blocks(Set<String> hosts,String host){
        if(host==null||hosts.isEmpty())return false;
        String h=host.toLowerCase(Locale.ROOT);
        if(h.endsWith("."))h=h.substring(0,h.length()-1);
        return hosts.contains(h);
    }
    static String download() throws IOException {
        HttpsURLConnection c=(HttpsURLConnection)new URL(URL_STRING).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);
        c.setUseCaches(false);c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("User-Agent","Avrora-Mobile-Shield");
        try{
            if(c.getResponseCode()!=200||c.getContentLength()>MAX_BYTES)throw new IOException("Filter unavailable");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Filter too large");out.write(buf,0,n);}
                String raw=new String(out.toByteArray(),StandardCharsets.US_ASCII);
                parse(raw);return raw;
            }
        }finally{c.disconnect();}
    }
}
