package io.github.ybrc114514.grayscale.config;

import java.util.List;

/**
 * Built-in Chinese memorial days. The list only contains fixed dates; moveable nationwide mourning
 * days have to be configured manually in the settings.
 */
public final class MemorialPreset {

    public static final String NANKING_MASSACRE = "nanking-massacre";

    private static final List<Entry> ENTRIES = List.of(
        new Entry(NANKING_MASSACRE, "南京大屠杀死难者国家公祭日", 12, 13),
        new Entry("wuhan-earthquake", "汶川大地震纪念日", 5, 12),
        new Entry("yushu-earthquake", "玉树地震纪念日", 4, 14),
        new Entry("zhouqu-mudslide", "舟曲泥石流纪念日", 8, 8),
        new Entry("tangshan-earthquake", "唐山大地震纪念日", 7, 28),
        new Entry("martyrs-day", "烈士纪念日", 9, 30)
    );

    private MemorialPreset() {
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static Entry find(String id) {
        if (id == null) {
            return null;
        }
        var normalized = id.trim();
        return ENTRIES.stream()
            .filter(entry -> entry.id().equals(normalized))
            .findFirst()
            .orElse(null);
    }

    public record Entry(String id, String name, int month, int day) {
    }
}
