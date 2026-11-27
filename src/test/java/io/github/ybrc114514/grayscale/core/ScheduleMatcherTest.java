package io.github.ybrc114514.grayscale.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import io.github.ybrc114514.grayscale.config.GrayscaleSettings.TimeWindow;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScheduleMatcherTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private static ZonedDateTime at(int month, int day, int hour, int minute) {
        return ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, ZONE);
    }

    @Test
    @DisplayName("Parses the documented moment formats")
    void parseMomentFormats() {
        var full = ScheduleMatcher.parseMoment("2026-12-13 00:00");
        assertTrue(full.isPresent());
        assertEquals(2026, full.get().date().getYear());
        assertEquals(12, full.get().date().getMonthValue());
        assertEquals(13, full.get().date().getDayOfMonth());
        assertTrue(full.get().hasYear());

        var withSlash = ScheduleMatcher.parseMoment("2026/05/12 08:30");
        assertTrue(withSlash.isPresent());
        assertEquals(8, withSlash.get().time().getHour());

        var withoutYear = ScheduleMatcher.parseMoment("12-13");
        assertTrue(withoutYear.isPresent());
        assertFalse(withoutYear.get().hasYear());
        assertEquals(0, withoutYear.get().time().getHour());

        var iso = ScheduleMatcher.parseMoment("2026-12-13T00:00");
        assertTrue(iso.isPresent());

        assertTrue(ScheduleMatcher.parseMoment("").isEmpty());
        assertTrue(ScheduleMatcher.parseMoment("2026-13-40").isEmpty());
        assertTrue(ScheduleMatcher.parseMoment("13").isEmpty());
        assertTrue(ScheduleMatcher.parseMoment("2026-12-13 25:00").isEmpty());
    }

    @Test
    @DisplayName("Matches an absolute window")
    void matchesAbsoluteWindow() {
        var window = new TimeWindow();
        window.start = "2026-12-13 00:00";
        window.end = "2026-12-13 23:59";

        assertTrue(ScheduleMatcher.matches(window, at(12, 13, 0, 0)));
        assertTrue(ScheduleMatcher.matches(window, at(12, 13, 12, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 14, 0, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 12, 23, 59)));
    }

    @Test
    @DisplayName("A window without year repeats every year")
    void matchesYearlyWindowFromMissingYear() {
        var window = new TimeWindow();
        window.start = "12-13 08:00";
        window.end = "12-13 10:00";

        assertTrue(ScheduleMatcher.matches(window, at(12, 13, 9, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 13, 11, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 14, 9, 0)));
    }

    @Test
    @DisplayName("Yearly flag repeats even when the year is written")
    void matchesYearlyWindowWithFlag() {
        var window = new TimeWindow();
        window.start = "2026-12-13 00:00";
        window.end = "2026-12-13 23:59";
        window.yearly = true;

        assertTrue(ScheduleMatcher.matches(window, at(12, 13, 15, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 14, 15, 0)));
    }

    @Test
    @DisplayName("A window crossing the new year stays open")
    void matchesWindowCrossingYear() {
        var window = new TimeWindow();
        window.start = "12-31 22:00";
        window.end = "01-01 02:00";

        assertTrue(ScheduleMatcher.matches(window, at(12, 31, 23, 0)));
        assertTrue(ScheduleMatcher.matches(window, at(1, 1, 1, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(1, 1, 3, 0)));
        assertFalse(ScheduleMatcher.matches(window, at(12, 30, 23, 0)));
    }

    @Test
    @DisplayName("A disabled window never matches")
    void disabledWindow() {
        var window = new TimeWindow();
        window.start = "2026-12-13 00:00";
        window.end = "2026-12-13 23:59";
        window.enabled = false;
        assertFalse(ScheduleMatcher.matches(window, at(12, 13, 12, 0)));
    }

    @Test
    @DisplayName("Memorial day matches the whole day by default")
    void matchesWholeDay() {
        assertTrue(ScheduleMatcher.matchesDay(12, 13, null, null, at(12, 13, 0, 1)));
        assertTrue(ScheduleMatcher.matchesDay(12, 13, null, null, at(12, 13, 23, 59)));
        assertFalse(ScheduleMatcher.matchesDay(12, 13, null, null, at(12, 14, 0, 1)));
    }

    @Test
    @DisplayName("Memorial day respects an optional time range")
    void matchesTimeRange() {
        var start = ScheduleMatcher.parseTime("08:00").orElseThrow();
        var end = ScheduleMatcher.parseTime("10:00").orElseThrow();
        assertTrue(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 12, 9, 0)));
        assertFalse(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 12, 11, 0)));
        assertFalse(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 13, 9, 0)));
    }

    @Test
    @DisplayName("Memorial day supports an overnight range")
    void matchesOvernightRange() {
        var start = ScheduleMatcher.parseTime("22:00").orElseThrow();
        var end = ScheduleMatcher.parseTime("02:00").orElseThrow();
        assertTrue(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 12, 23, 0)));
        assertTrue(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 13, 1, 0)));
        assertFalse(ScheduleMatcher.matchesDay(5, 12, start, end, at(5, 13, 3, 0)));
    }

    @Test
    @DisplayName("Evaluator priority: manual first, then schedule, then memorial")
    void evaluatorPriority() {
        var settings = new GrayscaleSettings();
        settings.getSchedule().windows = new java.util.ArrayList<>();

        var now = at(12, 13, 12, 0);
        var memorial = GrayscaleEvaluator.evaluate(settings, now);
        assertTrue(memorial.active());
        assertEquals("memorial", memorial.code());

        var window = new TimeWindow();
        window.name = "测试时段";
        window.start = "2026-12-13 00:00";
        window.end = "2026-12-13 23:59";
        settings.getSchedule().windows.add(window);
        var scheduled = GrayscaleEvaluator.evaluate(settings, now);
        assertEquals("schedule", scheduled.code());
        assertEquals("测试时段", scheduled.label());

        settings.getManual().forceOn = true;
        var manual = GrayscaleEvaluator.evaluate(settings, now);
        assertEquals("manual", manual.code());

        settings.getGeneral().enabled = false;
        var disabled = GrayscaleEvaluator.evaluate(settings, now);
        assertFalse(disabled.active());
        assertEquals("disabled", disabled.code());
    }

    @Test
    @DisplayName("An expired manual switch is ignored")
    void expiredManualSwitch() {
        var settings = new GrayscaleSettings();
        settings.getMemorial().presets = new java.util.ArrayList<>();
        settings.getManual().forceOn = true;
        settings.getManual().forceUntil = "2026-12-13 10:00";

        assertFalse(GrayscaleEvaluator.evaluate(settings, at(12, 13, 11, 0)).active());
        assertTrue(GrayscaleEvaluator.evaluate(settings, at(12, 13, 9, 0)).active());
    }

    @Test
    @DisplayName("Idle site is not gray")
    void idle() {
        var settings = new GrayscaleSettings();
        settings.getMemorial().presets = new java.util.ArrayList<>();
        assertFalse(GrayscaleEvaluator.evaluate(settings, at(3, 3, 3, 3)).active());
    }
}
