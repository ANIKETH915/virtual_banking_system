package com.virtualbanking.controller;

import com.virtualbanking.dto.*;
import com.virtualbanking.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public ResponseEntity<ApiResponse<AccountResponse>> getAccount(Authentication authentication) {
        AccountResponse account = accountService.getAccountDetails(authentication.getName());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, no-cache, must-revalidate")
                .header("Pragma", "no-cache")
                .body(ApiResponse.success("Account details retrieved successfully", account));
    }

    @PostMapping("/deposit")
    public ResponseEntity<ApiResponse<TransactionResponse>> deposit(
            Authentication authentication,
            @Valid @RequestBody DepositRequest request) {
        TransactionResponse tx = accountService.deposit(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Deposit successful", tx));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<ApiResponse<TransactionResponse>> withdraw(
            Authentication authentication,
            @Valid @RequestBody WithdrawRequest request) {
        TransactionResponse tx = accountService.withdraw(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal successful", tx));
    }

    @PutMapping({"/freeze", "/status/freeze"})
    public ResponseEntity<ApiResponse<AccountResponse>> freezeAccountPut(Authentication authentication) {
        AccountResponse response = accountService.freezeAccount(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Account frozen successfully", response));
    }

    @PostMapping("/freeze")
    public ResponseEntity<ApiResponse<AccountResponse>> freezeAccountPost(Authentication authentication) {
        AccountResponse response = accountService.freezeAccount(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Account frozen successfully", response));
    }

    @PutMapping({"/unfreeze", "/status/unfreeze"})
    public ResponseEntity<ApiResponse<AccountResponse>> unfreezeAccountPut(Authentication authentication) {
        AccountResponse response = accountService.unfreezeAccount(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Account unfrozen successfully", response));
    }

    @PostMapping("/unfreeze")
    public ResponseEntity<ApiResponse<AccountResponse>> unfreezeAccountPost(Authentication authentication) {
        AccountResponse response = accountService.unfreezeAccount(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Account unfrozen successfully", response));
    }
}
