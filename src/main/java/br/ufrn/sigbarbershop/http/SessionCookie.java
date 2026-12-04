package br.ufrn.sigbarbershop.http;

/**
 * {@code Set-Cookie} values of the session, byte for byte as Starlette writes them
 * (MIGRATION_PLAN §6): a session cookie (no {@code Max-Age}, no {@code Secure}) on login and
 * registration, and an expired one on logout.
 */
public final class SessionCookie {

    public static final String NAME = "access_token";
    public static final String SET_COOKIE = "Set-Cookie";

    private static final String CLEAR =
            NAME + "=\"\"; expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/; SameSite=lax";

    private SessionCookie() {
    }

    /** {@code access_token=<jwt>; HttpOnly; Path=/; SameSite=lax}. */
    public static String set(String token) {
        return NAME + "=" + token + "; HttpOnly; Path=/; SameSite=lax";
    }

    /** Logout: empties and expires the cookie. */
    public static String clear() {
        return CLEAR;
    }

    /** Adds the login cookie to {@code response}. */
    public static Response login(Response response, String token) {
        return response.header(SET_COOKIE, set(token));
    }

    /** Adds the logout cookie to {@code response}. */
    public static Response logout(Response response) {
        return response.header(SET_COOKIE, clear());
    }
}
