package br.ufrn.sigbarbershop.app;

import java.util.logging.Logger;

/**
 * Entry point: reads the configuration from the environment ({@code JWT_SECRET} is mandatory),
 * builds the application and serves it until the process is stopped (shutdown hook).
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Config config;
        try {
            config = Config.fromSystemEnvironment();
        } catch (ConfigException e) {
            System.err.println("Configuracao invalida: " + e.getMessage());
            System.exit(2);
            return;
        }
        AppFactory.App app = AppFactory.create(config);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Stopping the API");
            app.server().stop();
        }, "shutdown"));
        app.server().start();
        LOG.info("SIG Barbershop API on http://localhost:" + app.server().port()
                + " (repository=" + config.repository() + ", frontend=" + config.frontendUrl() + ")");
    }
}
