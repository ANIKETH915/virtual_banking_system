package com.virtualbanking.controller;

import com.virtualbanking.dto.ApiResponse;
import com.virtualbanking.dto.CardResponse;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.User;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.service.CardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final CardService cardService;

    public SearchController(TransactionRepository transactionRepository,
                            UserRepository userRepository,
                            CardService cardService) {
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.cardService = cardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> search(
            Authentication auth,
            @RequestParam(name = "q", defaultValue = "") String query) {

        String username = auth.getName();
        String cleanQuery = query.trim().toLowerCase();

        Map<String, Object> response = new HashMap<>();

        if (cleanQuery.isEmpty()) {
            response.put("transactions", Collections.emptyList());
            response.put("account", null);
            response.put("cards", Collections.emptyList());
            return ResponseEntity.ok(ApiResponse.ok("Empty query", response));
        }

        // 1. Transactions matching query
        List<Transaction> allTx = transactionRepository.findByUsernameOrderByCreatedAtDesc(username);
        List<Map<String, Object>> matchedTx = allTx.stream()
                .filter(t -> (t.getDescription() != null && t.getDescription().toLowerCase().contains(cleanQuery))
                        || (t.getTransactionRef() != null && t.getTransactionRef().toLowerCase().contains(cleanQuery))
                        || (t.getAmount() != null && t.getAmount().toString().contains(cleanQuery))
                        || (t.getType() != null && t.getType().name().toLowerCase().contains(cleanQuery)))
                .limit(8)
                .map(t -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", t.getId());
                    m.put("transactionRef", t.getTransactionRef());
                    m.put("description", t.getDescription());
                    m.put("amount", t.getAmount());
                    m.put("type", t.getType());
                    m.put("createdAt", t.getCreatedAt());
                    return m;
                })
                .collect(Collectors.toList());
        response.put("transactions", matchedTx);

        // 2. Account match
        Optional<User> userOpt = userRepository.findByUsername(username);
        if (userOpt.isPresent() && userOpt.get().getAccount() != null) {
            Account acc = userOpt.get().getAccount();
            if (acc.getAccountNumber().toLowerCase().contains(cleanQuery)
                    || "savings".contains(cleanQuery)
                    || "account".contains(cleanQuery)) {
                Map<String, Object> accMap = new HashMap<>();
                accMap.put("accountNumber", acc.getAccountNumber());
                accMap.put("balance", acc.getBalance());
                accMap.put("status", acc.getStatus());
                response.put("account", accMap);
            } else {
                response.put("account", null);
            }
        } else {
            response.put("account", null);
        }

        // 3. Card match
        try {
            CardResponse card = cardService.getCardResponse(username);
            if (card != null && (card.getMaskedCardNumber().toLowerCase().contains(cleanQuery)
                    || "card".contains(cleanQuery)
                    || "debit".contains(cleanQuery)
                    || (card.getCardHolderName() != null && card.getCardHolderName().toLowerCase().contains(cleanQuery)))) {
                response.put("cards", List.of(card));
            } else {
                response.put("cards", Collections.emptyList());
            }
        } catch (Exception e) {
            response.put("cards", Collections.emptyList());
        }

        return ResponseEntity.ok(ApiResponse.ok("Search results retrieved", response));
    }
}
