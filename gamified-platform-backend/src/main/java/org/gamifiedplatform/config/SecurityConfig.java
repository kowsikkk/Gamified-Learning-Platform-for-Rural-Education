package org.gamifiedplatform.config;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.jwt.JwtFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    public static final String DEFAULT_PRODUCTION_FRONTEND_ORIGIN = "https://eduquest-kk.vercel.app";
    public static final List<String> DEFAULT_ALLOWED_ORIGINS = List.of(
            DEFAULT_PRODUCTION_FRONTEND_ORIGIN,
            "http://localhost:3000",
            "http://localhost:3001"
    );
    private static final String DEFAULT_ALLOWED_ORIGINS_VALUE =
            DEFAULT_PRODUCTION_FRONTEND_ORIGIN + ",http://localhost:3000,http://localhost:3001";

    private final JwtFilter jwtFilter;

    @Value("${app.cors.allowed-origins:" + DEFAULT_ALLOWED_ORIGINS_VALUE + "}")
    private String allowedOrigins;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(eh -> eh
                .authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.getWriter().write("{\"success\":false,\"message\":\"Authentication required\",\"data\":null}");
                })
                .accessDeniedHandler((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.getWriter().write("{\"success\":false,\"message\":\"Access denied\",\"data\":null}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                // Public endpoints (GET / returns 404 without weakening auth on other routes)
                .requestMatchers(HttpMethod.GET, "/").permitAll()
                .requestMatchers("/login", "/student/register", "/leaderboard", "/leaderboard/**",
                    "/api/public/**",
                    "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // Admin only
                .requestMatchers("/admin/**").hasRole("ADMIN")
                // Teacher & Admin can read courses/lessons/quiz definitions needed for authoring
                .requestMatchers("/student/lessons/**", "/student/courses", "/student/quiz/**")
                    .hasAnyRole("STUDENT", "TEACHER", "ADMIN")
                // Notifications for all authenticated users
                .requestMatchers("/notifications/**").authenticated()
                // Teacher & Admin endpoints
                .requestMatchers("/teacher/**").hasAnyRole("TEACHER", "ADMIN")
                .requestMatchers("/api/ai/question-generator/**").hasAnyRole("TEACHER", "ADMIN")
                // AI chat history oversight enforces StudentAccessService ownership checks
                .requestMatchers("/api/ai/chat/history/student/**").authenticated()
                .requestMatchers("/api/ai/chat/history/**").hasAnyRole("STUDENT", "ADMIN")
                // Student AI learning assistance & story mode (parents view summaries only)
                .requestMatchers("/api/ai/chat", "/api/ai/story").hasAnyRole("STUDENT", "TEACHER", "ADMIN")
                .requestMatchers("/api/ai/**").authenticated()
                // Recommendations enforce StudentAccessService ownership checks for /{studentId}
                .requestMatchers("/api/recommendation/student/*").authenticated()
                .requestMatchers("/api/recommendation/student").hasAnyRole("STUDENT", "ADMIN")
                .requestMatchers("/api/recommendation/**").authenticated()
                // Student-only & Parent-only endpoints
                .requestMatchers("/student/**").hasAnyRole("STUDENT", "ADMIN")
                .requestMatchers("/parent/**").hasAnyRole("PARENT", "ADMIN")
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = parseAllowedOrigins(allowedOrigins);
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    public static List<String> parseAllowedOrigins(String rawOrigins) {
        if (rawOrigins == null || rawOrigins.isBlank()) {
            return DEFAULT_ALLOWED_ORIGINS;
        }
        List<String> origins = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String entry : rawOrigins.split(",")) {
            String normalized = entry.trim().replaceAll("/+$", "");
            if (normalized.isEmpty()) {
                continue;
            }
            if (normalized.contains("*")) {
                throw new IllegalArgumentException("Wildcard CORS origins are not allowed: " + normalized);
            }
            if (seen.add(normalized)) {
                origins.add(normalized);
            }
        }
        return origins.isEmpty() ? DEFAULT_ALLOWED_ORIGINS : List.copyOf(origins);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }
}
