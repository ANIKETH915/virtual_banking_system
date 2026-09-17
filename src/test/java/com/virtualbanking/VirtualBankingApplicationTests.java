package com.virtualbanking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualbanking.dto.DepositRequest;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.dto.TransferRequest;
import com.virtualbanking.dto.WithdrawRequest;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.TransactionType;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InsufficientBalanceException;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.CardRepository;
import com.virtualbanking.repository.IdempotencyRecordRepository;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.service.AccountService;
import com.virtualbanking.service.CardService;
import com.virtualbanking.service.NotificationService;
import com.virtualbanking.service.TransactionPinService;
import com.virtualbanking.service.TransferService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VirtualBankingApplicationTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Mock
    private CardRepository cardRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private AccountService accountService;
    private TransferService transferService;

    private User testUser;
    private Account testAccount;

    @BeforeEach
    void setUp() {
        TransactionPinService pinService = new TransactionPinService(userRepository, passwordEncoder, notificationService);
        CardService cardService = new CardService(cardRepository, userRepository, accountRepository, pinService, transactionRepository, notificationService);
        accountService = new AccountService(userRepository, accountRepository, transactionRepository, pinService, notificationService, cardService);
        transferService = new TransferService(userRepository, accountRepository, transactionRepository, pinService, notificationService, idempotencyRecordRepository, objectMapper, cardService);

        testUser = User.builder()
                .id(1L)
                .username("testuser")
                .password("encoded_pass")
                .role(Role.ROLE_USER)
                .build();
        testUser.setTransactionPinHash(passwordEncoder.encode("1234"));

        testAccount = Account.builder()
                .id(10L)
                .accountNumber("VB10002000")
                .balance(new BigDecimal("5000.00"))
                .withdrawalLimit(new BigDecimal("10000.00"))
                .status("ACTIVE")
                .user(testUser)
                .build();

        testUser.setAccount(testAccount);
    }

    @Test
    void testDeposit_Success() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testAccount));
        when(transactionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DepositRequest request = new DepositRequest(new BigDecimal("1000.00"));
        request.setPin("1234");
        TransactionResponse response = accountService.deposit("testuser", request);

        assertNotNull(response);
        assertEquals(new BigDecimal("6000.00"), testAccount.getBalance());
        assertEquals(TransactionType.DEPOSIT, response.getType());
        verify(accountRepository, times(1)).save(testAccount);
    }

    @Test
    void testDeposit_IncorrectPin_DoesNotCredit() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testAccount));

        DepositRequest request = new DepositRequest(new BigDecimal("1000.00"));
        request.setPin("0000");

        assertThrows(InvalidTransactionException.class, () -> accountService.deposit("testuser", request));
        assertEquals(new BigDecimal("5000.00"), testAccount.getBalance());
        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void testWithdraw_InsufficientBalance_ThrowsException() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(testAccount));

        WithdrawRequest request = new WithdrawRequest(new BigDecimal("10000.00"));
        request.setPin("1234");

        assertThrows(InsufficientBalanceException.class, () -> {
            accountService.withdraw("testuser", request);
        });
    }

    @Test
    void testTransfer_SameUser_ThrowsException() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        TransferRequest request = new TransferRequest("testuser", new BigDecimal("500.00"), "Self transfer");
        request.setPin("1234");

        assertThrows(InvalidTransactionException.class, () -> {
            transferService.transfer("testuser", request);
        });
    }
}
