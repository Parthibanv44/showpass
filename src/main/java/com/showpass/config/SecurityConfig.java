
package com.showpass.config;

import com.showpass.security.JwtAuthenticationFilter;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/v1/health",
                                "/actuator/health",
                                "/actuator/health/**",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/users",
                                "/api/v1/auth/login"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/events").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/events").hasRole("ORGANIZER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/events/my").hasRole("ORGANIZER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/venues/city/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/venues/my").hasRole("ORGANIZER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/venues/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/venues").hasRole("ORGANIZER")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/events/*/ticket-types"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/events/*/ticket-types"
                        ).hasRole("ORGANIZER")
                        .requestMatchers("/api/v1/reservations/**")
                        .hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/orders/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/payments/**").hasRole("CUSTOMER")
                                // Customer ticket endpoints
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/tickets/my",
                                        "/api/v1/tickets/*",
                                        "/api/v1/tickets/*/qr"
                                ).hasRole("CUSTOMER")

// Organizer and admin check-in endpoint
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/tickets/check-in"
                                ).hasAnyRole("ORGANIZER", "ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)
                        )
                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
