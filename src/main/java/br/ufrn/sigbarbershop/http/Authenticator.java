package br.ufrn.sigbarbershop.http;

import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;

/**
 * Resolves the logged-in person of a request from the {@code access_token} cookie
 * (MIGRATION_PLAN §7.3). The role is <b>re-derived on every request</b> by {@link RoleLookup}; the
 * {@code role} claim of the token is ignored, as in the original.
 *
 * <ul>
 *   <li>no cookie, or empty after logout: 401 "Nao autenticado";</li>
 *   <li>invalid or expired token: 401 "Token invalido ou expirado" ({@link JwtCodec});</li>
 *   <li>{@code sub} of a person that no longer exists: 401 "Usuario nao encontrado";</li>
 *   <li>person without any role: 403 "Pessoa sem papel de acesso definido" (thrown by the lookup,
 *       through {@code RoleResolver}).</li>
 * </ul>
 */
public final class Authenticator {

    /** Current role of a person, read from the repositories (wired in the services, #23). */
    @FunctionalInterface
    public interface RoleLookup {
        /**
         * Role of {@code personId}, or {@code null} when the person does not exist. Throws
         * {@code ForbiddenException} when the person exists but has no role.
         */
        /*@ nullable @*/ Role roleOf(int personId);
    }

    /** Logged-in person of the request. */
    public record CurrentUser(int personId, Role role) {
    }

    private final JwtCodec codec;
    private final RoleLookup roles;

    public Authenticator(JwtCodec codec, RoleLookup roles) {
        this.codec = codec;
        this.roles = roles;
    }

    /** The logged-in person; 401/403 otherwise (see the class comment). */
    public CurrentUser require(Request request) {
        String token = token(request);
        if (token == null) {
            throw new UnauthorizedException(DomainMessages.NOT_AUTHENTICATED);
        }
        int personId = codec.verify(token).personId();
        Role role = roles.roleOf(personId);
        if (role == null) {
            throw new UnauthorizedException(DomainMessages.USER_NOT_FOUND);
        }
        return new CurrentUser(personId, role);
    }

    /** Cookie value without the quotes Starlette writes on logout ({@code ""}); null when empty. */
    private static /*@ nullable @*/ String token(Request request) {
        String value = request.cookie(SessionCookie.NAME);
        if (value == null) {
            return null;
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        return value.isEmpty() ? null : value;
    }
}
