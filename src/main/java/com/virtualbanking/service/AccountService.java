package com.virtualbanking.service;

import com.virtualbanking.dto.AccountResponse;
import com.virtualbanking.dto.DepositRequest;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.dto.WithdrawRequest;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.TransactionType;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InsufficientBalanceException;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.ResourceNotFoundException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionPinService transactionPinService;
    private final NotificationService notificationService;
    private final CardService cardService;

    @Transactional(readOnly = true)
    public AccountResponse getAccountDetails(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        
        Account account = user.getAccount();
        if (account == null) {
            throw new ResourceNotFoundException("Account not found for user: " + username);
        }

        return AccountResponse.builder()
                .accountNumber(account.getAccountNumber())
                .username(user.getUsername())
                .balance(account.getBalance())
                .withdrawalLimit(account.getWithdrawalLimit())
                .status(account.getStatus())
                .build();
    }

    @Transactional
    public TransactionResponse deposit(String username, DepositRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Deposit amount must be greater than zero");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Account account = lockAccount(user, username);
        cardService.assertCardAllowsFinancialOperations(account);

        transactionPinService.verify(username, request.getPin());

        BigDecimal newBalance = account.getBalance().add(request.getAmount());
        account.setBalance(newBalance);
        accountRepository.save(account);

        Transaction transaction = Transaction.builder()
                .transactionRef("DEP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .username(username)
                .description("Deposit money into account")
                .amount(request.getAmount())
                .balance(newBalance)
                .type(TransactionType.DEPOSIT)
                .account(account)
                .build();

        Transaction savedTx = transactionRepository.save(transaction);
        notificationService.createNotification(username, "Deposit Successful", "Credited ₹" + request.getAmount() + " into your account", "TRANSACTION");

        return TransactionResponse.builder()
                .id(savedTx.getId())
                .transactionRef(savedTx.getTransactionRef())
                .username(savedTx.getUsername())
                .description(savedTx.getDescription())
                .amount(savedTx.getAmount())
                .balance(savedTx.getBalance())
                .type(savedTx.getType())
                .createdAt(savedTx.getCreatedAt())
                .build();
    }

    @Transactional
    public TransactionResponse withdraw(String username, WithdrawRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Withdrawal amount must be greater than zero");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Account account = lockAccount(user, username);
        cardService.assertCardAllowsFinancialOperations(account);

        transactionPinService.verify(username, request.getPin());

        if (request.getAmount().compareTo(account.getBalance()) > 0) {
            throw new InsufficientBalanceException("Insufficient balance in account");
        }

        if (account.getWithdrawalLimit() != null && request.getAmount().compareTo(account.getWithdrawalLimit()) > 0) {
            throw new InvalidTransactionException("Withdrawal limit exceeded (Limit: ₹" + account.getWithdrawalLimit() + ")");
        }

        BigDecimal newBalance = account.getBalance().subtract(request.getAmount());
        account.setBalance(newBalance);
        accountRepository.save(account);

        Transaction transaction = Transaction.builder()
                .transactionRef("WTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .username(username)
                .description("Withdraw money from account")
                .amount(request.getAmount().negate())
                .balance(newBalance)
                .type(TransactionType.WITHDRAWAL)
                .account(account)
                .build();

        Transaction savedTx = transactionRepository.save(transaction);
        notificationService.createNotification(username, "Withdrawal Successful", "Debited ₹" + request.getAmount() + " from your account", "TRANSACTION");

        return TransactionResponse.builder()
                .id(savedTx.getId())
                .transactionRef(savedTx.getTransactionRef())
                .username(savedTx.getUsername())
                .description(savedTx.getDescription())
                .amount(savedTx.getAmount())
                .balance(savedTx.getBalance())
                .type(savedTx.getType())
                .createdAt(savedTx.getCreatedAt())
                .build();
    }

    public static void validateAccountCanTransact(Account account) {
        validateAccountCanTransact(account, "Account");
    }

    public static void validateAccountCanTransact(Account account, String rolePrefix) {
        if (account == null) {
            throw new ResourceNotFoundException(rolePrefix + " not found");
        }
        String status = account.getStatus();
        if ("CLOSED".equalsIgnoreCase(status)) {
            throw new InvalidTransactionException(rolePrefix + " is closed. Transactions are not permitted.");
        }
        if ("FROZEN".equalsIgnoreCase(status)) {
            throw new InvalidTransactionException("Account is frozen. Transactions are not permitted.");
        }
        if (!"ACTIVE".equalsIgnoreCase(status)) {
            throw new InvalidTransactionException(rolePrefix + " is not active (Status: " + status + "). Transactions are not permitted.");
        }
    }

    private Account lockAccount(User user, String username) {
        if (user.getAccount() == null) {
            throw new ResourceNotFoundException("Account not found for user: " + username);
        }
        Account account = accountRepository.findByIdForUpdate(user.getAccount().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found for user: " + username));
        validateAccountCanTransact(account, "Account");
        return account;
    }
}
