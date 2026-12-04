package br.ufrn.sigbarbershop.http;

import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;
import br.ufrn.sigbarbershop.http.json.JsonParseException;
import br.ufrn.sigbarbershop.http.json.JsonParser;
import br.ufrn.sigbarbershop.http.json.JsonWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HS256 JWT with the same bytes as PyJWT (MIGRATION_PLAN §7.3), so the token is accepted by the
 * original {@code middleware.ts} ({@code jose}) when both share {@code JWT_SECRET}:
 * header {@code {"alg":"HS256","typ":"JWT"}}, payload {@code {"sub":"<id>","role":...,"exp":<epoch s>}},
 * compact JSON, base64url without padding.
 *
 * <p>Every rejection is 401 "Token invalido ou expirado": malformed token, other algorithm, bad
 * signature (compared in constant time), missing or non-numeric {@code exp}, {@code exp <= now}
 * (PyJWT with no leeway), or {@code sub} that is not a positive integer as a string.
 */
public final class JwtCodec {

    private static final String ALGORITHM = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DECODER = Base64.getUrlDecoder();

    private final SecretKeySpec key;
    private final long ttlSeconds;
    private final Clock clock;

    /** Claims of a valid token. {@code role} is informative only: the API re-derives it. */
    public record Claims(int personId, /*@ nullable @*/ String role, long expiresAt) {
    }

    public JwtCodec(String secret, int expireMinutes, Clock clock) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("secret must not be empty");
        }
        if (expireMinutes <= 0) {
            throw new IllegalArgumentException("expireMinutes must be > 0");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
        this.ttlSeconds = expireMinutes * 60L;
        this.clock = clock;
    }

    /** Token for {@code personId}, expiring {@code JWT_EXPIRE_MINUTES} from now. */
    public String issue(int personId, Role role) {
        if (personId <= 0) {
            throw new IllegalArgumentException("personId must be > 0");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", Integer.toString(personId));
        payload.put("role", role.claim());
        payload.put("exp", clock.instant().getEpochSecond() + ttlSeconds);
        String signingInput = encode(HEADER_JSON) + "." + encode(JsonWriter.write(payload));
        return signingInput + "." + B64.encodeToString(sign(signingInput));
    }

    /** Validates {@code token} and returns its claims; any problem is 401 "Token invalido ou expirado". */
    public Claims verify(String token) {
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw invalid();
        }
        Map<?, ?> header = jsonObject(parts[0]);
        if (!"HS256".equals(header.get("alg"))) {
            throw invalid();
        }
        byte[] expected = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(expected, decode(parts[2]))) {
            throw invalid();
        }
        Map<?, ?> payload = jsonObject(parts[1]);
        long exp = epochSeconds(payload.get("exp"));
        if (exp <= clock.instant().getEpochSecond()) {
            throw invalid();
        }
        Object role = payload.get("role");
        return new Claims(subject(payload.get("sub")), role instanceof String ? (String) role : null, exp);
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static String encode(String json) {
        return B64.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] decode(String part) {
        try {
            return B64_DECODER.decode(part);
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
    }

    private static Map<?, ?> jsonObject(String part) {
        Object value;
        try {
            value = JsonParser.parse(new String(decode(part), StandardCharsets.UTF_8));
        } catch (JsonParseException e) {
            throw invalid();
        }
        if (!(value instanceof Map)) {
            throw invalid();
        }
        return (Map<?, ?>) value;
    }

    /** PyJWT accepts any number for {@code exp} and truncates it to an integer. */
    private static long epochSeconds(/*@ nullable @*/ Object exp) {
        if (exp instanceof Long) {
            return (Long) exp;
        }
        if (exp instanceof BigDecimal) {
            try {
                return ((BigDecimal) exp).longValue();
            } catch (ArithmeticException e) {
                throw invalid();
            }
        }
        throw invalid();
    }

    private static int subject(/*@ nullable @*/ Object sub) {
        if (!(sub instanceof String)) {
            throw invalid();
        }
        try {
            int id = Integer.parseInt((String) sub);
            if (id <= 0) {
                throw invalid();
            }
            return id;
        } catch (NumberFormatException e) {
            throw invalid();
        }
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException(DomainMessages.INVALID_TOKEN);
    }
}
