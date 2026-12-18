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
    // Every redirect is resolved against its actual response URL and validated
    // before a new network request. The caller must disable automatic redirects.
    static String redirectTarget(String current,String location,int redirects){
        if(redirects>=5||!validSource(current)||location==null||location.isEmpty()||location.length()>16384)return null;
        try{
            String next=new URI(current).resolve(new URI(location)).toString();
            return validSource(next)?next:null;
        }catch(Exception ignored){return null;}
    }
    // Reject a more dangerous redirect target before contacting its server.
    // Response headers and file bytes are checked again after connection.
    static String checkedRedirectTarget(String current,String location,int redirects,int approvedRisk){
        if(approvedRisk<0||approvedRisk>2)return null;
        String next=redirectTarget(current,location,redirects);
        return next!=null&&risk(next,null,null,null)<=approvedRisk?next:null;
    }
    private static boolean starts(byte[] b,int... signature){
        if(b==null||b.length<signature.length)return false;
        for(int i=0;i<signature.length;i++)if((b[i]&255)!=signature[i])return false;
        return true;
    }
    // Recognize a few common executable and archive signatures, not malware.
    static int contentRisk(byte[] b){
        if(starts(b,0x4d,0x5a)||starts(b,0x7f,0x45,0x4c,0x46)||
            starts(b,0x64,0x65,0x78,0x0a)||starts(b,0x23,0x21)||
            starts(b,0xfe,0xed,0xfa,0xce)||starts(b,0xfe,0xed,0xfa,0xcf)||
            starts(b,0xce,0xfa,0xed,0xfe)||starts(b,0xcf,0xfa,0xed,0xfe))return 2;
        if(starts(b,0x50,0x4b,3,4)||starts(b,0x50,0x4b,5,6)||starts(b,0x50,0x4b,7,8)||
            starts(b,0x37,0x7a,0xbc,0xaf,0x27,0x1c)||starts(b,0x52,0x61,0x72,0x21,0x1a,0x07)||
            starts(b,0x1f,0x8b))return 1;
        return 0;
    }
    static byte[] readPrefix(java.io.InputStream in)throws java.io.IOException{
        byte[] b=new byte[16];int length=0;
        while(length<b.length){int n=in.read(b,length,b.length-length);if(n<0)break;if(n==0)break;length+=n;}
        return java.util.Arrays.copyOf(b,length);
    }
    static boolean validSource(String url){
        return BrowserSecurity.validHttps(url)&&!ExternalAppLink.suspiciousDestination(url)&&ExternalAppLink.suspiciousNestedHost(url)==null;
    }
}
