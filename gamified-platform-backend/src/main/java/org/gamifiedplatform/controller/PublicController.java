package org.gamifiedplatform.controller;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.CertificateVerifyResponseDto;
import org.gamifiedplatform.response.ApiResponse;
import org.gamifiedplatform.service.CertificateService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private final CertificateService certificateService;

    @GetMapping("/verify-certificate/{code}")
    public ResponseEntity<ApiResponse<CertificateVerifyResponseDto>> verifyCertificate(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.ok("Verification completed", certificateService.verifyCertificate(code)));
    }
}
