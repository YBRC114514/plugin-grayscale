package io.github.ybrc114514.grayscale.core;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the visitor facing hint with placeholders, so the site can say
 * "今天是国家公祭日，本站已开启默哀模式" instead of a fixed sentence.
 *
 * <p>Supported placeholders: {@code {name}} trigger name, {@code {type}} trigger type,
 * {@code {date}}, {@code {time}}, {@code {strength}}. Unknown placeholders are kept verbatim, which
 * makes a typo visible instead of silently producing an empty sentence.
 */
public final class BadgeText {

    public static final String DEFAULT_MEMORIAL = "今天是{name}，本站已开启默哀模式";
    public static final String DEFAULT_OTHER = "本站已开启默哀模式";

    public static final String TYPE_MANUAL = "手动开启";
    public static final String TYPE_SCHEDULE = "定时日程";
    public static final String TYPE_MEMORIAL = "公祭日";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9]*)}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd",
        Locale.ROOT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private BadgeText() {
    }

    /**
     * Human readable trigger type used by the {@code {type}} placeholder and the console.
     */
    public static String typeOf(String code) {
        if (code == null) {
            return "";
        }
        return switch (code) {
            case "manual" -> TYPE_MANUAL;
            case "schedule" -> TYPE_SCHEDULE;
            case "memorial" -> TYPE_MEMORIAL;
            default -> "";
        };
    }

    /**
     * @param template configured template, may be blank
     * @param values placeholder values
     * @param fallback used when the template is blank
     */
    public static String render(String template, Map<String, String> values, String fallback) {
        var text = template == null ? "" : template.trim();
        if (text.isEmpty()) {
            text = fallback == null ? "" : fallback;
        }
        if (text.isEmpty() || values == null || values.isEmpty()) {
            return text;
        }
        var matcher = PLACEHOLDER.matcher(text);
        var out = new StringBuilder(text.length() + 32);
        while (matcher.find()) {
            var value = values.get(matcher.group(1));
            matcher.appendReplacement(out,
                Matcher.quoteReplacement(value == null ? matcher.group(0) : value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    public static Map<String, String> values(String name, String type, ZonedDateTime now,
        int strength) {
        var values = new LinkedHashMap<String, String>();
        values.put("name", name == null ? "" : name.trim());
        values.put("type", type == null ? "" : type.trim());
        values.put("date", now == null ? "" : DATE.format(now));
        values.put("time", now == null ? "" : TIME.format(now));
        values.put("strength", String.valueOf(strength));
        return values;
    }
}
