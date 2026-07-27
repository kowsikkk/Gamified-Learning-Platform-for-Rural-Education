package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.LoginRequest;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, String>>> login(@Valid @RequestBody LoginRequest req) {
        Map<String, String> result = authService.login(req);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", result));
    }
}
