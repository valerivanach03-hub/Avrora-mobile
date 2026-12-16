package com.avrora.mobile;

import java.util.ArrayList;
import java.util.List;

/** SharedPreferences codec for the browser's home-screen quick links. */
final class QuickAccessData {
    static final int MAX = 16;
    private static final String[] DEFAULTS = {
        "https://yandex.ru",
        "https://www.google.com",
        "https://www.wikipedia.org"
    };

    private QuickAccessData() {}

    static ArrayList<String> read(String raw, boolean stored) {
        ArrayList<String> links = new ArrayList<>();
        if (!stored) {
            for (String value : DEFAULTS) links.add(value);
            return links;
        }
        if (raw == null || raw.isEmpty()) return links;
        for (String line : raw.split("\\n")) {
            String value = line.trim();
            if (value.isEmpty() || links.contains(value)) continue;
            if (links.size() == MAX) break;
            links.add(value);
        }
        return links;
    }

    static String write(List<String> links) {
        StringBuilder out = new StringBuilder();
        for (String link : links) {
            if (link == null || link.trim().isEmpty()) continue;
            if (out.length() > 0) out.append('\\n');
            out.append(link.trim());
        }
        return out.toString();
    }
}
