package net.innoventa.central;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

/**
 * ⚠️ <strong>The entity scan is widened by hand because a library owns a table this service stores
 * rows in.</strong> {@code jmouse-ai-jpa} owns {@code ai_provider_settings} — which model each
 * application talks to, on whose key — and ships the entity for it, so a product entity over the same
 * table would be a second mapping kept honest only by {@code ddl-auto: validate}.
 *
 * <p>⚠️ Forgetting this line fails late and misleadingly. Hibernate validates only what it was given,
 * so validation passes, the service starts, and the first administration request dies with
 * <em>"could not resolve root entity"</em> — from inside a library, on whatever request happens to
 * reach it first. The table itself will be there, because the library brought its own migrations too.
 */
@SpringBootApplication
@EntityScan({"net.innoventa.central", "org.jmouse.ai.jpa.entity"})
public class CentralApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(CentralApplication.class, arguments);
    }

}
