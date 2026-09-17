package com.virtualbanking.controller;

import com.virtualbanking.dto.ApiResponse;
import com.virtualbanking.dto.PinCreateRequest;
import com.virtualbanking.dto.PinStatusResponse;
import com.virtualbanking.service.TransactionPinService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/pin")
public class TransactionPinController {

    private final TransactionPinService transactionPinService;

    public TransactionPinController(TransactionPinService transactionPinService) {
        this.transactionPinService = transactionPinService;
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<PinStatusResponse>> status(Authentication authentication) {
        PinStatusResponse data = transactionPinService.status(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("PIN status", data));
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<Void>> create(
            Authentication authentication,
            @Valid @RequestBody PinCreateRequest request) {
        transactionPinService.create(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("PIN created"));
    }
}
