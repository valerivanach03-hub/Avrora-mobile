package com.avrora.mobile;

public final class DownloadSecurityTest {
    private static void check(int expected,String url,String name,String disposition,String mime){
        int actual=DownloadSecurity.risk(url,name,disposition,mime);
        if(actual!=expected)throw new AssertionError("Expected "+expected+" got "+actual+" for "+name+" "+url);
    }
    public static void main(String[] args){
        check(2,"https://example.test/app.APK","file.pdf",null,"application/pdf");
        check(2,"https://example.test/app%2eapk","file",null,null);
        check(2,"https://example.test/app%252eapk","file",null,null);
        check(2,null,"invoice.pdf.exe",null,"application/pdf");
        check(2,null,"file.ＡＰＫ",null,null);
        check(2,null,"file.a\u202Epk",null,null);
        check(2,null,"file",null,"application/vnd.android.package-archive");
        check(2,null,"file","attachment; filename*=UTF-8''file%2Eapk",null);
        check(2,null,"file","attachment; filename=\"payload.apk\"","image/png");
        check(1,null,"backup.zip",null,null);
        check(1,null,"file",null,"application/x-7z-compressed");
        check(0,null,"photo.jpg",null,"image/jpeg");
        check(0,"https://example.test/report.pdf","report.pdf",null,"application/pdf");
        check(0,"https://example.test/image?note=app.apk","image.png",null,"image/png");
        check(0,null,"notapk",null,null);
        if(!DownloadSecurity.validSource("https://example.test/file"))throw new AssertionError("Legitimate HTTPS rejected");
        for(String raw:new String[]{"http://example.test/file","file:///tmp/a","https://t.me.evil.test/a","https://example.test/?next=https://t.me.evil.test/"})
            if(DownloadSecurity.validSource(raw))throw new AssertionError("Unsafe download source accepted");
        String base="https://example.test/files/app.apk";
        if(!"https://example.test/next.apk".equals(DownloadSecurity.redirectTarget(base,"/next.apk",0)))throw new AssertionError("Relative redirect");
        if(!"https://cdn.example.test/app.apk".equals(DownloadSecurity.redirectTarget(base,"https://cdn.example.test/app.apk",4)))throw new AssertionError("HTTPS redirect");
        for(String next:new String[]{null,"","http://example.test/app.apk","https://t.me.evil.test/a","https://example.test/?next=https://t.me.evil.test/","file:///tmp/app.apk","https://user@evil.test/a"})
            if(DownloadSecurity.redirectTarget(base,next,0)!=null)throw new AssertionError("Unsafe redirect");
        if(DownloadSecurity.redirectTarget(base,"/next.apk",5)!=null)throw new AssertionError("Redirect limit");
        for(byte[] bytes:new byte[][]{{0x4d,0x5a},{0x7f,0x45,0x4c,0x46},{0x64,0x65,0x78,0x0a},{0x23,0x21}})
            if(DownloadSecurity.contentRisk(bytes)!=2)throw new AssertionError("Executable signature missed");
        for(byte[] bytes:new byte[][]{{0x50,0x4b,3,4},{0x50,0x4b,5,6},{0x37,0x7a,(byte)0xbc,(byte)0xaf,0x27,0x1c},{0x1f,(byte)0x8b}})
            if(DownloadSecurity.contentRisk(bytes)!=1)throw new AssertionError("Archive signature missed");
        for(byte[] bytes:new byte[][]{{},{0x50},{0x25,0x50,0x44,0x46},{(byte)0x89,0x50,0x4e,0x47}})
            if(DownloadSecurity.contentRisk(bytes)!=0)throw new AssertionError("Unexpected content classification");
        try{
            byte[] bytes=DownloadSecurity.readPrefix(new java.io.ByteArrayInputStream(new byte[]{0x4d,0x5a}));
            if(bytes.length!=2||DownloadSecurity.contentRisk(bytes)!=2)throw new AssertionError("Short input prefix");
            if(DownloadSecurity.readPrefix(new java.io.ByteArrayInputStream(new byte[80])).length!=16)throw new AssertionError("Unbounded prefix");
        }catch(java.io.IOException e){throw new AssertionError(e);}
        if(DownloadSecurity.checkedRedirectTarget(base,"/report.pdf",0,0)==null)throw new AssertionError("Benign redirect rejected");
        if(DownloadSecurity.checkedRedirectTarget(base,"/archive.zip",0,0)!=null)throw new AssertionError("Unapproved archive redirect");
        if(DownloadSecurity.checkedRedirectTarget(base,"/app.apk",0,1)!=null)throw new AssertionError("Unapproved executable redirect");
        if(DownloadSecurity.checkedRedirectTarget(base,"/app%252eapk",0,1)!=null)throw new AssertionError("Encoded executable redirect");
        if(DownloadSecurity.checkedRedirectTarget(base,"https://cdn.example.test/app.apk",4,2)==null)throw new AssertionError("Approved HTTPS redirect rejected");
        if(DownloadSecurity.checkedRedirectTarget(base,"http://cdn.example.test/app.apk",0,2)!=null)throw new AssertionError("HTTP downgrade");
        if(DownloadSecurity.checkedRedirectTarget(base,"/app.apk",5,2)!=null)throw new AssertionError("Too many redirects");
        if(DownloadSecurity.checkedRedirectTarget(base,"/report.pdf",0,3)!=null)throw new AssertionError("Invalid approval");
        System.out.println("Download security tests passed");
    }
}
