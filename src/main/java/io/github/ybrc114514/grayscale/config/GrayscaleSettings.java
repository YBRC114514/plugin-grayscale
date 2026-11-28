package io.github.ybrc114514.grayscale.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.ybrc114514.grayscale.core.BadgeText;
import java.util.ArrayList;
import java.util.List;

/**
 * Model of the plugin settings. Every nested class maps to one {@code group} of the Setting
 * resource, so the field names must stay in sync with {@code extensions/settings.yaml}.
 *
 * <p>All fields carry a sane default: a missing or broken group must never toggle the site into
 * grayscale by accident.
 */
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
@JsonIgnoreProperties(ignoreUnknown = true)
public class GrayscaleSettings {

    private General general = new General();
    private Schedule schedule = new Schedule();
    private Memorial memorial = new Memorial();
    private Exclusion exclusion = new Exclusion();
    private Manual manual = new Manual();
    private Badge badge = new Badge();
    private Visitor visitor = new Visitor();

    public static GrayscaleSettings defaults() {
        return new GrayscaleSettings();
    }

    /**
     * Fail-closed settings used when the configuration cannot be read.
     */
    public static GrayscaleSettings disabled() {
        var settings = new GrayscaleSettings();
        settings.general.enabled = false;
        settings.manual.forceOn = false;
        settings.schedule.windows = new ArrayList<>();
        settings.memorial.presets = new ArrayList<>();
        settings.memorial.custom = new ArrayList<>();
        return settings;
    }

    public General getGeneral() {
        return general == null ? (general = new General()) : general;
    }

    public void setGeneral(General general) {
        this.general = general;
    }

    public Schedule getSchedule() {
        return schedule == null ? (schedule = new Schedule()) : schedule;
    }

    public void setSchedule(Schedule schedule) {
        this.schedule = schedule;
    }

    public Memorial getMemorial() {
        return memorial == null ? (memorial = new Memorial()) : memorial;
    }

    public void setMemorial(Memorial memorial) {
        this.memorial = memorial;
    }

    public Exclusion getExclusion() {
        return exclusion == null ? (exclusion = new Exclusion()) : exclusion;
    }

    public void setExclusion(Exclusion exclusion) {
        this.exclusion = exclusion;
    }

    public Manual getManual() {
        return manual == null ? (manual = new Manual()) : manual;
    }

    public void setManual(Manual manual) {
        this.manual = manual;
    }

    public Badge getBadge() {
        return badge == null ? (badge = new Badge()) : badge;
    }

    public void setBadge(Badge badge) {
        this.badge = badge;
    }

    public Visitor getVisitor() {
        return visitor == null ? (visitor = new Visitor()) : visitor;
    }

    public void setVisitor(Visitor visitor) {
        this.visitor = visitor;
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class General {
        /** Master switch of the whole plugin. */
        public boolean enabled = true;
        /** Rendering strategy: {@code auto}, {@code layer} or {@code filter}. */
        public String renderMode = "auto";
        /** Grayscale strength in percent, 1 - 100. */
        public int strength = 100;
        /** Time zone used to interpret configured moments. */
        public String timezone = "Asia/Shanghai";
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Schedule {
        public List<TimeWindow> windows = new ArrayList<>();
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TimeWindow {
        public String name = "";
        /** Start moment, e.g. {@code 2026-12-13 00:00}. */
        public String start = "";
        /** End moment, e.g. {@code 2026-12-13 23:59}. */
        public String end = "";
        /** When true only the month/day/time part is compared, so the window repeats every year. */
        public boolean yearly = false;
        public boolean enabled = true;
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Memorial {
        /** Identifiers of the built-in memorial days that should turn the site gray. */
        public List<String> presets = new ArrayList<>(List.of(MemorialPreset.NANKING_MASSACRE));
        public List<CustomMemorial> custom = new ArrayList<>();
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomMemorial {
        public String name = "";
        /** Month and day, e.g. {@code 05-12}. */
        public String date = "";
        /** Optional start time {@code HH:mm}; empty means the whole day. */
        public String startTime = "";
        /** Optional end time {@code HH:mm}; empty means the whole day. */
        public String endTime = "";
        public boolean enabled = true;
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Exclusion {
        /** One path rule per line, wildcards {@code *} and {@code **} supported. */
        public String paths = "";
        /** One CSS selector per line; matching elements keep their original color. */
        public String keepSelectors = "";
        /** How to keep elements colored: {@code css} (lift above the layer) or {@code precise}. */
        public String keepMode = "css";
        /** Query parameter that temporarily disables grayscale, e.g. {@code grayscale=off}. */
        public String bypassQuery = "grayscale";
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Manual {
        public boolean forceOn = false;
        /** Optional deadline of the manual switch, e.g. {@code 2026-12-13 12:00}. */
        public String forceUntil = "";
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Badge {
        public boolean enabled = false;
        /** Hint used on memorial days; placeholders such as {@code {name}} are supported. */
        public String text = BadgeText.DEFAULT_MEMORIAL;
        /** Hint used for the manual switch and scheduled windows. */
        public String otherText = BadgeText.DEFAULT_OTHER;
        public String position = "bottom-right";
        public boolean closable = true;
        /** Seconds before the hint fades out by itself; 0 keeps it on screen. */
        public int autoHideSeconds = 8;
    }

    /**
     * Lets a visitor opt out of grayscale on the front end. The decision is stored in a cookie so
     * the server can skip the stylesheet entirely and the page never flashes gray.
     */
    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Visitor {
        public boolean enabled = true;
        public String position = "bottom-left";
        /** Label of the button that turns grayscale off. */
        public String label = "关闭黑白";
        /** Label of the button that turns it back on. */
        public String restoreLabel = "恢复黑白";
        /** How long the opt out is remembered, in hours. */
        public int hours = 24;
        /** Keep a small entry around so the visitor can undo the change. */
        public boolean showRestore = true;
        /**
         * Background of the two visitor buttons. Empty keeps the default dark pill; any CSS color is
         * accepted, including a theme variable such as {@code var(--primary-color)}.
         */
        public String buttonColor = "";
        /** Text color of the two buttons. Empty picks black or white from the background. */
        public String buttonTextColor = "";
    }
}
