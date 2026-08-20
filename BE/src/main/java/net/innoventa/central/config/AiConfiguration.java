package net.innoventa.central.config;

import jakarta.persistence.EntityManagerFactory;
import net.innoventa.central.service.AiGatewayService;
import net.innoventa.central.service.CurrentProviderSettings;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.jmouse.ai.jpa.JpaProviderSettingsSource;
import org.jmouse.ai.jpa.migration.AiDialect;
import org.jmouse.ai.jpa.migration.AiMigrations;
import org.jmouse.ai.provider.AnthropicChatModel;
import org.jmouse.ai.provider.ChatModel;
import org.jmouse.ai.provider.OpenAiChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * <strong>The worked example: {@code jmouse-ai} on Spring Boot 3, wired by hand.</strong>
 *
 * <p>There is no starter for Boot 3 and there deliberately will not be one — an auto-configuration
 * that has to work across two major versions of Boot is how a library ends up owning a compatibility
 * matrix. What there is instead is this file. It is about forty lines, none of them clever, and the
 * next Boot 3 product copies it rather than rediscovering it. {@code Moneta} is that product.
 *
 * <p><strong>Nothing in {@code jmouse-ai-provider} asks for Spring at all.</strong> It is plain Java
 * over {@code java.net.http.HttpClient} — no {@code RestClient}, no
 * {@code ClientHttpRequestFactories}, so none of what moved package between Boot 3 and Boot 4 is on
 * this path. That was the open question when this cutover started and the answer is that there was
 * nothing to answer.
 *
 * <h2>What has to be declared, and why each one</h2>
 *
 * <ol>
 *   <li><strong>The models</strong>, one per provider, built once. Each owns an {@code HttpClient},
 *       so one per request would leak a selector thread and an executor apiece.
 *   <li><strong>Where their settings come from.</strong> Every product except a gateway hands a model
 *       a fixed source; a gateway serves several applications, so the source is per call.
 *   <li><strong>The schema.</strong> The library ships its own migrations under {@code db/ai} and its
 *       own history table, which the starter would have run. Here it is fifteen lines.
 * </ol>
 */
@Configuration
public class AiConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiConfiguration.class);

    /** What Spring Boot calls the bean that runs the product's own migrations. */
    private static final String PRODUCT_FLYWAY_INITIALIZER = "flywayInitializer";

    // ── The models ───────────────────────────────────────────────────────────────

    /**
     * Which settings are in force for the call being served.
     *
     * <p>Shared by every model below, so they are built once and still answer for whichever
     * application asked.
     */
    @Bean
    public CurrentProviderSettings currentProviderSettings() {
        return new CurrentProviderSettings();
    }

    /**
     * Every provider this service can speak to, by the name a settings row holds.
     *
     * <p>A map rather than a list of beans, because the lookup is by the stored name and turning a
     * list into that map at every call site is the same three lines written twice.
     */
    @Bean
    public Map<String, ChatModel> modelsByProvider(CurrentProviderSettings settings) {
        return Map.of(
                AnthropicChatModel.PROVIDER_NAME, new AnthropicChatModel(settings),
                OpenAiChatModel.PROVIDER_NAME,    new OpenAiChatModel(settings));
    }

    /**
     * A settings source per application, which is the one thing about a gateway the library does not
     * have a shape for — and correctly so. See {@code AiGatewayService.ProviderSettingsLookup}.
     */
    @Bean
    public AiGatewayService.ProviderSettingsLookup providerSettingsLookup(
            EntityManagerFactory entityManagers) {

        return application -> new JpaProviderSettingsSource(entityManagers, application);
    }

    // ── The schema ───────────────────────────────────────────────────────────────

    /**
     * The library's own tables, in the library's own history.
     *
     * <p>⚠️ <strong>A separate history table is not tidiness, it is the only thing that works.</strong>
     * The library's migrations start at {@code V000001} and so do this service's; sharing
     * {@code flyway_schema_history} would collide on the version number and fail on the checksum.
     * Each set records itself where nothing else writes.
     */
    @Bean(name = AiMigrations.MIGRATOR_BEAN_NAME)
    public InitializingBean aiFlywayMigrator(DataSource dataSource) {
        return () -> {
            AiDialect dialect  = AiDialect.resolve(dataSource);
            String    location = AiMigrations.locationFor(dialect);

            MigrateResult result = Flyway.configure()
                    .dataSource(dataSource)
                    .locations(location)
                    .table(AiMigrations.HISTORY_TABLE)
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .validateOnMigrate(true)
                    .load()
                    .migrate();

            LOGGER.info("AI schema at {} ({}) — {} migration(s) applied, now at version {}",
                    location, AiMigrations.HISTORY_TABLE,
                    result.migrationsExecuted, result.targetSchemaVersion);
        };
    }

    /**
     * ⚠️ <strong>Ordering, and the failure without it is silent until the first query.</strong>
     * Hibernate validates against whatever tables exist when it builds, and Spring Boot already orders
     * the entity manager after {@code flywayInitializer}. Hanging the AI migrator off that same bean
     * puts it in the same place in the order without this file having to know where the entity manager
     * is built. Without it, {@code ddl-auto: validate} meets three tables that do not exist yet.
     */
    @Bean
    public static BeanFactoryPostProcessor aiMigrationsRunFirst() {
        return beanFactory -> {
            if (!beanFactory.containsBeanDefinition(PRODUCT_FLYWAY_INITIALIZER)) {
                return;
            }

            BeanDefinition initializer = beanFactory.getBeanDefinition(PRODUCT_FLYWAY_INITIALIZER);
            List<String>   dependsOn   = new ArrayList<>();

            if (initializer.getDependsOn() != null) {
                dependsOn.addAll(Arrays.asList(initializer.getDependsOn()));
            }

            if (!dependsOn.contains(AiMigrations.MIGRATOR_BEAN_NAME)) {
                dependsOn.add(AiMigrations.MIGRATOR_BEAN_NAME);
                initializer.setDependsOn(dependsOn.toArray(String[]::new));
            }
        };
    }
}
