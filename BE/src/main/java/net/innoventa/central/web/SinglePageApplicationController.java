package net.innoventa.central.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the React SPA shell for the client-side routes React Router owns. The build output lives
 * under {@code src/main/resources/static} (see {@code Central/UI}'s {@code vite.config.ts}
 * {@code outDir}, written there by the frontend-maven-plugin), so Spring Boot's default static
 * resource handler already serves {@code /} (welcome-page {@code static/index.html}) and
 * {@code /assets/**}; this controller only covers the deep routes with no matching static file, so a
 * hard refresh or shared deep link returns the shell, not a 404. A forward, not a redirect, so the
 * requested path stays intact for React Router. Extend this list — and the matching permit list in
 * {@code SecurityConfiguration} — as new top-level routes are added.
 */
@Controller
public class SinglePageApplicationController {

    @GetMapping({"/dashboard", "/translations", "/ai-providers", "/settings/**"})
    public String forwardToApplicationShell() {
        return "forward:/index.html";
    }

}
