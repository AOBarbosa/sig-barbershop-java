package br.ufrn.sigbarbershop.app;

/** Thrown at startup when the configuration is missing or invalid. */
public final class ConfigException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConfigException(String message) {
        super(message);
    }
}
