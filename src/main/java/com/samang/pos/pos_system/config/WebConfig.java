package com.samang.pos.pos_system.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// CORS is configured in SecurityConfig (pos.security.allowed-origins).
// No @EnableWebMvc: it would switch off Spring Boot's defaults, including serving the web app from /static.
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }
}
