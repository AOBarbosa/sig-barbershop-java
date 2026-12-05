package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.AccessPolicy;
import br.ufrn.sigbarbershop.domain.DomainException;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.http.Authenticator;
import br.ufrn.sigbarbershop.http.Authenticator.CurrentUser;
import br.ufrn.sigbarbershop.http.Request;

/**
 * The original FastAPI dependencies ({@code dependencies.py}) on top of {@link Authenticator}:
 * {@code get_current_user} (401/403), {@code get_current_user_opcional} (any failure means
 * anonymous), {@code require_funcionario} and {@code require_admin} (403).
 */
public final class Access {

    private final Authenticator authenticator;

    public Access(Authenticator authenticator) {
        this.authenticator = authenticator;
    }

    /** Logged-in user; 401 / 403 otherwise. */
    public CurrentUser user(Request request) {
        return authenticator.require(request);
    }

    /** Role of the caller, or {@code ANONYMOUS} when there is no valid login (never fails). */
    public Role optionalRole(Request request) {
        try {
            return authenticator.require(request).role();
        } catch (DomainException e) {
            return Role.ANONYMOUS;
        }
    }

    /** Admin or staff; 403 "Acesso restrito a funcionarios". */
    public CurrentUser staff(Request request) {
        CurrentUser user = user(request);
        AccessPolicy.requireStaff(user.role());
        return user;
    }

    /** Admin only; 403 "Acesso restrito a administradores". */
    public CurrentUser admin(Request request) {
        CurrentUser user = user(request);
        AccessPolicy.requireAdmin(user.role());
        return user;
    }
}
