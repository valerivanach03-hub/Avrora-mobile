package com.avrora.mobile;

import java.net.URI;
import java.util.Locale;

/** Local metadata checks only. No claim that downloaded bytes are malware-free. */
final class DownloadSecurity {
    private static final String EXEC="apk|apks|xapk|apkm|aab|exe|msi|bat|cmd|com|scr|ps1|sh|jar|dex|js|vbs|hta";
    private static final String ARCHIVE="zip|rar|7z|tar|gz";
    private static String normalized(String raw){
        if(raw==null)return "";
        String s=raw;
        if(s.length()>16384)s=s.substring(0,16384);
        for(int i=0;i<2;i++){
            try{String decoded=java.net.URLDecoder.decode(s.replace("+","%2B"),"UTF-8");if(decoded.equals(s))break;s=decoded;}
            catch(Exception ignored){break;}
        }
        return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKC)
            .replaceAll("[\\p{Cf}\\p{Cntrl}]","").toLowerCase(Locale.ROOT);
    }
    private static boolean suffix(String raw,String list){
        return java.util.regex.Pattern.compile("\\.(?:"+list+")(?:$|[\\s;\"'/?#.]|\\u0000)").matcher(normalized(raw)).find();
    }
    static int risk(String url,String name,String disposition,String mime){
        String path="";
        try{if(url!=null)path=new URI(url).getRawPath();}catch(Exception ignored){}
        String type=normalized(mime).split(";",2)[0].trim();
        if(type.matches("application/(vnd\\.android\\.package-archive|x-msdownload|x-msi|x-executable|x-sh|java-archive|javascript|x-javascript|x-dosexec)")||
            type.matches("text/(javascript|x-shellscript)")||
            suffix(name,EXEC)||suffix(path,EXEC)||suffix(disposition,EXEC))return 2;
        if(type.matches("application/(zip|x-zip-compressed|x-rar-compressed|vnd\\.rar|x-7z-compressed|x-tar|gzip|x-gzip)")||
            suffix(name,ARCHIVE)||suffix(path,ARCHIVE)||suffix(disposition,ARCHIVE))return 1;
        return 0;
    }
    static String warning(int risk){
        if(risk>=2)return "Исполняемый файл или установочный пакет. Устанавливайте и открывайте его только из доверенного источника. Содержимое файла не проверено антивирусом.";
        if(risk==1)return "Архив может содержать опасные файлы. Проверяйте его содержимое перед распаковкой.";
        return "";
    }
    static boolean validSource(String url){
        return BrowserSecurity.validHttps(url)&&!ExternalAppLink.suspiciousDestination(url)&&ExternalAppLink.suspiciousNestedHost(url)==null;
    }
}
