import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Local test helper, never shipped inside the plugin jar.
 *
 * <p>Runs against the stopped Halo H2 database and does two things:
 * <ol>
 *   <li>resets the super admin password to a known value so the Console can be verified;</li>
 *   <li>re-points the plugin record at the new jar file and bumps its version, so Halo loads
 *       1.1.0 instead of the previous 1.0.0 artifact.</li>
 * </ol>
 */
public class PrepareLocal {

    private static final String URL =
        "jdbc:h2:file:D:/WorkBuddy/Work/halo-local-run/work-dir/db/halo-next;MODE=MySQL;"
            + "DB_CLOSE_ON_EXIT=FALSE";
    private static final String ADMIN = "/registry/users/admin";
    private static final String PLUGIN = "/registry/plugin.halo.run/plugins/plugin-grayscale";
    private static final String JAR = "plugin-grayscale-1.1.0.jar";

    public static void main(String[] args) throws Exception {
        var password = args.length > 0 ? args[0] : "Dev@2026Halo";
        var hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
            .encode(password);

        try (var connection = DriverManager.getConnection(URL, "admin", "123456")) {
            var user = read(connection, ADMIN);
            if (user == null) {
                System.out.println("!! user record not found");
                return;
            }
            System.out.println("user record length=" + user.length()
                + " totp=" + user.contains("totpEncryptedSecret")
                + " disabledField=" + user.contains("\"disabled\""));
            var updated = replace(user, "(\"password\"\\s*:\\s*\")[^\"]*(\")",
                "$1" + Matcher.quoteReplacement(hash) + "$2");
            if (updated.equals(user)) {
                System.out.println("!! password field not patched");
            } else {
                write(connection, ADMIN, updated);
                System.out.println("admin password reset, length=" + updated.length());
            }

            var plugin = read(connection, PLUGIN);
            if (plugin == null) {
                System.out.println("!! plugin record not found");
                return;
            }
            var patched = replace(plugin, "plugin-grayscale-1\\.0\\.0\\.jar", JAR);
            patched = replace(patched, "(\"version\"\\s*:\\s*\")[^\"]*(\")", "$11.1.0$2");
            write(connection, PLUGIN, patched);
            System.out.println("plugin record pointed at " + JAR + ", length=" + patched.length());
        }
    }

    private static String read(java.sql.Connection connection, String name) throws Exception {
        try (var ps = connection.prepareStatement(
            "SELECT UTF8TOSTRING(DATA) FROM EXTENSIONS WHERE NAME = ?")) {
            ps.setString(1, name);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static void write(java.sql.Connection connection, String name, String json)
        throws Exception {
        try (var ps = connection.prepareStatement(
            "UPDATE EXTENSIONS SET DATA = ? WHERE NAME = ?")) {
            ps.setBytes(1, json.getBytes(StandardCharsets.UTF_8));
            ps.setString(2, name);
            System.out.println("rows updated=" + ps.executeUpdate());
        }
    }

    private static String replace(String input, String regex, String replacement) {
        return Pattern.compile(regex).matcher(input).replaceAll(replacement);
    }
}
