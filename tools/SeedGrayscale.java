import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;

/**
 * Seeds the local H2 store with the Plugin record and the plugin ConfigMap, so the Halo
 * PluginReconciler loads the JAR that already sits in work-dir/plugins.
 *
 * Existing rows are untouched; only new records are inserted.
 */
public class SeedGrayscale {

    private static final String URL =
        "jdbc:h2:file:D:/WorkBuddy/Work/halo-local-run/work-dir/db/halo-next;MODE=MySQL;DB_CLOSE_ON_EXIT=FALSE";

    public static void main(String[] args) throws Exception {
        var plugin = """
            {
              "apiVersion": "plugin.halo.run/v1alpha1",
              "kind": "Plugin",
              "metadata": {
                "name": "plugin-grayscale",
                "creationTimestamp": "2026-11-20T15:30:00Z",
                "version": 1,
                "finalizers": ["plugin-protection"],
                "annotations": {"plugin.halo.run/plugin-path": "plugin-grayscale-1.0.0.jar"}
              },
              "spec": {
                "displayName": "全站黑白（默哀模式）",
                "version": "1.0.0",
                "author": {"name": "拥抱日出", "website": "https://blog.byside.top"},
                "logo": "logo.png",
                "pluginDependencies": {},
                "homepage": "https://blog.byside.top",
                "repo": "https://github.com/YBRC114514/plugin-grayscale",
                "issues": "https://github.com/YBRC114514/plugin-grayscale/issues",
                "description": "按时间段与公祭日自动将全站转为黑白。",
                "license": [{"name": "GPL-3.0", "url": "https://www.gnu.org/licenses/gpl-3.0.html"}],
                "requires": ">=2.22.0",
                "enabled": true,
                "settingName": "grayscale-setting",
                "configMapName": "grayscale-config"
              }
            }
            """;

        var general = """
            {"enabled":true,"renderMode":"auto","strength":100,"timezone":"Asia/Shanghai"}
            """.trim();
        var manual = """
            {"forceOn":false,"forceUntil":""}
            """.trim();
        var schedule = """
            {"windows":[]}
            """.trim();
        var memorial = """
            {"presets":["nanking-massacre"],"custom":[]}
            """.trim();
        var exclusion = """
            {"paths":"","keepSelectors":"","keepMode":"css","bypassQuery":"grayscale"}
            """.trim();

        var configMap = """
            {
              "apiVersion": "v1alpha1",
              "kind": "ConfigMap",
              "metadata": {
                "name": "grayscale-config",
                "creationTimestamp": "2026-11-20T15:30:00Z",
                "version": 1
              },
              "data": {
                "general": %s,
                "manual": %s,
                "schedule": %s,
                "memorial": %s,
                "exclusion": %s
              }
            }
            """.formatted(quote(general), quote(manual), quote(schedule), quote(memorial),
            quote(exclusion));

        try (var connection = DriverManager.getConnection(URL, "admin", "123456")) {
            upsert(connection, "/registry/plugin.halo.run/plugins/plugin-grayscale", plugin);
            upsert(connection, "/registry/configmaps/grayscale-config", configMap);
        }
        System.out.println("seeded");
    }

    private static String quote(String json) {
        return "\"" + json.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static void upsert(java.sql.Connection connection, String name, String json)
        throws Exception {
        var bytes = json.getBytes(StandardCharsets.UTF_8);
        try (var select = connection.prepareStatement(
            "SELECT COUNT(*) FROM EXTENSIONS WHERE NAME = ?")) {
            select.setString(1, name);
            try (var result = select.executeQuery()) {
                result.next();
                if (result.getInt(1) > 0) {
                    try (var update = connection.prepareStatement(
                        "UPDATE EXTENSIONS SET DATA = ?, VERSION = VERSION + 1 WHERE NAME = ?")) {
                        update.setBytes(1, bytes);
                        update.setString(2, name);
                        update.executeUpdate();
                        System.out.println("updated " + name);
                    }
                    return;
                }
            }
        }
        try (var insert = connection.prepareStatement(
            "INSERT INTO EXTENSIONS (NAME, DATA, VERSION) VALUES (?, ?, 1)")) {
            insert.setString(1, name);
            insert.setBytes(2, bytes);
            insert.executeUpdate();
            System.out.println("inserted " + name);
        }
    }
}
