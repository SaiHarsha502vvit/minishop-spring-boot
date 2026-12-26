package com.minishop.config;

import java.util.List;
import java.util.Map;

import com.minishop.dto.ShopDtos.Identity;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenApiCustomizer sessionEndpoints() {
        return api -> {
            api.info(new Info().title("MiniShop API").version("1.0")
                    .description("Same-origin session API. Fetch /api/auth/csrf before any write and again after sign-in or sign-out."));
            Components components = api.getComponents() == null ? new Components() : api.getComponents();
            var identity = ModelConverters.getInstance().resolveAsResolvedSchema(
                    new AnnotatedType(Identity.class).resolveAsRef(true));
            identity.referencedSchemas.forEach(components::addSchemas);
            api.components(components);

            var fields = new ObjectSchema();
            fields.addProperty("email", new StringSchema().format("email"));
            fields.addProperty("password", new StringSchema().format("password"));
            fields.setRequired(List.of("email", "password"));
            var login = new Operation().operationId("login").tags(List.of("auth-controller")).summary("Sign in")
                    .requestBody(new RequestBody().required(true).content(new Content().addMediaType(
                            "application/x-www-form-urlencoded", new MediaType().schema(fields))))
                    .responses(new ApiResponses().addApiResponse("200", new ApiResponse().description("Signed in").content(
                                    new Content().addMediaType("application/json", new MediaType().schema(identity.schema)
                                            .example(Map.of("id", 1, "name", "Demo Customer",
                                                    "email", "customer@minishop.test", "role", "CUSTOMER")))))
                            .addApiResponse("401", new ApiResponse().description("Invalid credentials"))
                            .addApiResponse("403", new ApiResponse().description("Missing or invalid CSRF token")));
            var logout = new Operation().operationId("logout").tags(List.of("auth-controller")).summary("Sign out")
                    .responses(new ApiResponses().addApiResponse("204", new ApiResponse().description("Signed out"))
                            .addApiResponse("401", new ApiResponse().description("No authenticated session"))
                            .addApiResponse("403", new ApiResponse().description("Missing or invalid CSRF token")));
            api.path("/api/auth/login", new PathItem().post(login));
            api.path("/api/auth/logout", new PathItem().post(logout));

            api.getPaths().values().forEach(path -> path.readOperationsMap().forEach((method, operation) -> {
                if (method == PathItem.HttpMethod.POST || method == PathItem.HttpMethod.PUT
                        || method == PathItem.HttpMethod.PATCH || method == PathItem.HttpMethod.DELETE) {
                    operation.addParametersItem(new Parameter().in("header").name("X-CSRF-TOKEN").required(true)
                            .description("Obtain the value from GET /api/auth/csrf using the same session.")
                            .schema(new StringSchema()));
                }
            }));
        };
    }
}
