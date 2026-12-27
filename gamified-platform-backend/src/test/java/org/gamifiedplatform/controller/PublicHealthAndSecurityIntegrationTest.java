package org.gamifiedplatform.controller;

import org.gamifiedplatform.config.SecurityConfig;
import org.gamifiedplatform.exception.GlobalExceptionHandler;
import org.gamifiedplatform.jwt.JwtFilter;
import org.gamifiedplatform.jwt.JwtUtil;
import org.gamifiedplatform.service.CertificateService;
import org.gamifiedplatform.service.DatabaseReadinessService;
import org.gamifiedplatform.service.ParentAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {PublicController.class})
@Import({SecurityConfig.class, JwtFilter.class, JwtUtil.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=test-only-jwt-secret-key-with-more-than-32-characters-12345",
        "jwt.expiration=86400000"
})
class PublicHealthAndSecurityIntegrationTest {

    private static final String PRODUCTION_ORIGIN = "https://eduquest-kk.vercel.app";
    private static final String RETIRED_PRODUCTION_ORIGIN = "https://eduquest-frontend-vert.vercel.app";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CertificateService certificateService;

    @MockBean
    private ParentAccountService parentAccountService;

    @MockBean
    private DatabaseReadinessService databaseReadinessService;

    @Test
    void healthEndpoint_ReturnsUpWithoutAuthAndNoStoreHeader() throws Exception {
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void readyEndpoint_Returns200WhenDatabaseUp() throws Exception {
        when(databaseReadinessService.isReady()).thenReturn(true);

        mockMvc.perform(get("/api/public/health/ready"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("EduQuest"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void readyEndpoint_Returns503WithoutLeakingDetailsWhenDatabaseDown() throws Exception {
        when(databaseReadinessService.isReady()).thenReturn(false);

        mockMvc.perform(get("/api/public/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.service").value("EduQuest"))
                .andExpect(jsonPath("$.database").value("DOWN"))
                .andExpect(content().string(not(containsString("jdbc"))))
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void rootGet_Returns404WithoutWeakeningAuthorization() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsDefaultProductionAndLocalhostOrigins() throws Exception {
        mockMvc.perform(get("/api/public/health")
                        .header("Origin", PRODUCTION_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", PRODUCTION_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(options("/api/public/health/ready")
                        .header("Origin", PRODUCTION_ORIGIN)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", PRODUCTION_ORIGIN));

        mockMvc.perform(options("/api/public/health/ready")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));

        mockMvc.perform(options("/api/public/health/ready")
                        .header("Origin", "http://localhost:3001")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3001"));
    }

    @Test
    void corsRejectsRetiredProductionAndUntrustedOrigins() throws Exception {
        mockMvc.perform(get("/api/public/health")
                        .header("Origin", RETIRED_PRODUCTION_ORIGIN))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        mockMvc.perform(options("/api/public/health/ready")
                        .header("Origin", RETIRED_PRODUCTION_ORIGIN)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        mockMvc.perform(get("/api/public/health")
                        .header("Origin", "https://untrusted.example.com"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void parseAllowedOrigins_NormalizesAndRejectsWildcards() {
        assertEquals(
                List.of(PRODUCTION_ORIGIN, "http://localhost:3000", "http://localhost:3001"),
                SecurityConfig.parseAllowedOrigins(null)
        );
        assertEquals(
                List.of(PRODUCTION_ORIGIN, "http://localhost:3000", "http://localhost:3001"),
                SecurityConfig.parseAllowedOrigins("   ")
        );
        assertEquals(
                List.of(PRODUCTION_ORIGIN, "http://localhost:3000"),
                SecurityConfig.parseAllowedOrigins(
                        "  " + PRODUCTION_ORIGIN + "/// , , http://localhost:3000/ , " + PRODUCTION_ORIGIN + "  "
                )
        );

        assertThrows(IllegalArgumentException.class, () -> SecurityConfig.parseAllowedOrigins("*"));
        assertThrows(IllegalArgumentException.class, () -> SecurityConfig.parseAllowedOrigins("https://*.vercel.app"));
        assertThrows(IllegalArgumentException.class, () -> SecurityConfig.parseAllowedOrigins(
                PRODUCTION_ORIGIN + ", https://*"
        ));
    }

    @Test
    void protectedEndpointsStillRequireAuthentication() throws Exception {
        mockMvc.perform(get("/student/profile"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/teacher/courses"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/parent/children"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/unknown/path"))
                .andExpect(status().isUnauthorized());
    }
}
