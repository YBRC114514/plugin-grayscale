import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Local helper: verifies a stored password offline with Halo's exact encoder configuration. */
public class CheckPassword {

    private static final String URL =
        "jdbc:h2:file:D:/WorkBuddy/Work/halo-local-run/work-dir/db/halo-next;MODE=MySQL;"
            + "DB_CLOSE_ON_EXIT=FALSE";

    public static void main(String[] args) throws Exception {
        var name = args.length > 0 ? args[0] : "admin";
        var plain = args.length > 1 ? args[1] : "Dev@2026Halo";

        var encoders = new HashMap<String, PasswordEncoder>();
        encoders.put("argon2@SpringSecurity_v5_8", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
        encoders.put("bcrypt", new BCryptPasswordEncoder());
        var encoder = new DelegatingPasswordEncoder("argon2@SpringSecurity_v5_8", encoders);

        try (var connection = DriverManager.getConnection(URL, "admin", "123456")) {
            var json = read(connection, "/registry/users/" + name);
            if (json == null) {
                System.out.println("no user " + name);
                return;
            }
            var matcher = Pattern.compile("\"password\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
            if (!matcher.find()) {
                System.out.println("no password field");
                return;
            }
            var stored = matcher.group(1);
            System.out.println("stored length=" + stored.length());
            System.out.println("stored prefix=" + stored.substring(0, Math.min(30, stored.length())));
            System.out.println("matches=" + encoder.matches(plain, stored));
            System.out.println("upgrade=" + encoder.upgradeEncoding(stored));
        }
    }

    private static String read(java.sql.Connection connection, String name) throws Exception {
        try (var ps = connection.prepareStatement(
            "SELECT UTF8TOSTRING(DATA) FROM EXTENSIONS WHERE NAME = ?")) {
            ps.setString(1, name);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (Exception e) {
            System.out.println("read error " + e);
            return null;
        }
    }

    static {
        // keep the compiler from flagging the unused import when the file is copied around
        var ignored = StandardCharsets.UTF_8;
        var unused = Matcher.quoteReplacement("");
    }
}
