package com.virtualbanking.service;

import com.virtualbanking.dto.CardResponse;
import com.virtualbanking.dto.UserProfileResponse;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.User;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.ResourceNotFoundException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final CardService cardService;

    public AdminService(UserRepository userRepository,
                        AccountRepository accountRepository,
                        TransactionRepository transactionRepository) {
        this(userRepository, accountRepository, transactionRepository, null);
    }

    @Autowired
    public AdminService(UserRepository userRepository,
                        AccountRepository accountRepository,
                        TransactionRepository transactionRepository,
                        CardService cardService) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.cardService = cardService;
    }

    // Delegates to CardService.getCardResponse(), which may lazily create and save a Card; must not be readOnly.
    @Transactional
    public CardResponse getUserCard(String username) {
        if (cardService == null) {
            throw new IllegalStateException("CardService is not configured");
        }
        return cardService.getCardResponse(username);
    }

    @Transactional
    public CardResponse toggleUserCardFreeze(String username) {
        if (cardService == null) {
            throw new IllegalStateException("CardService is not configured");
        }
        return cardService.toggleFreeze(username);
    }

    @Transactional(readOnly = true)
    public List<UserProfileResponse> getUsers(BigDecimal minBalance, BigDecimal maxBalance) {
        List<User> users;
        if (minBalance != null || maxBalance != null) {
            BigDecimal min = minBalance != null ? minBalance : BigDecimal.ZERO;
            BigDecimal max = maxBalance != null ? maxBalance : new BigDecimal("999999999999.99");
            users = userRepository.findUsersByBalanceRange(min, max);
        } else {
            users = userRepository.findAll();
        }

        return users.stream()
                .map(user -> UserProfileResponse.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .phone(user.getPhone())
                        .email(user.getEmail())
                        .gender(user.getGender())
                        .role(user.getRole().name())
                        .accountNumber(user.getAccount() != null ? user.getAccount().getAccountNumber() : "N/A")
                        .balance(user.getAccount() != null ? user.getAccount().getBalance() : BigDecimal.ZERO)
                        .withdrawalLimit(user.getAccount() != null ? user.getAccount().getWithdrawalLimit() : BigDecimal.ZERO)
                        .createdAt(user.getCreatedAt())
                        .status(user.getAccount() != null ? user.getAccount().getStatus() : null)
                        .freezeSource(user.getAccount() != null ? user.getAccount().getFreezeSource() : null)
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public UserProfileResponse updateUserStatus(String username, String status) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        Account account = user.getAccount();
        if (account == null) {
            throw new ResourceNotFoundException("Account not found for user: " + username);
        }
        String upperStatus = status != null ? status.trim().toUpperCase() : "ACTIVE";
        if (!"ACTIVE".equals(upperStatus) && !"CLOSED".equals(upperStatus) && !"FROZEN".equals(upperStatus)) {
            throw new InvalidTransactionException("Invalid status: " + status + ". Must be ACTIVE, FROZEN, or CLOSED.");
        }
        account.setStatus(upperStatus);
        if ("FROZEN".equals(upperStatus)) {
            account.setFreezeSource("ADMIN");
        } else {
            account.setFreezeSource(null);
        }
        Account savedAccount = accountRepository.save(account);

        return UserProfileResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .phone(user.getPhone())
                .email(user.getEmail())
                .gender(user.getGender())
                .role(user.getRole().name())
                .accountNumber(savedAccount.getAccountNumber())
                .balance(savedAccount.getBalance())
                .withdrawalLimit(savedAccount.getWithdrawalLimit())
                .createdAt(user.getCreatedAt())
                .status(savedAccount.getStatus())
                .freezeSource(savedAccount.getFreezeSource())
                .build();
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions() {
        return transactionRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(this::toTransactionResponse)
                .collect(Collectors.toList());
    }

    private TransactionResponse toTransactionResponse(Transaction tx) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .transactionRef(tx.getTransactionRef())
                .username(tx.getUsername())
                .description(tx.getDescription())
                .amount(tx.getAmount())
                .balance(tx.getBalance())
                .type(tx.getType())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
