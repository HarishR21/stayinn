package com.stayinn.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class Contract {
    @Bean
    OpenAPI stayInnApi() {
        return new OpenAPI().info(new Info().title("StayInn API").version("v1"))
            .addServersItem(new Server().url("/"));
    }
}
