package com.ankitool.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Global CORS configuration.
// /api/**    → allowed from the React dev server (http://localhost:3000)
// /render/** → also allowed from "null" origin because Anki's WebKit webview
//              sends Origin: null for local file requests
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:3000")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS");

        registry.addMapping("/render/**")
                .allowedOrigins("http://localhost:3000", "null")
                .allowedMethods("GET", "OPTIONS");
    }
}
