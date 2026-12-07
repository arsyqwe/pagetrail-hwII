package com.group6.pagetrail.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: lets the UI call the API from another domain (UI on Netlify, API on Render).
 * Allowed origins come from pagetrail.cors-origins (env CORS_ORIGINS), e.g. "https://pagetrail.netlify.app".
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final LibraryProperties props;

    public WebConfig(LibraryProperties props) {
        this.props = props;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = props.corsOrigins() == null || props.corsOrigins().isEmpty()
                ? new String[]{"*"} : props.corsOrigins().toArray(String[]::new);
        registry.addMapping("/api/**")
                .allowedOriginPatterns(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
