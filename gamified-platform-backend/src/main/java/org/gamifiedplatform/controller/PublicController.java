package org.gamifiedplatform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.CertificateVerifyResponseDto;
import org.gamifiedplatform.dto.ParentActivationRequest;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.CertificateService;
import org.gamifiedplatform.service.DatabaseReadinessService;
import org.gamifiedplatform.service.ParentAccountService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private static final String SERVICE_NAME = "EduQuest";

    private final CertificateService certificateService;
    private final ParentAccountService parentAccountService;
    private final DatabaseReadinessService databaseReadinessService;

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("status", "UP"));
    }

    @GetMapping("/health/ready")
    public ResponseEntity<Map<String, String>> ready() {
        boolean ready = databaseReadinessService.isReady();
        Map<String, String> body = new LinkedHashMap<>();
        body.put("status", ready ? "UP" : "DOWN");
        body.put("service", SERVICE_NAME);
        body.put("database", ready ? "UP" : "DOWN");
        return ResponseEntity.status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    @GetMapping("/verify-certificate/{code}")
    public ResponseEntity<ApiResponse<CertificateVerifyResponseDto>> verifyCertificate(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.ok("Verification completed", certificateService.verifyCertificate(code)));
    }

    @GetMapping(value = "/verify-certificate/{code}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> verifyCertificateQr(@PathVariable String code) {
        CertificateVerifyResponseDto verification = certificateService.verifyCertificate(code);
        if (!verification.isValid()) {
            return ResponseEntity.notFound().build();
        }
        try {
            byte[] png = certificateService.generateQrCodePng(code, 200);
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(png);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/parent/activate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> activateParent(
            @Valid @RequestBody ParentActivationRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Parent account activated", parentAccountService.activateAccount(req)));
    }

    @PostMapping("/parent/confirm-link")
    public ResponseEntity<ApiResponse<Map<String, Object>>> confirmChildLink(@RequestParam String token) {
        return ResponseEntity.ok(ApiResponse.ok("Child link confirmed", parentAccountService.confirmChildLink(token)));
    }
}
