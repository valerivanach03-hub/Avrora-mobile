package com.avrora.mobile;
import java.util.List;
final class BackNavigation {
    static int previous(List<String> urls,int index,String current){
        for(int i=Math.min(index-1,urls.size()-1);i>=0;i--){
            String url=urls.get(i);
            if(BrowserSecurity.validHttps(url)&&!url.equals(current))return i;
        }
        return -1;
    }
    static String popPrevious(List<String> urls,String current){
        while(!urls.isEmpty()){
            String url=urls.remove(urls.size()-1);
            if(BrowserSecurity.validHttps(url)&&!url.equals(current))return url;
        }
        return null;
    }
}
