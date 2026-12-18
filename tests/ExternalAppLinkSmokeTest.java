package com.avrora.mobile;

public final class ExternalAppLinkSmokeTest {
    static void check(String raw,String label,String fallback){
        ExternalAppLink link=ExternalAppLink.parse(raw);
        if(link==null||!label.equals(link.label)||!fallback.equals(link.webUrl))throw new AssertionError(raw);
    }
    public static void main(String[] args){
        check("tg://resolve?domain=durov","Telegram","https://t.me/durov");
        check("https://t.me/durov","Telegram","https://t.me/durov");
        check("whatsapp://send?phone=12025550123","WhatsApp","https://wa.me/12025550123");
        check("https://wa.me/12025550123","WhatsApp","https://wa.me/12025550123");
        check("https://youtu.be/dQw4w9WgXcQ","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        check("https://www.youtube.com/watch?v=dQw4w9WgXcQ","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        check("rustore://apps.rustore.ru/app/com.example.app","RuStore","https://www.rustore.ru/catalog/app/com.example.app");
        check("https://www.rustore.ru/catalog/app/com.example.app","RuStore","https://www.rustore.ru/catalog/app/com.example.app");
        check("https://www.youtube.com/shorts/dQw4w9WgXcQ","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        check("https://www.youtube.com/live/dQw4w9WgXcQ?si=ABC_123","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        check("https://youtu.be/dQw4w9WgXcQ?si=abc","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        check("https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc","YouTube","https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        for(String raw:new String[]{"https://youtu.be/dQw4w9WgXcQ?si=abc&redirect=evil","https://www.youtube.com/shorts/invalid","https://www.youtube.com/watch?v=dQw4w9WgXcQ&v=AAAAAAAAAAA","https://www.youtube.com.evil.test/shorts/dQw4w9WgXcQ",null,"file:///tmp/test","content://test/path","javascript:alert(1)","https://t.me.evil.test/durov","https://t.me@evil.test/durov","https://t.me:443/durov","tg://proxy?server=test","tg://resolve?domain=durov&start=test","whatsapp://send?phone=12025550123&text=hello","https://www.youtube.com/watch?v=bad","rustore://profile/paymenthistory","intent://anything#Intent;end"}){
            if(ExternalAppLink.parse(raw)!=null)throw new AssertionError("Unexpected match: "+raw);
        }
        for(String raw:new String[]{"market://details?id=com.happproxy","https://play.google.com/store/apps/details?id=com.happproxy&hl=ru","market://details?id=com.happproxy&referrer=utm_source%3Dsite"}){
            if(!"com.happproxy".equals(ExternalAppLink.playAppId(raw)))throw new AssertionError("Rejected Play link: "+raw);
        }
        for(String raw:new String[]{null,"market://details?id=com.a&id=com.b","market://details?id=com.a&%69d=com.b","market://details?id=com%2Ea","market://details?id=com.a#fragment","market://details:80?id=com.a","market://details@evil.test?id=com.a","market:details?id=com.a","https://play.google.com.evil.test/store/apps/details?id=com.a","https://play.google.com:443/store/apps/details?id=com.a","https://play.google.com/store/apps/details?%69d=com.a","market://details?id=com.a&hl=ru&hl=en","market://details?id=com.a&","market://details?id=com.a\\x"}){
            if(ExternalAppLink.playAppId(raw)!=null)throw new AssertionError("Unexpected Play match: "+raw);
        }
        for(String raw:new String[]{"https://play.google.com.evil.test/store/apps/details?id=com.app","https://accounts.google.com.evil.test/","https://t.me@evil.test/","https://youtube.com.evil.test/","https://www.rustore.ru.evil.test/","https://wa.me.evil.test/","https://%74.me.evil.test/","https://T.ME.EVIL.TEST/"}){
            if(!ExternalAppLink.suspiciousDestination(raw))throw new AssertionError("Deceptive host missed: "+raw);
        }
        for(String raw:new String[]{null,"https://play.google.com/store/apps/details?id=com.app","https://www.youtube.com/watch?v=dQw4w9WgXcQ","https://t.me/durov","https://example.org/?next=https://t.me/durov","https://notyoutube.com/","https://support.google.com/","https://пример.рф/","https://google.com./"}){
            if(ExternalAppLink.suspiciousDestination(raw))throw new AssertionError("False impersonation match: "+raw);
        }
        for(boolean gesture:new boolean[]{false,true})for(boolean popup:new boolean[]{false,true})for(boolean redirect:new boolean[]{false,true}){
            if(ExternalAppLink.directUserAction(gesture,popup,redirect)!=(!redirect&&(gesture||popup)))throw new AssertionError("Redirect gesture policy");
        }
        for(String host:new String[]{"gооgle.com","yоutube.com","teӏegram.org","whаtsapp.com","rustоre.ru","t.mе","wа.me","gооgle.com.evil.test"}){
            String ascii=java.net.IDN.toASCII(host);
            if(!ExternalAppLink.suspiciousDestination("https://"+host+"/"))throw new AssertionError("Unicode lookalike missed: "+host);
            if(!ExternalAppLink.suspiciousDestination("https://"+ascii+"/"))throw new AssertionError("Punycode lookalike missed: "+ascii);
            if(!ascii.equals(ExternalAppLink.warningHost("https://"+ascii+"/?secret=123")))throw new AssertionError("Unsafe display host");
        }
        for(String host:new String[]{"пример.рф","bücher.de","ελλάδα.gr","google.com","youtube.com","notyoutube.com"}){
            if(ExternalAppLink.suspiciousDestination("https://"+host+"/"))throw new AssertionError("Unexpected block: "+host);
        }
        if(!"evil.test".equals(ExternalAppLink.warningHost("https://secret@evil.test/path?token=123")))throw new AssertionError("Credentials leaked into display host");
        if(!"".equals(ExternalAppLink.warningHost("not a URL")))throw new AssertionError("Invalid warning host");
        System.out.println("External application link smoke tests passed");
    }
}
