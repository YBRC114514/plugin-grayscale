package io.github.ybrc114514.grayscale.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import io.github.ybrc114514.grayscale.config.MemorialPreset;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import run.halo.app.plugin.ReactiveSettingFetcher;
import reactor.core.publisher.Mono;

/**
 * Reads the plugin settings, caches them briefly and turns them into a render plan for the current
 * request.
 *
 * <p>Settings are cached for a few seconds instead of per request, so a long page view does not
 * hammer the ConfigMap. The cache also fails closed: if reading the configuration throws, the site
 * is rendered normally instead of turning gray by accident.
 */
@Component
public class GrayscaleService {

    private static final Logger log = LoggerFactory.getLogger(GrayscaleService.class);
    private static final Duration CACHE_TTL = Duration.ofSeconds(5);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int MAX_LISTED_RULES = 20;

    private final ReactiveSettingFetcher settingFetcher;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<CacheEntry> cache = new AtomicReference<>();

    public GrayscaleService(ReactiveSettingFetcher settingFetcher) {
        this.settingFetcher = settingFetcher;
    }

    public Mono<GrayscaleRenderer.Plan> plan(String path) {
        return plan(path, null);
    }

    /**
     * @param visitorOptOutUntil epoch millis read from {@link GrayscaleRenderer#VISITOR_COOKIE},
     *                           {@code null} when the visitor did not opt out
     */
    public Mono<GrayscaleRenderer.Plan> plan(String path, Long visitorOptOutUntil) {
        return settings().map(settings -> {
            var now = ZonedDateTime.now(GrayscaleEvaluator.zoneOf(settings));
            var status = GrayscaleEvaluator.evaluate(settings, now);
            if (!status.active()) {
                return GrayscaleRenderer.Plan.inactive(status);
            }
            var rules = PathRules.parse(settings.getExclusion().paths);
            if (path != null && PathRules.anyMatches(rules, path)) {
                return GrayscaleRenderer.Plan.inactive(GrayscaleStatus.inactive("excluded-path"));
            }
            if (visitorOptOutUntil != null && visitorOptOutUntil > Instant.now().toEpochMilli()) {
                log.debug("Grayscale skipped: visitor opted out until {}", visitorOptOutUntil);
                return GrayscaleRenderer.Plan.visitorOptOut(status,
                    GrayscaleRenderer.buildRestoreScript(settings));
            }
            var plan = GrayscaleRenderer.render(settings, status, now);
            log.debug("Grayscale enabled by [{}] ({}), path={}", status.code(), status.label(), path);
            return plan;
        });
    }

    /**
     * Current status, exposed for diagnostics and tests.
     */
    public Mono<GrayscaleStatus> status() {
        return settings().map(settings ->
            GrayscaleEvaluator.evaluate(settings, ZonedDateTime.now(GrayscaleEvaluator.zoneOf(settings))));
    }

    /**
     * Snapshot used by the Console dashboard: server clock plus every rule that is currently
     * configured, so an operator can see at a glance why the site is (not) gray.
     */
    public Mono<Map<String, Object>> overview() {
        return settings().map(settings -> {
            var zone = GrayscaleEvaluator.zoneOf(settings);
            var now = ZonedDateTime.now(zone);
            var status = GrayscaleEvaluator.evaluate(settings, now);

            var body = new LinkedHashMap<String, Object>();
            body.put("serverTime", now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            body.put("serverEpochMillis", now.toInstant().toEpochMilli());
            body.put("serverDate", now.format(DATE));
            body.put("timezone", zone.getId());
            body.put("zoneOffset", now.getOffset().getId());
            body.put("enabled", settings.getGeneral().enabled);
            body.put("active", status.active());
            body.put("reasonCode", status.code());
            body.put("reasonLabel", status.label());
            body.put("reasonType", BadgeText.typeOf(status.code()));
            body.put("badgeText", GrayscaleRenderer.badgeText(settings, status, now));
            body.put("strength", GrayscaleRenderer.strength(settings));
            body.put("renderMode", GrayscaleRenderer.mode(settings));
            body.put("keepMode", settings.getExclusion().keepMode == null ? "css"
                : settings.getExclusion().keepMode);
            body.put("windows", windows(settings, now));
            body.put("memorials", memorials(settings, now));
            body.put("excludedPaths", lines(settings.getExclusion().paths));
            body.put("keepSelectors", GrayscaleRenderer.keepSelectors(settings));

            var visitor = settings.getVisitor();
            var visitorInfo = new LinkedHashMap<String, Object>();
            visitorInfo.put("enabled", visitor.enabled);
            visitorInfo.put("label", visitor.label);
            visitorInfo.put("restoreLabel", visitor.restoreLabel);
            visitorInfo.put("hours", visitor.hours);
            visitorInfo.put("position", visitor.position);
            visitorInfo.put("showRestore", visitor.showRestore);
            body.put("visitor", visitorInfo);

            var badge = settings.getBadge();
            var badgeInfo = new LinkedHashMap<String, Object>();
            badgeInfo.put("enabled", badge.enabled);
            badgeInfo.put("text", badge.text);
            badgeInfo.put("otherText", badge.otherText);
            badgeInfo.put("position", badge.position);
            body.put("badge", badgeInfo);

            var manual = settings.getManual();
            var manualInfo = new LinkedHashMap<String, Object>();
            manualInfo.put("forceOn", manual.forceOn);
            manualInfo.put("forceUntil", manual.forceUntil);
            body.put("manual", manualInfo);
            return body;
        });
    }

    private List<Map<String, Object>> windows(GrayscaleSettings settings, ZonedDateTime now) {
        var result = new ArrayList<Map<String, Object>>();
        for (var window : settings.getSchedule().windows) {
            if (result.size() >= MAX_LISTED_RULES) {
                break;
            }
            var item = new LinkedHashMap<String, Object>();
            item.put("name", window.name == null ? "" : window.name);
            item.put("start", window.start == null ? "" : window.start);
            item.put("end", window.end == null ? "" : window.end);
            item.put("yearly", window.yearly);
            item.put("enabled", window.enabled);
            item.put("active", window.enabled && ScheduleMatcher.matches(window, now));
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> memorials(GrayscaleSettings settings, ZonedDateTime now) {
        var result = new ArrayList<Map<String, Object>>();
        for (var id : settings.getMemorial().presets) {
            if (result.size() >= MAX_LISTED_RULES) {
                break;
            }
            var preset = MemorialPreset.find(id);
            if (preset == null) {
                continue;
            }
            var item = new LinkedHashMap<String, Object>();
            item.put("name", preset.name());
            item.put("date", String.format("%02d-%02d", preset.month(), preset.day()));
            item.put("preset", true);
            item.put("active", ScheduleMatcher.matchesDay(preset.month(), preset.day(), null, null,
                now));
            result.add(item);
        }
        for (var custom : settings.getMemorial().custom) {
            if (result.size() >= MAX_LISTED_RULES) {
                break;
            }
            var item = new LinkedHashMap<String, Object>();
            item.put("name", custom.name == null ? "" : custom.name);
            item.put("date", custom.date == null ? "" : custom.date);
            item.put("preset", false);
            item.put("active", custom.enabled && ScheduleMatcher.matches(custom, now));
            result.add(item);
        }
        return result;
    }

    private static List<String> lines(String raw) {
        var result = new ArrayList<String>();
        if (raw == null || raw.isBlank()) {
            return result;
        }
        for (var line : raw.split("\\R")) {
            var value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            if (result.size() >= MAX_LISTED_RULES) {
                break;
            }
            result.add(value);
        }
        return result;
    }

    public void invalidate() {
        cache.set(null);
    }

    private Mono<GrayscaleSettings> settings() {
        var entry = cache.get();
        if (entry != null && entry.isFresh()) {
            return Mono.just(entry.settings());
        }
        return settingFetcher.getValues()
            .map(this::convert)
            .doOnNext(settings -> cache.set(new CacheEntry(settings, Instant.now())))
            .onErrorResume(e -> {
                log.warn("Failed to read grayscale settings, fallback to disabled: {}", e.toString());
                return Mono.just(GrayscaleSettings.disabled());
            })
            .defaultIfEmpty(GrayscaleSettings.disabled());
    }

    private GrayscaleSettings convert(Map<String, JsonNode> values) {
        var settings = new GrayscaleSettings();
        if (values == null || values.isEmpty()) {
            return settings;
        }
        settings.setGeneral(read(values, "general", GrayscaleSettings.General.class,
            settings.getGeneral()));
        settings.setSchedule(read(values, "schedule", GrayscaleSettings.Schedule.class,
            settings.getSchedule()));
        settings.setMemorial(read(values, "memorial", GrayscaleSettings.Memorial.class,
            settings.getMemorial()));
        settings.setExclusion(read(values, "exclusion", GrayscaleSettings.Exclusion.class,
            settings.getExclusion()));
        settings.setManual(read(values, "manual", GrayscaleSettings.Manual.class,
            settings.getManual()));
        settings.setBadge(read(values, "badge", GrayscaleSettings.Badge.class,
            settings.getBadge()));
        settings.setVisitor(read(values, "visitor", GrayscaleSettings.Visitor.class,
            settings.getVisitor()));
        return settings;
    }

    private <T> T read(Map<String, JsonNode> values, String group, Class<T> type, T fallback) {
        var node = values.get(group);
        if (node == null || node.isNull() || node.isMissingNode()) {
            return fallback;
        }
        try {
            var parsed = objectMapper.convertValue(node, type);
            return parsed == null ? fallback : parsed;
        } catch (Exception e) {
            log.warn("Invalid grayscale setting group [{}], using defaults: {}", group,
                e.getMessage());
            return fallback;
        }
    }

    private record CacheEntry(GrayscaleSettings settings, Instant loadedAt) {
        boolean isFresh() {
            return Duration.between(loadedAt, Instant.now()).compareTo(CACHE_TTL) < 0;
        }
    }
}
