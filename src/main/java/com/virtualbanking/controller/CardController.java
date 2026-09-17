package com.virtualbanking.controller;

import com.virtualbanking.dto.*;
import com.virtualbanking.service.CardService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CardResponse>> getCard(Authentication auth) {
        CardResponse response = cardService.getCardResponse(auth.getName());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, no-cache, must-revalidate")
                .header("Pragma", "no-cache")
                .body(ApiResponse.ok("Card retrieved successfully", response));
    }

    @PutMapping("/freeze")
    public ResponseEntity<ApiResponse<CardResponse>> toggleFreeze(Authentication auth) {
        CardResponse response = cardService.toggleFreeze(auth.getName());
        String msg = Boolean.TRUE.equals(response.getIsFrozen())
                ? "Card has been frozen"
                : "Card has been unfrozen";
        return ResponseEntity.ok(ApiResponse.ok(msg, response));
    }

    @PutMapping("/controls")
    public ResponseEntity<ApiResponse<CardResponse>> updateControls(
            Authentication auth,
            @RequestBody CardControlsRequest request) {
        CardResponse response = cardService.updateControls(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Card controls updated successfully", response));
    }

    @PostMapping("/reveal")
    public ResponseEntity<ApiResponse<CardDetailsResponse>> revealDetails(
            Authentication auth,
            @Valid @RequestBody PinVerifyRequest request) {
        CardDetailsResponse response = cardService.revealCardDetails(auth.getName(), request.getPin());
        return ResponseEntity.ok(ApiResponse.ok("Card details verified", response));
    }

    @PostMapping({"/pay", "/payment"})
    public ResponseEntity<ApiResponse<TransactionResponse>> processPayment(
            Authentication auth,
            @Valid @RequestBody CardPaymentRequest request) {
        TransactionResponse response = cardService.processCardPayment(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Card payment processed successfully", response));
    }
}
