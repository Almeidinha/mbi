package com.msoft.mbi.web.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfiguration {

    @Value("${springdoc.api-docs.enabled:true}")
    private boolean enabled;

    @Bean
    public OpenAPI customOpenAPI(@Value("${server.servlet.context-path:}") String contextPath) {
        return new OpenAPI()
                .addServersItem(new Server().url(contextPath.isBlank() ? "/" : contextPath))
                .info(new Info()
                        .title("MBI API")
                        .description("Business Intelligence backend API documentation")
                        .version("0.0.1-SNAPSHOT"));
    }
}
