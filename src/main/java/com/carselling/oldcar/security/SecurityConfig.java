package com.carselling.oldcar.security;

import com.carselling.oldcar.security.jwt.JwtAuthenticationEntryPoint;
import com.carselling.oldcar.security.jwt.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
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
import java.util.stream.Collectors;
import com.carselling.oldcar.security.jwt.JwtTokenProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

/**
 * Comprehensive Spring Security Configuration
 * Configures authentication, authorization, CORS, and JWT security
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:8080,https://*.wheeldeals.co.in,https://wheeldeals.co.in}")
    private String corsAllowedOrigins;

    @Value("${app.cors.allowed-methods:GET,POST,PUT,DELETE,PATCH,OPTIONS}")
    private String corsAllowedMethods;

    @Value("${app.cors.allowed-headers:*}")
    private String corsAllowedHeaders;

    @Value("${app.cors.allow-credentials:true}")
    private boolean corsAllowCredentials;

    @Value("${app.cors.max-age:3600}")
    private long corsMaxAge;

    @Value("${app.security.expose-swagger:false}")
    private boolean exposeSwagger;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
            JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        http
                // Disable CSRF for REST API
                .csrf(AbstractHttpConfigurer::disable)

                // Configure CORS
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Configure frame options for development (remove in production if not needed)
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .contentTypeOptions(contentTypeOptions -> {
                        })
                        .httpStrictTransportSecurity(hstsConfig -> hstsConfig
                                .maxAgeInSeconds(31536000)
                                .includeSubDomains(true)))

                // Configure session management (stateless for JWT)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Configure authentication entry point
                .exceptionHandling(exception -> exception.authenticationEntryPoint(jwtAuthenticationEntryPoint))

                // Configure authorization rules
                .authorizeHttpRequests(authz -> authz
                        // =====================================================
                        // PUBLIC ENDPOINTS
                        // =====================================================

                        // Core Public Routes
                        .requestMatchers("/").permitAll()
                        .requestMatchers("/favicon.ico", "/error").permitAll()
                        .requestMatchers("/static/**", "/public/**").permitAll()

                        // Authenticated auth endpoints (MUST come before /api/auth/** permitAll)
                        .requestMatchers(HttpMethod.POST, "/api/auth/change-password").authenticated()

                        // Authentication (Login, Register, OTP)
                        .requestMatchers("/api/auth/**").permitAll()

                        // WebSocket & System
                        .requestMatchers("/ws/**", "/ws-native/**").permitAll()
                        // Actuator base-path is /management (see application-prod.yml)
                        // Only expose the health endpoint publicly; everything else requires ADMIN
                        .requestMatchers("/management/health").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-resources/**")
                        .access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(
                                exposeSwagger || (authentication.get() != null
                                        && authentication.get().getAuthorities().stream()
                                                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))))

                        // Search API is public
                        .requestMatchers("/api/search/**").permitAll()
                        .requestMatchers("/graphql").permitAll()

                        // Mobile App Public Lifecycle Endpoints
                        .requestMatchers("/api/v1/mobile/version-check", "/api/v1/mobile/config")
                        .permitAll()

                        // =====================================================
                        // PROTECTED ENDPOINTS (Require Auth)
                        // Note: Order matters! More specific rules must come BEFORE general rules
                        // =====================================================

                        // User Profile
                        .requestMatchers("/api/user/**").authenticated()

                        // Dealer Specific Actions - MUST BE BEFORE /api/cars/** permitAll
                        .requestMatchers("/api/cars/dealer/**").hasAnyRole("USER", "DEALER", "ADMIN")
                        .requestMatchers("/api/cars/*/feature").hasAnyRole("DEALER", "ADMIN")
                        .requestMatchers("/api/cars/mycars").hasAnyRole("USER", "DEALER", "ADMIN")

                        // Car Management (Create/Update/Delete) - Requires Role
                        .requestMatchers(HttpMethod.POST, "/api/cars")
                        .hasAnyRole("USER", "DEALER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/cars/*")
                        .hasAnyRole("USER", "DEALER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/cars/*")
                        .hasAnyRole("USER", "DEALER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/cars/*")
                        .hasAnyRole("USER", "DEALER", "ADMIN")

                        // Public Car Viewing & Search - AFTER protected endpoints
                        .requestMatchers(HttpMethod.GET, "/api/cars", "/api/cars/*", "/api/cars/**")
                        .permitAll()

                        // Public Guest Recommendations & Car Interaction Tracking
                        .requestMatchers(HttpMethod.POST, "/api/recommendations/guest").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/similar/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/cars/*/stats", "/api/cars/*/view",
                                "/api/cars/*/share", "/api/cars/events").permitAll()

                        // Admin Only
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // /management/health is already permitted above; all other management endpoints require ADMIN
                        .requestMatchers("/management/**").hasRole("ADMIN")

                        // Communication
                        .requestMatchers("/api/chat/**").authenticated()

                        // Media & File Upload APIs
                        .requestMatchers("/api/media/**").authenticated()
                        .requestMatchers("/api/files/**").authenticated()

                        // Observability (Admin Only)

                        // Fallback: Secure everything else
                        .anyRequest().authenticated());

        // Add JWT authentication filter
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService userDetailsService) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtTokenProvider tokenProvider,
            CustomUserDetailsService userDetailsService) {
        return new JwtAuthenticationFilter(tokenProvider, userDetailsService);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // Default strength 10 for user passwords
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        if (corsAllowedOrigins != null && !corsAllowedOrigins.isBlank()) {
            List<String> origins = Arrays.stream(corsAllowedOrigins.split(","))
                    .map(String::trim)
                    .filter(origin -> !origin.isEmpty())
                    .collect(Collectors.toList());
            if (corsAllowCredentials && origins.contains("*")) {
                throw new IllegalStateException(
                        "CORS wildcard '*' cannot be combined with allow-credentials=true");
            }
            configuration.setAllowedOriginPatterns(origins);
        } else {
            configuration.setAllowedOriginPatterns(List.of());
        }

        if (corsAllowedMethods != null && !corsAllowedMethods.isBlank()) {
            configuration.setAllowedMethods(Arrays.stream(corsAllowedMethods.split(","))
                    .map(String::trim)
                    .filter(method -> !method.isEmpty())
                    .collect(Collectors.toList()));
        } else {
            configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        }

        if (corsAllowedHeaders != null && !corsAllowedHeaders.isBlank()) {
            if ("*".equals(corsAllowedHeaders.trim())) {
                configuration.setAllowedHeaders(List.of("*"));
            } else {
                configuration.setAllowedHeaders(Arrays.stream(corsAllowedHeaders.split(","))
                        .map(String::trim)
                        .filter(header -> !header.isEmpty())
                        .collect(Collectors.toList()));
            }
        } else {
            configuration.setAllowedHeaders(List.of("*"));
        }

        configuration.setExposedHeaders(Arrays.asList(
                "Access-Control-Allow-Origin",
                "Access-Control-Allow-Credentials"));

        configuration.setAllowCredentials(corsAllowCredentials);
        configuration.setMaxAge(corsMaxAge);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    /**
     * Disable automatic servlet registration of JwtAuthenticationFilter.
     * We only want it in the Spring Security filter chain, not as a separate
     * servlet filter.
     */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
