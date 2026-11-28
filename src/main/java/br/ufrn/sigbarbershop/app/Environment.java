package br.ufrn.sigbarbershop.app;

/**
 * Source of configuration values (environment variables). Injectable so tests
 * do not depend on the real process environment.
 */
public interface Environment {

    /**
     * Returns the value of the variable, or {@code null} when it is not set.
     */
    /*@ nullable @*/ String get(String name);

    /** Environment backed by {@link System#getenv(String)}. */
    static Environment system() {
        return System::getenv;
    }
}
