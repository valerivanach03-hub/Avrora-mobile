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
        for(boolean gesture:new boolean[]{false,true})for(boolean popup:new boolean[]{false,true})for(boolean redirect:new boolean[]{false,true})for(boolean entered:new boolean[]{false,true}){
            boolean expected=!redirect&&gesture&&(entered||!popup);
            if(ExternalAppLink.directPlayAction(gesture,popup,redirect,entered)!=expected)throw new AssertionError("Direct Google Play policy");
        }
        for(String host:new String[]{"gооgle.com","yоutube.com","tеlegram.org","whаtsapp.com","rustоre.ru","t.mе","wа.me","gооgle.com.evil.test"}){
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
        for(String raw:new String[]{"https://example.org/?next=https://t.me.evil.test/","https://example.org/?redirect=https%3A%2F%2Ft.me.evil.test%2F","https://example.org/?target=https%253A%252F%252Ft.me.evil.test%252F","https://example.org/?destination=%2F%2Ft.me.evil.test%2F"}){
            if(!"t.me.evil.test".equals(ExternalAppLink.suspiciousNestedHost(raw)))throw new AssertionError("Nested deceptive destination missed: "+raw);
        }
        for(String raw:new String[]{null,"https://example.org/?next=https://t.me/durov","https://example.org/?q=https://t.me.evil.test/","https://example.org/?redirect=/account","https://example.org/?redirect=https%3A%2F%2Fexample.net%2F","https://example.org/?next=hello%20world"}){
            if(ExternalAppLink.suspiciousNestedHost(raw)!=null)throw new AssertionError("Unexpected nested block: "+raw);
        }
        ExternalAppLink.RedirectBudget budget=new ExternalAppLink.RedirectBudget();
        for(int i=0;i<12;i++)if(budget.blocked(true,false,1000L+i))throw new AssertionError("Premature redirect block");
        if(!budget.blocked(true,false,1020L))throw new AssertionError("Redirect budget exceeded");
        if(budget.blocked(true,false,12000L))throw new AssertionError("Expired budget did not reset");
        if(budget.blocked(false,true,12001L))throw new AssertionError("User gesture blocked");
        for(int i=0;i<12;i++)if(budget.blocked(true,false,12002L+i))throw new AssertionError("Gesture did not reset budget");
        budget.reset();
        if(budget.blocked(true,false,12100L))throw new AssertionError("Explicit reset failed");
        String store="intent://details?id=com.example.app#Intent;scheme=market;package=com.android.vending;end";
        ExternalAppLink.IntentTarget storeTarget=ExternalAppLink.intentTarget(store);
        if(storeTarget==null||!"market://details?id=com.example.app".equals(storeTarget.data)||!"com.android.vending".equals(storeTarget.packageName))throw new AssertionError("Valid store intent rejected");
        String telegram="intent://resolve?domain=durov#Intent;scheme=tg;package=org.telegram.messenger;action=android.intent.action.VIEW;category=android.intent.category.BROWSABLE;S.browser_fallback_url=https%3A%2F%2Fexample.test;end";
        ExternalAppLink.IntentTarget telegramTarget=ExternalAppLink.intentTarget(telegram);
        if(telegramTarget==null||!"tg://resolve?domain=durov".equals(telegramTarget.data))throw new AssertionError("Valid Telegram intent rejected");
        for(String raw:new String[]{null,store.replace(";end",";component=com.android.vending/.Activity;end"),store.replace(";end",";launchFlags=0x10000000;end"),store.replace(";end",";SEL;end"),store.replace(";end",";S.extra=value;end"),store.replace(";end",";scheme=market;end"),store.replace(";end",";package=com.android.vending;end"),store.replace("scheme=market","scheme=file"),store.replace("com.android.vending","com.whatsapp"),store.replace(";end",";action=android.intent.action.SEND;end"),store.replace(";end",";category=android.intent.category.DEFAULT;end"),store.replace(";end",";end;extra"),store.replace("id=com.example.app","id=com.example.app&id=com.other.app"),store.replace("scheme=market","scheme=%6darket")}){
            if(ExternalAppLink.intentTarget(raw)!=null)throw new AssertionError("Rejected intent accepted: "+raw);
        }
        for(String raw:new String[]{"javascript:alert(1)","file:///tmp/example","content://example/path","data:text/plain,hello","intent://anything","custom:example","MARKET://details?id=com.example.app"}){
            if(!ExternalAppLink.externalScheme(raw))throw new AssertionError("External scheme missed: "+raw);
        }
        for(String raw:new String[]{"https://example.test","http://example.test","example.test:443/path","search words","обычный поиск"}){
            if(ExternalAppLink.externalScheme(raw))throw new AssertionError("Normal input classified as external: "+raw);
        }
        System.out.println("External application link smoke tests passed");
    }
}
