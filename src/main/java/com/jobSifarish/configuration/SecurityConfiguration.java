package com.jobSifarish.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobSifarish.dto.response.ApiResponse;
import com.jobSifarish.filters.IpRateLimitFilter;
import com.jobSifarish.filters.JwtRequestFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@EnableWebSecurity
@Configuration
public class SecurityConfiguration {

    @Autowired
    private JwtRequestFilter jwtRequestFilter;

    @Autowired
    private IpRateLimitFilter ipRateLimitFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setContentType("application/json;charset=UTF-8");
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.getWriter().write(objectMapper.writeValueAsString(
                                    ApiResponse.error(401, "Full authentication is required to access this resource")
                            ));
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setContentType("application/json;charset=UTF-8");
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.getWriter().write(objectMapper.writeValueAsString(
                                    ApiResponse.error(403, accessDeniedException.getMessage() != null ? accessDeniedException.getMessage() : "Access is denied")
                            ));
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        // WebSocket endpoints, Static Testing Studios & Google OAuth Flow
                        .requestMatchers("/jobsifarish/ws/**", "/jobsifarish/ws", "/chat.html", "/mentorship.html", "/mentor.html", "/learner.html", "/api/google/oauth/**").permitAll()
                        // Error dispatcher
                        .requestMatchers("/error").permitAll()
                        // Swagger & API Docs (User and Admin)
                        .requestMatchers(
                                "/swagger-ui/**", "/swagger-ui.html", "/swagger-admin", "/admin/swagger",
                                "/v3/api-docs", "/v3/api-docs/**", "/swagger-resources/**", "/webjars/**"
                        ).permitAll()
                        // Public user, auth, admin auth & webhook endpoints
                        .requestMatchers(
                                "/api/admin/auth/**",
                                "/api/user/auth/**", "/api/auth/**", "/api/login", "/api/signup", "/api/validateEmail", "/api/user/email/**", "/api/hi",
                                "/api/getAllJobs", "/api/searchJobByLocationTitle",
                                "/api/getFilterList", "/api/viewJob", "/api/job/viewJob", "/api/job/getFilterList",
                                "/api/getAdvJobSearchData", "/api/job/getAdvJobSearchData", "/api/globalSearch",
                                "/api/viewUserProfile", "/api/getSkillList", "/api/saveSkill", "/api/deleteSkill",
                                "/api/getPostedJobByUser", "/api/job/getPostedJobByUser", "/api/getSuggestedUserList", "/api/contactUs",
                                "/api/password/forgot/**", "/api/user/password/forgot/**", "/api/payment/**", "/api/webhooks/**"
                        ).permitAll()
                        // Public Job search, suggestions, and public job viewing
                        .requestMatchers(HttpMethod.GET, "/api/job/search", "/api/job/{jobId}", "/api/job/suggestions").permitAll()
                        // Admin endpoints
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // All other requests require authentication
                        .anyRequest().authenticated()
                )
                .addFilterBefore(ipRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtRequestFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        final CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(Arrays.asList("Authorization", "Content-Type", "Upgrade", "Connection", "Sec-WebSocket-Accept"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
