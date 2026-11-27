package io.github.ybrc114514.grayscale.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BadgeTextTest {

    private static final ZonedDateTime NOW =
        ZonedDateTime.of(2026, 12, 13, 10, 30, 0, 0, ZoneId.of("Asia/Shanghai"));

    private static Map<String, String> values(String name, String type) {
        return BadgeText.values(name, type, NOW, 100);
    }

    @Test
    @DisplayName("Placeholders are replaced with the trigger name")
    void replacesName() {
        var text = BadgeText.render("今天是{name}，本站已开启默哀模式",
            values("南京大屠杀死难者国家公祭日", BadgeText.TYPE_MEMORIAL), "");
        assertEquals("今天是南京大屠杀死难者国家公祭日，本站已开启默哀模式", text);
    }

    @Test
    @DisplayName("Date, time, type and strength placeholders are resolved")
    void replacesAllSupportedPlaceholders() {
        var text = BadgeText.render("{date} {time} {type} {strength}", values("测试", "公祭日"), "");
        assertEquals("2026-12-13 10:30 公祭日 100", text);
    }

    @Test
    @DisplayName("Unknown placeholders stay visible instead of disappearing")
    void keepsUnknownPlaceholders() {
        var text = BadgeText.render("{name}{unknown}", values("纪念日", "公祭日"), "");
        assertEquals("纪念日{unknown}", text);
    }

    @Test
    @DisplayName("A blank template falls back to the default sentence")
    void blankTemplateUsesFallback() {
        assertEquals("fallback", BadgeText.render("  ", values("x", "y"), "fallback"));
        assertEquals(BadgeText.DEFAULT_OTHER, BadgeText.render(null, values("x", "y"),
            BadgeText.DEFAULT_OTHER));
    }

    @Test
    @DisplayName("Memorial days use the memorial template, other triggers the plain one")
    void picksTemplateByTriggerType() {
        var settings = new GrayscaleSettings();
        settings.getBadge().enabled = true;
        settings.getBadge().text = "今天是{name}，本站已开启默哀模式";
        settings.getBadge().otherText = "本站已开启默哀模式（{type}）";

        var memorial = GrayscaleStatus.active("memorial", "南京大屠杀死难者国家公祭日");
        assertEquals("今天是南京大屠杀死难者国家公祭日，本站已开启默哀模式",
            GrayscaleRenderer.badgeText(settings, memorial, NOW));

        var scheduled = GrayscaleStatus.active("schedule", "国庆默哀");
        assertEquals("本站已开启默哀模式（定时日程）",
            GrayscaleRenderer.badgeText(settings, scheduled, NOW));

        assertEquals("", GrayscaleRenderer.badgeText(settings, GrayscaleStatus.inactive("idle"),
            NOW));
    }

    @Test
    @DisplayName("The injected script carries the rendered sentence")
    void scriptContainsRenderedText() {
        var settings = new GrayscaleSettings();
        settings.getBadge().enabled = true;
        var status = GrayscaleStatus.active("memorial", "汶川大地震纪念日");
        var script = GrayscaleRenderer.buildScript(settings, status, NOW);
        assertTrue(script.contains("今天是汶川大地震纪念日，本站已开启默哀模式"));
        assertFalse(script.contains("{name}"));
    }

    @Test
    @DisplayName("The visitor switch is only advertised when enabled")
    void visitorSwitchIsOptional() {
        var settings = new GrayscaleSettings();
        settings.getVisitor().enabled = false;
        var status = GrayscaleStatus.active("manual", "手动开启");
        assertFalse(GrayscaleRenderer.buildScript(settings, status, NOW).contains("\"vis\":"));
        assertEquals("", GrayscaleRenderer.buildRestoreScript(settings));

        settings.getVisitor().enabled = true;
        settings.getVisitor().position = "top-right";
        var script = GrayscaleRenderer.buildScript(settings, status, NOW);
        assertTrue(script.contains("\"vis\":"));
        assertTrue(script.contains("top:16px"));
        assertTrue(GrayscaleRenderer.buildRestoreScript(settings).contains("halo-grayscale-restore"));
    }

    @Test
    @DisplayName("Hint and switch never share the same corner by default")
    void defaultCornersDoNotOverlap() {
        var settings = new GrayscaleSettings();
        assertEquals("right:16px;bottom:16px", GrayscaleRenderer.anchorOf(settings.getBadge().position));
        assertEquals("left:16px;bottom:16px", GrayscaleRenderer.anchorOf(settings.getVisitor().position));
    }
}
