package com.stackict.exams.config;

import java.io.IOException;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the built React app (in production the Spring Boot jar embeds frontend/dist
 * under classpath:/static/). Real static files are served as-is; any other path that
 * isn't an /api call falls back to index.html so the client-side router (BrowserRouter)
 * can handle deep links and page refreshes (e.g. /teacher/people, /student/results).
 *
 * In dev this is inert — the Vite dev server serves the frontend and proxies /api.
 */
@Component
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested; // a real static asset (js/css/svg/index.html)
                        }
                        // Never hijack API routes — let them 404 through the controllers.
                        if (resourcePath.startsWith("api/")) {
                            return null;
                        }
                        // SPA client route -> hand back index.html.
                        Resource index = new ClassPathResource("/static/index.html");
                        return index.exists() ? index : null;
                    }
                });
    }
}
