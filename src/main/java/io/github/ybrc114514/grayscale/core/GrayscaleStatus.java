package io.github.ybrc114514.grayscale.core;

/**
 * Result of the decision whether the site should currently be rendered in grayscale.
 *
 * @param active whether grayscale must be applied
 * @param code machine readable reason, e.g. {@code manual}, {@code schedule:national-day}
 * @param label human readable reason shown in the page meta tag and logs
 */
public record GrayscaleStatus(boolean active, String code, String label) {

    public static GrayscaleStatus inactive(String code) {
        return new GrayscaleStatus(false, code, "");
    }

    public static GrayscaleStatus active(String code, String label) {
        return new GrayscaleStatus(true, code, label);
    }
}
