package io.github.ybrc114514.grayscale.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PathRulesTest {

    private static final ZonedDateTime NOW =
        ZonedDateTime.of(2026, 12, 13, 10, 30, 0, 0, ZoneId.of("Asia/Shanghai"));
    private static final GrayscaleStatus STATUS =
        GrayscaleStatus.active("memorial", "南京大屠杀死难者国家公祭日");

    @Test
    @DisplayName("Exact, single segment and multi segment wildcards")
    void matchesWildcards() {
        var rules = PathRules.parse("""
            /about
            /moments/*
            /gallery/**
            """);

        assertTrue(PathRules.anyMatches(rules, "/about"));
        assertFalse(PathRules.anyMatches(rules, "/about/team"));
        assertTrue(PathRules.anyMatches(rules, "/moments/2026"));
        assertFalse(PathRules.anyMatches(rules, "/moments/2026/12"));
        assertTrue(PathRules.anyMatches(rules, "/gallery/2026/12/31"));
        assertFalse(PathRules.anyMatches(rules, "/other"));
    }

    @Test
    @DisplayName("Leading slash is added and blank lines are ignored")
    void normalizesInput() {
        var rules = PathRules.parse("""

            about

            # comment
            /friends/
            """);
        assertEquals(2, rules.size());
        assertTrue(PathRules.anyMatches(rules, "/about"));
        assertTrue(PathRules.anyMatches(rules, "/friends"));
        assertTrue(PathRules.anyMatches(rules, "/friends/"));
    }

    @Test
    @DisplayName("Rules are exported as anchored regexes for the browser script")
    void exportsRegex() {
        List<String> regexes = PathRules.toRegexList("/moments/**");
        assertEquals(1, regexes.size());
        assertTrue(java.util.regex.Pattern.compile(regexes.get(0)).matcher("/moments/a/b").matches());
        assertFalse(java.util.regex.Pattern.compile(regexes.get(0)).matcher("/other").matches());
    }

    @Test
    @DisplayName("No rules means no exclusions")
    void emptyRules() {
        assertTrue(PathRules.parse(null).isEmpty());
        assertTrue(PathRules.parse("  ").isEmpty());
        assertFalse(PathRules.anyMatches(PathRules.parse(""), "/about"));
    }

    @Test
    @DisplayName("CSS selectors keep clean lines only")
    void sanitizesSelectors() {
        var settings = new GrayscaleSettings();
        settings.getExclusion().keepSelectors = """
            .site-logo img
            .avatar

            img[src*="logo"]
            .bad{color:red}
            </style><script>alert(1)</script>
            """;
        var selectors = GrayscaleRenderer.keepSelectors(settings);
        assertEquals(3, selectors.size());
        assertTrue(selectors.contains(".site-logo img"));
        assertTrue(selectors.contains("img[src*=\"logo\"]"));
    }

    @Test
    @DisplayName("CSS uses the overlay strategy with the configured strength")
    void buildsOverlayCss() {
        var settings = new GrayscaleSettings();
        settings.getGeneral().renderMode = "auto";
        settings.getGeneral().strength = 80;
        settings.getExclusion().keepSelectors = ".site-logo img";

        var css = GrayscaleRenderer.buildCss(settings);
        assertTrue(css.contains("html::after"));
        assertTrue(css.contains("backdrop-filter:grayscale(80%)"));
        assertTrue(css.contains("@supports not"));
        assertTrue(css.contains(".site-logo img{position:relative!important"));
    }

    @Test
    @DisplayName("Filter mode applies the classic html filter and skips keep selectors")
    void buildsFilterCss() {
        var settings = new GrayscaleSettings();
        settings.getGeneral().renderMode = "filter";
        settings.getExclusion().keepSelectors = ".site-logo img";

        var css = GrayscaleRenderer.buildCss(settings);
        assertTrue(css.startsWith("html{filter:grayscale(100%)"));
        assertFalse(css.contains(".site-logo img"));
    }

    @Test
    @DisplayName("Precise keep mode moves the lift into the script and out of the stylesheet")
    void preciseKeepMode() {
        var settings = new GrayscaleSettings();
        settings.getGeneral().renderMode = "auto";
        settings.getExclusion().keepSelectors = ".brand-mark";
        settings.getExclusion().keepMode = "precise";

        var css = GrayscaleRenderer.buildCss(settings);
        assertTrue(css.contains("html::after"));
        assertFalse(css.contains(".brand-mark"));

        var script = GrayscaleRenderer.buildScript(settings, STATUS, NOW);
        assertTrue(script.contains("\"keep\":[\".brand-mark\"]"));
        assertTrue(script.contains("cloneNode"));
    }

    @Test
    @DisplayName("Script carries the path rules as anchored regexes")
    void scriptCarriesPathRules() {
        var settings = new GrayscaleSettings();
        settings.getExclusion().paths = "/about";
        var script = GrayscaleRenderer.buildScript(settings, STATUS, NOW);
        assertTrue(script.contains("^(?:/about)$"));
        assertTrue(script.contains("halo_grayscale_off"));
    }

    @Test
    @DisplayName("The injected script escapes the closing script sequence")
    void escapesScript() {
        var settings = new GrayscaleSettings();
        settings.getBadge().enabled = true;
        settings.getBadge().text = "</script><img src=x onerror=alert(1)>";
        var script = GrayscaleRenderer.buildScript(settings, STATUS, NOW);
        assertFalse(script.contains("</script>"));
        assertTrue(script.contains("\\u003c/script"));
    }
}
