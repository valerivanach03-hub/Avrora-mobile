package com.avrora.mobile;
public class ShieldSmokeTest {
    static void expect(boolean actual,boolean expected,String name){if(actual!=expected)throw new AssertionError(name);}
    public static void main(String[] args){
        expect(ShieldRules.blocked("doubleclick.net"),true,"ad domain");
        expect(ShieldRules.blocked("sub.doubleclick.net"),true,"ad subdomain");
        expect(ShieldRules.blocked("WWW.DOUBLECLICK.NET."),true,"case and trailing dot");
        expect(ShieldRules.blocked("doubleclick.net.example.org"),false,"suffix boundary");
        expect(ShieldRules.blocked("exampledoubleclick.net"),false,"prefix boundary");
        expect(ShieldRules.blocked("yandex.ru"),false,"normal search host");
        expect(ShieldRules.blocked("accounts.google.com"),false,"login host");
        expect(ShieldRules.blocked("bat.bing.com"),true,"tracker");
        expect(ShieldRules.blocked(null),false,"null");
        expect(BrowserSecurity.validHttps("https://example.org/a?b=c"),true,"valid HTTPS");
        expect(BrowserSecurity.validHttps("https://пример.рф/"),true,"internationalized domain");
        expect(BrowserSecurity.validHttps("https://[::1]:443/"),true,"IPv6");
        expect(BrowserSecurity.validHttps("http://example.org"),false,"cleartext");
        expect(BrowserSecurity.validHttps("https://example.org@evil.org"),false,"userinfo");
        expect(BrowserSecurity.validHttps("https://example.org\\@evil.org"),false,"backslash");
        expect(BrowserSecurity.validHttps("https://%65xample.org"),false,"encoded authority");
        expect(BrowserSecurity.validHttps("https://example.org:99999"),false,"port");
        expect(BrowserSecurity.validHttps("https://example.org:"),false,"empty port");
        expect(BrowserSecurity.validHttps("javascript:alert(1)"),false,"script scheme");
        expect(BrowserSecurity.validHttps("file:///data/local"),false,"local file");
        expect(BrowserSecurity.validHttps("https:///path"),false,"missing host");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads/system/context.js"),true,"YAN loader");
        expect(ShieldRules.blockedRequest("yandex.ru","/ads/adfox/1092/getBulk/v2"),true,"adfox request");
        expect(ShieldRules.blockedRequest("yastatic.net","/pcode/adfox/loader.js"),true,"adfox loader");
        expect(ShieldRules.blockedRequest("yastatic.net","/partner-code-bundles/test.js"),true,"partner bundles");
        expect(ShieldRules.blockedRequest("sub.yandexadexchange.net","/"),true,"ad exchange");
        expect(ShieldRules.blockedRequest("yandex.ru","/search/"),false,"search allowed");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/home/fonts/font.woff2"),false,"ordinary CDN allowed");
        expect(ShieldRules.blockedRequest("yandex.ru.example.org","/ads/system/context.js"),false,"domain boundary");
        expect(ShieldRules.blockedRequest("zaycev.net","/music/"),false,"site content allowed");
        expect(ShieldRules.blockedRequest("adserver.adriver.ru","/cgi-bin/erle.cgi"),true,"AdRiver");
        expect(ShieldRules.blockedRequest("ads.vk.com","/"),true,"VK ads");
        expect(ShieldRules.blockedRequest("vk.com","/feed"),false,"VK normal content");
        expect(ShieldRules.blockedRequest("yastatic.net","/s3/ads/file.js"),true,"ad CDN path");
        expect(ShieldRules.mailArticleHost("auto.mail.ru"),true,"Auto Mail targeted ads");
        expect(ShieldRules.mailArticleHost("lady.mail.ru"),true,"Lady Mail targeted ads");
        expect(ShieldRules.mailArticleHost("auto.mail.ru.example.org"),false,"target boundary");
        expect(ShieldRules.mailArticleHost("e.mail.ru"),false,"webmail excluded");
        expect(ShieldRules.blockedRequest("auto.mail.ru","/article/123"),false,"article allowed");
        expect(ShieldRules.blockedRequest("an.yandex.net","/"),true,"YAN network");
        expect(ShieldRules.blockedRequest("yabs.yandex.com","/"),true,"Yandex ad server");
        expect(ShieldRules.blockedRequest("yandex.net","/ads/system/context.js"),true,"YAN alternate domain");
        expect(ShieldRules.blockedRequest("yandex.net","/images/logo.png"),false,"regular image");
        expect(BackNavigation.previous(java.util.Arrays.asList("https://yandex.ru/search/?text=music","about:blank","https://zaycev.net/"),2,"https://zaycev.net/")==0,true,"back skips blank");
        expect(BackNavigation.previous(java.util.Arrays.asList("about:blank","https://zaycev.net/"),1,"https://zaycev.net/")==-1,true,"no prior page");
        expect(BackNavigation.previous(java.util.Arrays.asList("https://example.org/","https://zaycev.net/","https://zaycev.net/"),2,"https://zaycev.net/")==0,true,"skip duplicate");
        java.util.ArrayList<String> retained=new java.util.ArrayList<>(java.util.Arrays.asList("https://yandex.ru/search/?text=music","https://zaycev.net/"));
        expect("https://yandex.ru/search/?text=music".equals(BackNavigation.popPrevious(retained,"https://zaycev.net/")),true,"retained back");
        expect(retained.isEmpty(),true,"retained consumed");
        System.out.println("Shield rule and URL smoke tests passed");
    }
}
