import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Local test helper. Rewrites the super admin password as a {@code {bcrypt}} entry, which is the id
 * Halo's delegating password encoder understands, and keeps the surrounding JSON untouched.
 */
public class FixPassword {

    private static final String URL =
        "jdbc:h2:file:D:/WorkBuddy/Work/halo-local-run/work-dir/db/halo-next;MODE=MySQL;"
            + "DB_CLOSE_ON_EXIT=FALSE";
    private static final String ADMIN = "/registry/users/admin";

    public static void main(String[] args) throws Exception {
        var password = args.length > 0 ? args[0] : "Dev@2026Halo";
        var hash = "{bcrypt}" + new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
            .encode(password);

        try (var connection = DriverManager.getConnection(URL, "admin", "123456")) {
            String json;
            try (var ps = connection.prepareStatement(
                "SELECT UTF8TOSTRING(DATA) FROM EXTENSIONS WHERE NAME = ?")) {
                ps.setString(1, ADMIN);
                try (var rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("user record missing");
                    }
                    json = rs.getString(1);
                }
            }
            var matcher = Pattern.compile("\"password\"\\s*:\\s*\"[^\"]*\"").matcher(json);
            if (!matcher.find()) {
                throw new IllegalStateException("password field missing");
            }
            var replaced = matcher.replaceAll(
                Matcher.quoteReplacement("\"password\":\"" + hash + "\""));
            try (var ps = connection.prepareStatement(
                "UPDATE EXTENSIONS SET DATA = ? WHERE NAME = ?")) {
                ps.setBytes(1, replaced.getBytes(StandardCharsets.UTF_8));
                ps.setString(2, ADMIN);
                System.out.println("rows=" + ps.executeUpdate() + " hashLength=" + hash.length()
                    + " jsonLength=" + replaced.length());
            }
        }
    }
}
