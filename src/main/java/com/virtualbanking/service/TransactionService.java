package com.virtualbanking.service;

import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.TransactionType;
import com.virtualbanking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions(String username, String typeStr, String searchQuery) {
        String query = (searchQuery != null && !searchQuery.isBlank()) ? searchQuery.trim() : null;
        boolean transferGroup = typeStr != null && "TRANSFER".equalsIgnoreCase(typeStr.trim());

        TransactionType type = null;
        if (!transferGroup && typeStr != null && !typeStr.isBlank()) {
            try {
                type = TransactionType.valueOf(typeStr.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        List<Transaction> transactions;
        if (transferGroup) {
            transactions = transactionRepository.findByUsernameOrderByCreatedAtDesc(username).stream()
                    .filter(tx -> tx.getType() == TransactionType.TRANSFER_SENT
                            || tx.getType() == TransactionType.TRANSFER_RECEIVED)
                    .collect(Collectors.toList());
            if (query != null) {
                String q = query.toLowerCase();
                transactions = transactions.stream()
                        .filter(tx -> tx.getDescription() != null && tx.getDescription().toLowerCase().contains(q))
                        .collect(Collectors.toList());
            }
        } else if (type != null || query != null) {
            transactions = transactionRepository.searchTransactions(username, type, query);
        } else {
            transactions = transactionRepository.findByUsernameOrderByCreatedAtDesc(username);
        }

        return transactions.stream()
                .map(tx -> TransactionResponse.builder()
                        .id(tx.getId())
                        .transactionRef(tx.getTransactionRef())
                        .username(tx.getUsername())
                        .description(tx.getDescription())
                        .amount(tx.getAmount())
                        .balance(tx.getBalance())
                        .type(tx.getType())
                        .createdAt(tx.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }
}
