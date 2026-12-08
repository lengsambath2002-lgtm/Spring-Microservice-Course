package com.lsb.portal.notification.service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// "{employee}: {type} request" + values → "Alice Smith: leave request". Unknown or empty placeholders
// become "", then leftover punctuation and spaces are tidied ("Approved. " → "Approved.").
//
// Placeholders: {employee} {type} {summary} {level} {approver} {decision} {actor} {note}
//               {title} {body} {author} (announcements)
public final class Templates {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z]+)}");

    private Templates() {
    }

    public static String render(String template, Map<String, String> values) {
        if (template == null) {
            return "";
        }
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String v = values.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(v == null ? "" : v));
        }
        m.appendTail(out);
        return out.toString()
                .replaceAll("\\s+", " ")
                .replaceAll("\\s+([.,:;!?])", "$1")
                .replaceAll("([.,:;—-])\\s*$", "$1")
                .replaceAll("^[\\s.,:;—-]+", "")
                .replaceAll("[\\s—-]+$", "")
                .replaceAll("\\.\\.$", ".")
                .trim();
    }

    public static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
