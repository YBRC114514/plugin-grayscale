package io.github.ybrc114514.grayscale.core;

import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import io.github.ybrc114514.grayscale.config.MemorialPreset;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Pure decision function: given the settings and a moment, decide whether the site must be
 * grayscale. Keeping this side-effect free makes the priority order easy to test.
 *
 * <p>Priority: master switch, manual switch, scheduled windows, memorial days.
 */
public final class GrayscaleEvaluator {

    private GrayscaleEvaluator() {
    }

    public static ZoneId zoneOf(GrayscaleSettings settings) {
        var timezone = settings.getGeneral().timezone;
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.of("Asia/Shanghai");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception e) {
            return ZoneId.of("Asia/Shanghai");
        }
    }

    public static GrayscaleStatus evaluate(GrayscaleSettings settings, ZonedDateTime now) {
        if (settings == null) {
            return GrayscaleStatus.inactive("no-settings");
        }
        if (!settings.getGeneral().enabled) {
            return GrayscaleStatus.inactive("disabled");
        }

        var manual = settings.getManual();
        if (manual.forceOn) {
            var deadline = ScheduleMatcher.parseAbsolute(manual.forceUntil);
            var expired = deadline.map(until -> now.toLocalDateTime().isAfter(until)).orElse(false);
            if (!expired) {
                return GrayscaleStatus.active("manual", "手动开启");
            }
        }

        for (var window : settings.getSchedule().windows) {
            if (ScheduleMatcher.matches(window, now)) {
                var name = window.name == null || window.name.isBlank() ? "定时日程" : window.name.trim();
                return GrayscaleStatus.active("schedule", name);
            }
        }

        for (var presetId : settings.getMemorial().presets) {
            var preset = MemorialPreset.find(presetId);
            if (preset == null) {
                continue;
            }
            if (ScheduleMatcher.matchesDay(preset.month(), preset.day(), null, null, now)) {
                return GrayscaleStatus.active("memorial", preset.name());
            }
        }

        for (var custom : settings.getMemorial().custom) {
            if (ScheduleMatcher.matches(custom, now)) {
                var name = custom.name == null || custom.name.isBlank() ? "自定义纪念日" : custom.name.trim();
                return GrayscaleStatus.active("memorial", name);
            }
        }

        return GrayscaleStatus.inactive("idle");
    }
}
