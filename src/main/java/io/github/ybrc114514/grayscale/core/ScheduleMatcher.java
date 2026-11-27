package io.github.ybrc114514.grayscale.core;

import io.github.ybrc114514.grayscale.config.GrayscaleSettings.CustomMemorial;
import io.github.ybrc114514.grayscale.config.GrayscaleSettings.TimeWindow;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Parsing and matching of the configured moments.
 *
 * <p>Accepted formats are intentionally forgiving, because the values are typed by hand in the
 * console: {@code 2026-12-13 00:00}, {@code 2026-12-13}, {@code 12-13 08:00}, {@code 12-13},
 * {@code 2026/12/13 00:00} and the ISO variant with a {@code T} separator.
 */
public final class ScheduleMatcher {

    private static final int REFERENCE_YEAR = 2000; // leap year, accepts 02-29

    private ScheduleMatcher() {
    }

    public record Moment(LocalDate date, LocalTime time, boolean hasYear) {
    }

    public static Optional<Moment> parseMoment(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        var value = raw.trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        value = value.replace('T', ' ').replace('/', '-').replace('：', ':');

        String datePart = value;
        String timePart = "";
        var spaceIndex = value.indexOf(' ');
        if (spaceIndex > 0) {
            datePart = value.substring(0, spaceIndex).trim();
            timePart = value.substring(spaceIndex + 1).trim();
        }

        var dateTokens = datePart.split("-");
        int year;
        int month;
        int day;
        boolean hasYear;
        if (dateTokens.length == 3) {
            year = toInt(dateTokens[0], -1);
            month = toInt(dateTokens[1], -1);
            day = toInt(dateTokens[2], -1);
            hasYear = true;
        } else if (dateTokens.length == 2) {
            year = REFERENCE_YEAR;
            month = toInt(dateTokens[0], -1);
            day = toInt(dateTokens[1], -1);
            hasYear = false;
        } else {
            return Optional.empty();
        }
        if (month < 1 || month > 12 || day < 1 || day > 31) {
            return Optional.empty();
        }

        LocalTime time;
        if (timePart.isEmpty()) {
            time = LocalTime.MIDNIGHT;
        } else {
            var parsed = parseTime(timePart);
            if (parsed.isEmpty()) {
                return Optional.empty();
            }
            time = parsed.get();
        }

        try {
            var date = LocalDate.of(year, month, day);
            return Optional.of(new Moment(date, time, hasYear));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    public static Optional<LocalTime> parseTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        var tokens = raw.trim().replace('：', ':').split(":");
        if (tokens.length < 2 || tokens.length > 3) {
            return Optional.empty();
        }
        var hour = toInt(tokens[0], -1);
        var minute = toInt(tokens[1], -1);
        var second = tokens.length == 3 ? toInt(tokens[2], -1) : 0;
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59 || second < 0 || second > 59) {
            return Optional.empty();
        }
        return Optional.of(LocalTime.of(hour, minute, second));
    }

    /**
     * Whether the given configured window is currently open.
     */
    public static boolean matches(TimeWindow window, ZonedDateTime now) {
        if (window == null || !window.enabled) {
            return false;
        }
        var startMoment = parseMoment(window.start);
        var endMoment = parseMoment(window.end);
        if (startMoment.isEmpty() || endMoment.isEmpty()) {
            return false;
        }
        var start = startMoment.get();
        var end = endMoment.get();
        var current = now.toLocalDateTime();

        if (window.yearly || !start.hasYear() || !end.hasYear()) {
            var startAt = withReferenceYear(start);
            var endAt = withReferenceYear(end);
            return inRange(startAt, endAt, current.withYear(REFERENCE_YEAR));
        }

        return inRange(start.date().atTime(start.time()), end.date().atTime(end.time()), current);
    }

    /**
     * Whether the given month/day memorial moment is currently inside its activation range.
     * A null or blank time range means the whole day.
     */
    public static boolean matchesDay(int month, int day,
        LocalTime start, LocalTime end, ZonedDateTime now) {
        var today = now.toLocalDate();
        var isConfiguredDay = today.getMonthValue() == month && today.getDayOfMonth() == day;
        if (start == null && end == null) {
            return isConfiguredDay;
        }
        var from = start == null ? LocalTime.MIDNIGHT : start;
        var to = end == null ? LocalTime.of(23, 59, 59) : end;
        var currentTime = now.toLocalTime();

        if (from.isAfter(to)) {
            // Overnight range, e.g. 22:00 - 02:00.
            if (isConfiguredDay && !currentTime.isBefore(from)) {
                return true;
            }
            var yesterday = today.minusDays(1);
            return yesterday.getMonthValue() == month && yesterday.getDayOfMonth() == day
                && !currentTime.isAfter(to);
        }
        return isConfiguredDay && !currentTime.isBefore(from) && !currentTime.isAfter(to);
    }

    public static boolean matches(CustomMemorial memorial, ZonedDateTime now) {
        if (memorial == null || !memorial.enabled) {
            return false;
        }
        var monthDay = parseMonthDay(memorial.date);
        if (monthDay.isEmpty()) {
            return false;
        }
        LocalTime start = null;
        LocalTime end = null;
        if (memorial.startTime != null && !memorial.startTime.isBlank()) {
            start = parseTime(memorial.startTime).orElse(null);
        }
        if (memorial.endTime != null && !memorial.endTime.isBlank()) {
            end = parseTime(memorial.endTime).orElse(null);
        }
        return matchesDay(monthDay.get()[0], monthDay.get()[1], start, end, now);
    }

    public static Optional<int[]> parseMonthDay(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        var value = raw.trim().replace('/', '-').replace('.', '-');
        var tokens = value.split("-");
        if (tokens.length != 2) {
            return Optional.empty();
        }
        var month = toInt(tokens[0], -1);
        var day = toInt(tokens[1], -1);
        if (month < 1 || month > 12 || day < 1 || day > 31) {
            return Optional.empty();
        }
        try {
            LocalDate.of(REFERENCE_YEAR, month, day);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
        return Optional.of(new int[] {month, day});
    }

    /**
     * Parses an absolute moment, used for the manual switch deadline.
     */
    public static Optional<LocalDateTime> parseAbsolute(String raw) {
        return parseMoment(raw).map(moment -> moment.date().atTime(moment.time()));
    }

    private static boolean inRange(LocalDateTime start, LocalDateTime end, LocalDateTime current) {
        if (end.isBefore(start)) {
            // Window crosses the year boundary.
            return !current.isBefore(start) || !current.isAfter(end);
        }
        return !current.isBefore(start) && !current.isAfter(end);
    }

    private static LocalDateTime withReferenceYear(Moment moment) {
        return moment.date().withYear(REFERENCE_YEAR).atTime(moment.time());
    }

    private static int toInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
