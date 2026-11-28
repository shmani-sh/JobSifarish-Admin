package com.jobSifarish.configuration.swagger;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springdoc.core.models.GroupedOpenApi;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.webmvc.ui.SwaggerIndexPageTransformer;
import org.springdoc.webmvc.ui.SwaggerIndexTransformer;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.ResourceTransformerChain;
import org.springframework.web.servlet.resource.TransformedResource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("JobSifarish REST API")
                        .version("1.0.0")
                        .description("Official REST API Documentation for JobSifarish recruitment & networking platform.")
                        .contact(new Contact().name("JobSifarish Team").email("service@jobsifarish.com"))
                        .license(new License().name("Proprietary").url("https://jobsifarish.com")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Enter your JWT token directly or simply call /api/user/auth/login to auto-authenticate!")));
    }

    @Bean
    public GroupedOpenApi userApiGroup() {
        return GroupedOpenApi.builder()
                .group("user")
                .displayName("👤 User Platform")
                .pathsToExclude("/api/admin/**")
                .addOpenApiCustomizer(openApi -> openApi.setTags(List.of(
                        new Tag().name("Authentication").description("Endpoints for user authentication, registration, session, and token management"),
                        new Tag().name("User Profile").description("Endpoints for viewing and updating user profile details, skills, education, experience, achievements, and media"),
                        new Tag().name("User Connections").description("Modern RESTful endpoints for professional networking, invitations, auto-acceptance, and connection feeds"),
                        new Tag().name("Reviews & Ratings").description("Endpoints for permanent write-once user peer ratings, mentor reviews, and feedback"),
                        new Tag().name("Reports & Dispute Resolution").description("Endpoints for reporting user profiles, dispute resolution threads, and report withdrawals"),
                        new Tag().name("Password Management").description("Endpoints for password reset, OTP verification, and password change"),
                        new Tag().name("User Dashboard").description("Endpoints for user dashboard metrics, statistics, and counters"),
                        new Tag().name("Jobs & Recruitment Portal").description("Job postings, searches, bookmarks, and applications"),
                        new Tag().name("Messaging").description("User chat messages, meetings, and history"),
                        new Tag().name("Notifications").description("User activity and header notification counters"),
                        new Tag().name("Payments").description("Razorpay orders, transactions, and payment history"),
                        new Tag().name("Contact Us").description("Public inquiries and customer support queries"),
                        new Tag().name("User - General & Legacy").description("User global search, live sessions, suggestions, and legacy endpoints")
                )))
                .build();
    }

    @Bean
    public GroupedOpenApi adminApiGroup() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("🛠️ Admin Platform")
                .pathsToMatch("/api/admin/**")
                .addOpenApiCustomizer(openApi -> openApi.setTags(List.of(
                        new Tag().name("Admin - Users").description("Admin operations for managing users, reviews, approvals, and reports"),
                        new Tag().name("Admin - Messages").description("Admin operations for viewing platform message logs"),
                        new Tag().name("Admin - Payments").description("Admin operations for managing transactions and payments")
                )))
                .build();
    }

    @Bean
    public SwaggerIndexTransformer swaggerIndexTransformer(
            SwaggerUiConfigProperties swaggerUiConfig,
            SwaggerUiOAuthProperties swaggerUiOAuthProperties,
            SwaggerUiConfigParameters swaggerUiConfigParameters,
            SwaggerWelcomeCommon swaggerWelcomeCommon,
            ObjectMapperProvider objectMapperProvider) {

        return new SwaggerIndexPageTransformer(
                swaggerUiConfig,
                swaggerUiOAuthProperties,
                swaggerUiConfigParameters,
                swaggerWelcomeCommon,
                objectMapperProvider) {

            @Override
            public Resource transform(HttpServletRequest request, Resource resource, ResourceTransformerChain chain)
                    throws IOException {

                Resource baseTransformed = super.transform(request, resource, chain);

                if (resource.getFilename() != null && resource.getFilename().equals("swagger-initializer.js")) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(baseTransformed.getInputStream(), StandardCharsets.UTF_8))) {

                        String content = reader.lines().collect(Collectors.joining("\n"));

                        // Strip out empty URL assignments and configUrl so the requested portal URL is strictly loaded
                        content = content.replace("url: \"\",", "");
                        content = content.replace("url: \"https://petstore.swagger.io/v2/swagger.json\",", "");
                        content = content.replace("\"configUrl\" : \"/v3/api-docs/swagger-config\",", "");
                        content = content.replace("configUrl: \"/v3/api-docs/swagger-config\",", "");

                        String dynamicUrlScript = """
                                    var params = new URLSearchParams(window.location.search);
                                    var initialUrl = params.get('url');
                                    if (!initialUrl) {
                                        if (window.location.pathname.indexOf('admin') !== -1 || window.location.href.indexOf('admin') !== -1) {
                                            initialUrl = '/v3/api-docs/admin';
                                        } else {
                                            initialUrl = '/v3/api-docs/user';
                                        }
                                    }
                                """;

                        String autoAuthInterceptors = """
                                    url: initialUrl,
                                    onComplete: function() {
                                        try {
                                            var savedToken = localStorage.getItem('jobSifarish_jwt');
                                            if (savedToken && window.ui && window.ui.authActions) {
                                                window.ui.authActions.authorize({
                                                    bearerAuth: {
                                                        name: "bearerAuth",
                                                        schema: {
                                                            type: "http",
                                                            scheme: "bearer",
                                                            bearerFormat: "JWT"
                                                        },
                                                        value: savedToken
                                                    }
                                                });
                                                console.log('[JobSifarish Swagger] Restored Bearer authorization on page reload.');
                                            }
                                        } catch (err) {
                                            console.error('[JobSifarish Swagger] Failed to restore token on page reload:', err);
                                        }
                                    },
                                    responseInterceptor: function(response) {
                                        try {
                                            if (response.url && (response.url.indexOf("/login") !== -1 || response.url.indexOf("/refresh-token") !== -1) && response.status === 200) {
                                                var raw = typeof response.data === 'string' ? JSON.parse(response.data) : (response.body || response.data);
                                                var token = null;
                                                if (raw) {
                                                    if (raw.data && (raw.data.token || raw.data.authorizationToken || raw.data.accessToken)) {
                                                        token = raw.data.accessToken || raw.data.token || raw.data.authorizationToken;
                                                    } else if (raw.token || raw.authorizationToken || raw.accessToken) {
                                                        token = raw.accessToken || raw.token || raw.authorizationToken;
                                                    }
                                                }
                                                if (token) {
                                                    localStorage.setItem('jobSifarish_jwt', token);
                                                    console.log('[JobSifarish Swagger] Token captured automatically from /login');
                                                    if (window.ui && window.ui.authActions) {
                                                        window.ui.authActions.authorize({
                                                            bearerAuth: {
                                                                name: "bearerAuth",
                                                                schema: {
                                                                    type: "http",
                                                                    scheme: "bearer",
                                                                    bearerFormat: "JWT"
                                                                },
                                                                value: token
                                                            }
                                                        });
                                                        console.log('[JobSifarish Swagger] Authorize lock updated successfully!');
                                                    }
                                                }
                                            }
                                        } catch (e) {
                                            console.error('[JobSifarish Swagger] Error auto-capturing token:', e);
                                        }
                                        return response;
                                    },
                                    requestInterceptor: function(request) {
                                        var token = localStorage.getItem('jobSifarish_jwt');
                                        if (token && (!request.headers['Authorization'] || request.headers['Authorization'] === '')) {
                                            request.headers['Authorization'] = 'Bearer ' + token;
                                        }
                                        return request;
                                    },
                                """;

                        String modifiedContent = content.replace("window.onload = function() {",
                                "window.onload = function() {\n  " + dynamicUrlScript);
                        modifiedContent = modifiedContent.replace("SwaggerUIBundle({",
                                "SwaggerUIBundle({\n" + autoAuthInterceptors);

                        return new TransformedResource(resource, modifiedContent.getBytes(StandardCharsets.UTF_8));
                    }
                }

                return baseTransformed;
            }
        };
    }
}
