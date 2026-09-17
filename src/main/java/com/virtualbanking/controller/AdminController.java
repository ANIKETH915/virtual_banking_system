package com.virtualbanking.controller;

import com.virtualbanking.dto.ApiResponse;
import com.virtualbanking.dto.CardResponse;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.dto.UserProfileResponse;
import com.virtualbanking.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/admin", "/admin"})
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserProfileResponse>>> getUsers(
            @RequestParam(value = "minBalance", required = false) BigDecimal minBalance,
            @RequestParam(value = "maxBalance", required = false) BigDecimal maxBalance) {
        List<UserProfileResponse> users = adminService.getUsers(minBalance, maxBalance);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", users));
    }

    @PutMapping("/users/{username}/status")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateUserStatus(
            @PathVariable("username") String username,
            @RequestBody Map<String, String> body) {
        String status = body != null ? body.get("status") : null;
        UserProfileResponse updated = adminService.updateUserStatus(username, status);
        return ResponseEntity.ok(ApiResponse.success("Account status updated to " + updated.getStatus(), updated));
    }

    @GetMapping("/users/{username}/card")
    public ResponseEntity<ApiResponse<CardResponse>> getUserCard(@PathVariable("username") String username) {
        CardResponse card = adminService.getUserCard(username);
        return ResponseEntity.ok(ApiResponse.success("Card retrieved successfully", card));
    }

    @PutMapping("/users/{username}/card/freeze")
    public ResponseEntity<ApiResponse<CardResponse>> toggleUserCardFreeze(@PathVariable("username") String username) {
        CardResponse card = adminService.toggleUserCardFreeze(username);
        String msg = Boolean.TRUE.equals(card.getIsFrozen()) ? "Card frozen successfully" : "Card unfrozen successfully";
        return ResponseEntity.ok(ApiResponse.success(msg, card));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<TransactionResponse>>> getTransactions() {
        List<TransactionResponse> transactions = adminService.getTransactions();
        return ResponseEntity.ok(ApiResponse.success("Transactions retrieved successfully", transactions));
    }
}
