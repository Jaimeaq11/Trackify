package com.jaime.trackifybackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Mapeamos la URL "/imagenes/perfiles/**" a la carpeta física "uploads"
        registry.addResourceHandler("/imagenes/perfiles/**")
                .addResourceLocations("file:uploads/");
    }
}