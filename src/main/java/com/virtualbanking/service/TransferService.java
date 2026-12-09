package com.virtualbanking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.dto.TransferRequest;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.IdempotencyRecord;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.TransactionType;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InsufficientBalanceException;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.ResourceNotFoundException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.IdempotencyRecordRepository;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionPinService transactionPinService;
    private final NotificationService notificationService;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;
    private final CardService cardService;

    private final java.util.Set<String> inFlightKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final java.util.Map<String, Long> recentTransfers = new java.util.concurrent.ConcurrentHashMap<>();

    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse transfer(String senderUsername, TransferRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Transfer amount must be greater than zero");
        }

        if (request.getRecipient() == null || request.getRecipient().isBlank()) {
            throw new InvalidTransactionException("Recipient identifier cannot be empty");
        }

        // Persistent Database Idempotency verification
        String ikey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : null;

        Optional<IdempotencyRecord> optRec = Optional.empty();
        if (ikey != null) {
            optRec = idempotencyRecordRepository.findByUsernameAndIdempotencyKey(senderUsername, ikey);
            if (optRec.isPresent()) {
                IdempotencyRecord rec = optRec.get();
                if ("COMPLETED".equalsIgnoreCase(rec.getStatus()) && rec.getResponsePayload() != null) {
                    try {
                        return objectMapper.readValue(rec.getResponsePayload(), TransactionResponse.class);
                    } catch (Exception ignored) {
                    }
                }
                if ("PROCESSING".equalsIgnoreCase(rec.getStatus())) {
                    throw new InvalidTransactionException("Transfer is currently being processed. Please do not retry.");
                }
            }

            String flightKey = senderUsername + ":" + ikey;
            if (!inFlightKeys.add(flightKey)) {
                throw new InvalidTransactionException("Transfer is currently being processed. Please do not retry.");
            }
        }

        try {
            // Duplicate rapid double-click protection (within 3 seconds)
            String duplicateKey = senderUsername + ":" + request.getRecipient().trim().toLowerCase() + ":" + request.getAmount();
            Long lastTime = recentTransfers.get(duplicateKey);
            long now = System.currentTimeMillis();
            if (lastTime != null && (now - lastTime) < 3000) {
                throw new InvalidTransactionException("Duplicate transfer request detected. Please wait a few seconds before retrying.");
            }

            User senderUser = userRepository.findByUsername(senderUsername)
                    .orElseThrow(() -> new ResourceNotFoundException("Sender user not found"));

            if (senderUser.getAccount() == null) {
                throw new ResourceNotFoundException("Sender account not found");
            }

            Account unresolvedRecipient = resolveRecipientAccount(request.getRecipient());
            if (senderUser.getUsername().equalsIgnoreCase(unresolvedRecipient.getUser().getUsername())) {
                throw new InvalidTransactionException("Cannot transfer funds to yourself");
            }

            Long senderId = senderUser.getAccount().getId();
            Long recipientId = unresolvedRecipient.getId();

            Account senderAccount;
            Account recipientAccount;
            if (senderId < recipientId) {
                senderAccount = lockAccount(senderId);
                recipientAccount = lockAccount(recipientId);
            } else {
                recipientAccount = lockAccount(recipientId);
                senderAccount = lockAccount(senderId);
            }

            AccountService.validateAccountCanTransact(senderAccount, "Sender account");
            AccountService.validateAccountCanTransact(recipientAccount, "Recipient account");
            cardService.assertCardAllowsFinancialOperations(senderAccount, "Sender account");
            cardService.assertCardAllowsFinancialOperations(recipientAccount, "Recipient account");

            transactionPinService.verify(senderUsername, request.getPin());

            senderUser = senderAccount.getUser();
            User recipientUser = recipientAccount.getUser();

            if (request.getAmount().compareTo(senderAccount.getBalance()) > 0) {
                throw new InsufficientBalanceException("Insufficient balance for transfer");
            }

            // Transfer / Withdrawal limit check
            if (senderAccount.getWithdrawalLimit() != null && request.getAmount().compareTo(senderAccount.getWithdrawalLimit()) > 0) {
                throw new InvalidTransactionException("Transfer limit exceeded (Maximum single limit: ₹" + senderAccount.getWithdrawalLimit() + ")");
            }

        String baseRef = "TRF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String extra = (request.getDescription() != null && !request.getDescription().isBlank())
                ? " (" + request.getDescription() + ")"
                : "";

        BigDecimal senderNewBalance = senderAccount.getBalance().subtract(request.getAmount());
        senderAccount.setBalance(senderNewBalance);
        accountRepository.save(senderAccount);

        Transaction senderTx = Transaction.builder()
                .transactionRef(baseRef + "-S")
                .username(senderUser.getUsername())
                .description("Transfer to " + recipientUser.getUsername() + extra)
                .amount(request.getAmount().negate())
                .balance(senderNewBalance)
                .type(TransactionType.TRANSFER_SENT)
                .account(senderAccount)
                .build();
        Transaction savedSenderTx = transactionRepository.save(senderTx);

        BigDecimal recipientNewBalance = recipientAccount.getBalance().add(request.getAmount());
        recipientAccount.setBalance(recipientNewBalance);
        accountRepository.save(recipientAccount);

        Transaction recipientTx = Transaction.builder()
                .transactionRef(baseRef + "-R")
                .username(recipientUser.getUsername())
                .description("Transfer from " + senderUser.getUsername() + extra)
                .amount(request.getAmount())
                .balance(recipientNewBalance)
                .type(TransactionType.TRANSFER_RECEIVED)
                .account(recipientAccount)
                .build();
        transactionRepository.save(recipientTx);

        notificationService.createNotification(
                senderUser.getUsername(),
                "Transfer Sent",
                "Successfully transferred ₹" + request.getAmount() + " to " + recipientUser.getUsername(),
                "TRANSACTION"
        );
        notificationService.createNotification(
                recipientUser.getUsername(),
                "Funds Received",
                "Received ₹" + request.getAmount() + " from " + senderUser.getUsername(),
                "TRANSACTION"
        );

        TransactionResponse response = TransactionResponse.builder()
                .id(savedSenderTx.getId())
                .transactionRef(savedSenderTx.getTransactionRef())
                .username(savedSenderTx.getUsername())
                .description(savedSenderTx.getDescription())
                .amount(savedSenderTx.getAmount())
                .balance(savedSenderTx.getBalance())
                .type(savedSenderTx.getType())
                .createdAt(savedSenderTx.getCreatedAt())
                .build();

        recentTransfers.put(duplicateKey, now);
        if (ikey != null) {
            try {
                String json = objectMapper.writeValueAsString(response);
                IdempotencyRecord rec = optRec.orElseGet(() -> IdempotencyRecord.builder()
                        .username(senderUsername)
                        .idempotencyKey(ikey)
                        .createdAt(LocalDateTime.now())
                        .build());
                rec.setStatus("COMPLETED");
                rec.setTransactionRef(savedSenderTx.getTransactionRef());
                rec.setResponsePayload(json);
                idempotencyRecordRepository.save(rec);
            } catch (Exception ignored) {
            }
        }
        return response;
    } finally {
        if (ikey != null) {
            inFlightKeys.remove(senderUsername + ":" + ikey);
        }
    }
}

    private Account lockAccount(Long id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private Account resolveRecipientAccount(String raw) {
        String trimmed = raw.trim();
        String compact = trimmed.replaceAll("[\\s-]", "").toUpperCase();

        Optional<User> byUsername = userRepository.findByUsername(trimmed);
        if (byUsername.isEmpty() && !trimmed.equalsIgnoreCase(compact)) {
            byUsername = userRepository.findByUsername(compact);
        }
        if (byUsername.isPresent() && byUsername.get().getAccount() != null) {
            return byUsername.get().getAccount();
        }

        Optional<Account> byNumber = accountRepository.findByAccountNumber(trimmed);
        if (byNumber.isEmpty()) {
            byNumber = accountRepository.findByAccountNumber(compact);
        }
        return byNumber.orElseThrow(() -> new ResourceNotFoundException("Recipient account or user not found"));
    }
}
