package com.virtualbanking.controller;

import com.virtualbanking.dto.ApiResponse;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.dto.TransferRequest;
import com.virtualbanking.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/transfers", "/api/payments"})
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    public ResponseEntity<ApiResponse<TransactionResponse>> transfer(
            Authentication authentication,
            @Valid @RequestBody TransferRequest request) {
        TransactionResponse tx = transferService.transfer(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Fund transfer successful", tx));
    }
}
