package com.avrora.mobile;

import java.util.ArrayList;
import java.util.Arrays;

public final class QuickAccessDataTest {
    private static void equal(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) throw new AssertionError(label + ": expected=" + expected + ", actual=" + actual);
    }

    public static void main(String[] args) {
        equal(Arrays.asList("https://yandex.ru", "https://www.google.com", "https://www.wikipedia.org"),
              QuickAccessData.read(null, false), "first-install defaults");
        equal(new ArrayList<String>(), QuickAccessData.read("", true), "empty saved list remains empty");

        String stored = "https://www.wildberries.ru/\\nhttps://www.ozon.ru/\\nhttps://vk.com/";
        ArrayList<String> links = QuickAccessData.read(stored, true);
        equal(Arrays.asList("https://www.wildberries.ru/", "https://www.ozon.ru/", "https://vk.com/"),
              links, "saved links and order");
        equal(stored, QuickAccessData.write(links), "storage roundtrip");

        ArrayList<String> deduped = QuickAccessData.read(" https://a.example/ \\n\\nhttps://a.example/\\nhttps://b.example/", true);
        equal(Arrays.asList("https://a.example/", "https://b.example/"), deduped, "blank lines and duplicates");

        StringBuilder overflow = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            if (i > 0) overflow.append('\\n');
            overflow.append("https://site").append(i).append(".example/");
        }
        equal(QuickAccessData.MAX, QuickAccessData.read(overflow.toString(), true).size(), "maximum links");
        System.out.println("Quick-access data codec tests passed");
    }
}
