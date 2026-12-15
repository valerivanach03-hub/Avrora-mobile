package com.avrora.mobile;

import java.util.*;

/** Site preferences only restrict globally enabled advertising protections. */
final class SiteProtection {
    static final int NETWORK=1, COSMETIC=2, POPUPS=4, ALL=7;
    private SiteProtection(){}
    static boolean enabled(boolean global,Set<String> exceptions,Map<String,Integer> disabled,String host,int feature){
        Integer mask=disabled.get(host);
        return global&&!exceptions.contains(host)&&(mask==null||(mask&feature)==0);
    }
    static Map<String,Integer> changed(Map<String,Integer> old,String host,int feature,boolean on){
        Map<String,Integer> next=new HashMap<>(old);
        if(host==null||host.isEmpty()||host.length()>253||(feature!=NETWORK&&feature!=COSMETIC&&feature!=POPUPS))return old;
        int mask=old.containsKey(host)?old.get(host):0;
        mask=on?mask&~feature:mask|feature;
        if(mask==0)next.remove(host);else next.put(host,mask);
        return Collections.unmodifiableMap(next);
    }
    static Map<String,Integer> decode(Set<String> entries){
        Map<String,Integer> result=new HashMap<>();
        for(String entry:entries){
            int colon=entry.indexOf(':');
            if(colon!=1)continue;
            int mask=entry.charAt(0)-'0';
            String host=entry.substring(2);
            if(mask>=1&&mask<=ALL&&!host.isEmpty()&&host.length()<=253)result.put(host,mask);
        }
        return Collections.unmodifiableMap(result);
    }
    static Set<String> encode(Map<String,Integer> disabled){
        Set<String> result=new HashSet<>();
        for(Map.Entry<String,Integer> entry:disabled.entrySet())result.add(entry.getValue()+":"+entry.getKey());
        return result;
    }
}
