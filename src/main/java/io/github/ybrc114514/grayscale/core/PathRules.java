package io.github.ybrc114514.grayscale.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Path rules with a small glob dialect: {@code *} matches within one path segment, {@code **}
 * matches anything, {@code ?} matches a single character. Empty lines and lines starting with
 * {@code #} are ignored.
 */
public final class PathRules {

    private static final int MAX_RULES = 100;
    private static final int MAX_RULE_LENGTH = 300;

    private PathRules() {
    }

    /**
     * @param pattern              anchored pattern of the rule, also used by the browser script
     * @param withoutTrailingSlash  anchored pattern without a trailing slash, so {@code /friends/}
     *                              also matches {@code /friends}
     */
    public record Rule(String source, Pattern pattern, Pattern withoutTrailingSlash) {

        public boolean matches(String path) {
            if (path == null) {
                return false;
            }
            if (matchesExact(path)) {
                return true;
            }
            return path.length() > 1 && path.endsWith("/") && matchesExact(
                path.substring(0, path.length() - 1));
        }

        private boolean matchesExact(String path) {
            if (pattern.matcher(path).matches()) {
                return true;
            }
            return withoutTrailingSlash != null && withoutTrailingSlash.matcher(path).matches();
        }
    }

    public static List<Rule> parse(String raw) {
        var rules = new ArrayList<Rule>();
        if (raw == null || raw.isBlank()) {
            return rules;
        }
        for (var line : raw.split("\\R")) {
            if (rules.size() >= MAX_RULES) {
                break;
            }
            var value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            if (value.length() > MAX_RULE_LENGTH) {
                continue;
            }
            var normalized = normalize(value);
            var pattern = compile(normalized);
            if (pattern == null) {
                continue;
            }
            Pattern fallback = null;
            if (normalized.length() > 1 && normalized.endsWith("/")) {
                fallback = compile(normalized.substring(0, normalized.length() - 1));
            }
            rules.add(new Rule(normalized, pattern, fallback));
        }
        return rules;
    }

    public static boolean anyMatches(List<Rule> rules, String path) {
        if (rules == null || rules.isEmpty()) {
            return false;
        }
        return rules.stream().anyMatch(rule -> rule.matches(path));
    }

    /**
     * Converts the rules into anchored regular expression sources, so the browser side script can
     * reuse exactly the same semantics.
     */
    public static List<String> toRegexList(String raw) {
        return parse(raw).stream().map(rule -> {
            if (rule.withoutTrailingSlash() == null) {
                return rule.pattern().pattern();
            }
            return "(?:" + rule.pattern().pattern() + "|" + rule.withoutTrailingSlash().pattern()
                + ")";
        }).toList();
    }

    private static String normalize(String value) {
        return value.startsWith("/") ? value : "/" + value;
    }

    static Pattern compile(String glob) {
        var body = toRegexBody(glob);
        try {
            return Pattern.compile("^(?:" + body + ")$");
        } catch (PatternSyntaxException e) {
            return null;
        }
    }

    static String toRegexBody(String glob) {
        var regex = new StringBuilder();
        for (var i = 0; i < glob.length(); i++) {
            var c = glob.charAt(i);
            switch (c) {
                case '*' -> {
                    if (i + 1 < glob.length() && glob.charAt(i + 1) == '*') {
                        regex.append(".*");
                        i++;
                    } else {
                        regex.append("[^/]*");
                    }
                }
                case '?' -> regex.append("[^/]");
                default -> {
                    if ("\\.[]{}()+-^$|".indexOf(c) >= 0) {
                        regex.append('\\');
                    }
                    regex.append(c);
                }
            }
        }
        return regex.toString();
    }
}
