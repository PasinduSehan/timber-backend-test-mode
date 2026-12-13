package com.timber_backend.timbermanagement.config;

import com.timber_backend.timbermanagement.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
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

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults()) // පහළ තියෙන CorsConfigurationSource bean එක enable කරනවා
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public endpoints (Login සහ Swagger UI)
                .requestMatchers("/api/auth/login", "/swagger-ui/**", "/v3/api-docs/**").permitAll()

                // User management endpoints (Register, List Users, Delete User) ADMIN ට විතරයි
                .requestMatchers("/api/auth/register", "/api/auth/users/**").hasRole("ADMIN")

                // GET, POST, PUT, PATCH: ADMIN සහ YARD_MANAGER දෙගොල්ලන්ටම පුළුවන්
                .requestMatchers(HttpMethod.GET, "/api/timber/**").hasAnyRole("ADMIN", "YARD_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/timber/**").hasAnyRole("ADMIN", "YARD_MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/timber/**").hasAnyRole("ADMIN", "YARD_MANAGER")
                .requestMatchers(HttpMethod.PATCH, "/api/timber/**").hasAnyRole("ADMIN", "YARD_MANAGER")

                // DELETE: ADMIN ට විතරයි
                .requestMatchers(HttpMethod.DELETE, "/api/timber/**").hasRole("ADMIN")

                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Next.js  සහ Vite  dev servers වලට allow කරන්න
       configuration.setAllowedOrigins(List.of(allowedOrigins.split(",")));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Value("${app.cors.allowed-origins}")
private String allowedOrigins;


}

