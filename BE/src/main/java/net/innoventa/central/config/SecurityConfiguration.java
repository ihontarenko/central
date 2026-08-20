package net.innoventa.central.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.oauth2.resource.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collections;
import java.util.List;

/**
 * Resource-server-only security: this service never mints tokens, it validates the ones issued by
 * the Identity service. Unlike Innoventa/BE and Moneta/BE — each of which only ever validates
 * tokens minted for themselves, a strict single-value {@code aud} match — Innoventa Central is
 * called by multiple products' frontends using tokens they already hold from their own Identity
 * logins, so {@code jwtDecoder} below accepts a token whose {@code aud} claim contains ANY entry
 * from the configurable {@code innoventa-central.security.accepted-audiences} allow-list, not just
 * one fixed value. A third product joining the workspace later is one config line, not a code
 * change.
 * <p>
 * {@code /api/admin/**} is narrower than that: only Central's own frontend ever calls it (Moneta and
 * Innoventa only ever call the public {@code /api/translations} read endpoint and the
 * {@code /api/ai/converse} gateway pass-through), so it requires the token's {@code aud} to
 * specifically contain {@code innoventa_central}, not just any accepted audience. This closes a real
 * gap that existed here: any accepted-audience token — including an ordinary Moneta end user's own
 * browser token — used to be able to reach {@code /api/admin/ai/providers}, which could rewrite the
 * active provider's {@code apiUrl} while leaving its {@code apiKey} untouched (the update flow never
 * requires a resupplied key), redirecting the next {@code /api/ai/converse} call's real provider key
 * to an attacker-controlled endpoint.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {

    private static final String CENTRAL_AUDIENCE = "innoventa_central";

    @Value("#{'${innoventa-central.security.accepted-audiences}'.split(',')}")
    private List<String> acceptedAudiences;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/api/admin/**").access(requireCentralAudience())
                // Bundled React shell (built into src/main/resources/static by the
                // frontend-maven-plugin) plus its client-side routes — served without a token so the
                // SPA can boot and run its own OIDC sign-in; SinglePageApplicationController forwards
                // the deep routes to index.html. The shell's own /api/** calls stay authenticated.
                .requestMatchers("/", "/index.html", "/assets/**", "/favicon.ico", "/favicon.svg", "/vite.svg")
                .permitAll()
                .requestMatchers("/dashboard", "/translations", "/ai-providers", "/settings/**")
                .permitAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> {}));

        return httpSecurity.build();
    }

    private AuthorizationManager<RequestAuthorizationContext> requireCentralAudience() {
        return (authentication, context) -> {
            boolean granted = authentication.get().getPrincipal() instanceof Jwt jwt
                && jwt.getAudience().contains(CENTRAL_AUDIENCE);
            return new AuthorizationDecision(granted);
        };
    }

    @Bean
    JwtDecoder jwtDecoder(OAuth2ResourceServerProperties resourceServerProperties) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder
            .withJwkSetUri(resourceServerProperties.getJwt().getJwkSetUri())
            .build();

        List<String> requiredAudiences = acceptedAudiences.stream()
            .map(String::trim)
            .filter(audience -> !audience.isEmpty())
            .toList();

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> Collections.disjoint(jwt.getAudience(), requiredAudiences)
            ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                "Token audience must contain one of " + requiredAudiences, null))
            : OAuth2TokenValidatorResult.success();

        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), audienceValidator));

        return jwtDecoder;
    }

}
