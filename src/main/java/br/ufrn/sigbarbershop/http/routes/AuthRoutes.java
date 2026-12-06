package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.http.JwtCodec;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.SessionCookie;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.LoginRequest;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.RegistroClienteRequest;
import br.ufrn.sigbarbershop.service.AuthService;
import br.ufrn.sigbarbershop.service.AuthenticatedUser;
import br.ufrn.sigbarbershop.service.PersonData;
import java.util.LinkedHashMap;
import java.util.Map;

/** {@code /health} and {@code /auth/*} (routes #1–#5). */
public final class AuthRoutes {

    private final AuthService auth;
    private final JwtCodec jwt;
    private final Access access;

    public AuthRoutes(AuthService auth, JwtCodec jwt, Access access) {
        this.auth = auth;
        this.jwt = jwt;
        this.access = access;
    }

    public void register(Router router) {
        router.add("GET", "/health", req -> {
            Map<String, Object> ok = new LinkedHashMap<>();
            ok.put("status", "ok");
            return Response.ok(ok);
        });

        router.add("POST", "/auth/login", req -> {
            LoginRequest body = LoginRequest.from(req.jsonBody());
            return withSession(Response.ok(null), auth.login(body.email(), body.senha()));
        });

        router.add("POST", "/auth/registrar-cliente", req -> {
            RegistroClienteRequest b = RegistroClienteRequest.from(req.jsonBody());
            AuthenticatedUser user = auth.registerClient(
                    new PersonData(b.nome(), b.cpf(), b.email(), b.dataNascimento(), false),
                    b.senha(), b.preferencias(), b.observacoes());
            return withSession(Response.created(null), user);
        });

        router.add("POST", "/auth/logout", req -> SessionCookie.logout(Response.noContent()));

        router.add("GET", "/auth/me", req -> Response.ok(Views.user(auth.currentUser(access.user(req).personId()))));
    }

    /** Body {@code UsuarioAtual} plus the session cookie with a new token. */
    private Response withSession(Response status, AuthenticatedUser user) {
        Response response = Response.json(status.status(), Views.user(user));
        return SessionCookie.login(response, jwt.issue(user.person().id(), user.role()));
    }
}
