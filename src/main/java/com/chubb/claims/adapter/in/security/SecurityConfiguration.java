package com.chubb.claims.adapter.in.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

@Configuration
public class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder,
            @Value("${CLAIMANT_USERNAME:claimant@example.com}") String claimant,
            @Value("${CLAIMANT_PASSWORD:}") String claimantPassword,
            @Value("${OFFICER_USERNAME:officer@example.com}") String officer,
            @Value("${OFFICER_PASSWORD:}") String officerPassword,
            @Value("${MANAGER_USERNAME:manager@example.com}") String manager,
            @Value("${MANAGER_PASSWORD:}") String managerPassword) {
        return new InMemoryUserDetailsManager(
                user(claimant, claimantPassword, "CLAIMANT", encoder),
                user(officer, officerPassword, "CLAIMS_OFFICER", encoder),
                user(manager, managerPassword, "CLAIMS_MANAGER", encoder));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${claims.security.require-https:false}") boolean requireHttps) throws Exception {
        HttpSecurity secured = http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(request -> {
                    CorsConfiguration config = new CorsConfiguration();
                    config.setAllowedOrigins(List.of("http://localhost:3000"));
                    config.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
                    config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
                    return config;
                }))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims").hasRole("CLAIMANT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims/*/information").hasRole("CLAIMANT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims/*/pickup").hasRole("CLAIMS_OFFICER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims/*/assignment").hasRole("CLAIMS_MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims/*/review", "/api/v1/claims/*/information-requests",
                                "/api/v1/claims/*/decisions", "/api/v1/claims/*/settlement")
                        .hasAnyRole("CLAIMS_OFFICER", "CLAIMS_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/claims")
                        .hasAnyRole("CLAIMS_OFFICER", "CLAIMS_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/claims/*", "/api/v1/claims/*/activities")
                        .hasAnyRole("CLAIMANT", "CLAIMS_OFFICER", "CLAIMS_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/workload")
                        .hasAnyRole("CLAIMS_OFFICER", "CLAIMS_MANAGER")
                        .anyRequest().denyAll());
        if (requireHttps) {
            secured.requiresChannel(channel -> channel.anyRequest().requiresSecure());
        }
        return secured.httpBasic(Customizer.withDefaults()).build();
    }

    private UserDetails user(String username, String password, String role, PasswordEncoder encoder) {
        if (password.isBlank()) {
            throw new IllegalStateException("Configure a non-empty password for " + role + " using environment variables");
        }
        return User.withUsername(username).password(encoder.encode(password)).roles(role).build();
    }
}
