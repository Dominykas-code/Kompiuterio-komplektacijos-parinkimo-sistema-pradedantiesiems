import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.HexFormat;

// Demonstraciniai raktai. Serveris pats nustato organizaciją ir rolę.
public class Auth {
    public record User(String tenant, String role) {
        public boolean admin() { return role.equals("ADMIN"); }
    }

    private static String env(String name, String fallback) {
        return System.getenv().getOrDefault(name, fallback);
    }

    public static User authenticate(String key) {
        if (key == null || key.isBlank()) return null;
        if (key.equals(env("PCSTART_ADMIN_KEY", "pcstart-demo-key"))) return new User("pcstart", "ADMIN");
        if (key.equals(env("PCSTART_VIEWER_KEY", "pcstart-viewer-key"))) return new User("pcstart", "VIEWER");
        if (key.equals(env("BUILDLAB_ADMIN_KEY", "buildlab-demo-key"))) return new User("buildlab", "ADMIN");
        if (key.equals(env("BUILDLAB_VIEWER_KEY", "buildlab-viewer-key"))) return new User("buildlab", "VIEWER");
        return null;
    }

    // Pasirašytą slapuką gali patikrinti bet kuris procesas su tuo pačiu raktu.
    public static String token(User user) {
        String body = user.tenant() + "." + user.role() + "." + (System.currentTimeMillis() / 1000 + 3600);
        return body + "." + sign(body);
    }

    public static User verify(String token) {
        if (token == null) return null;
        String[] parts = token.split("\\.", -1);
        if (parts.length != 4) return null;
        String body = parts[0] + "." + parts[1] + "." + parts[2];
        if (!MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8), parts[3].getBytes(StandardCharsets.UTF_8))) return null;
        try {
            if (Long.parseLong(parts[2]) <= System.currentTimeMillis() / 1000) return null;
        } catch (NumberFormatException e) { return null; }
        if (!parts[0].equals("pcstart") && !parts[0].equals("buildlab")) return null;
        if (!parts[1].equals("ADMIN") && !parts[1].equals("VIEWER")) return null;
        return new User(parts[0], parts[1]);
    }

    private static String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(env("PCBUILDER_SECRET", "local-demo-secret-change-before-deploy").getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("Nepavyko pasirašyti sesijos", e); }
    }
}
