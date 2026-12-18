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
        System.out.println("Download security tests passed");
    }
}
