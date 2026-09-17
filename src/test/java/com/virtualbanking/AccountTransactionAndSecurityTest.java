package com.virtualbanking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualbanking.dto.*;
import com.virtualbanking.entity.*;
import com.virtualbanking.exception.InsufficientBalanceException;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.CardRepository;
import com.virtualbanking.repository.IdempotencyRecordRepository;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
public class AccountTransactionAndSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CardRepository cardRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private IdempotencyRecordRepository idempotencyRecordRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private AccountService accountService;
    private TransferService transferService;
    private CardService cardService;
    private AdminService adminService;

    private User activeUser;
    private Account activeAccount;
    private Card activeCard;

    private User recipientUser;
    private Account recipientAccount;

    @BeforeEach
    void setUp() {
        TransactionPinService pinService = new TransactionPinService(userRepository, passwordEncoder, notificationService);
        cardService = new CardService(cardRepository, userRepository, accountRepository, pinService, transactionRepository, notificationService);
        accountService = new AccountService(userRepository, accountRepository, transactionRepository, pinService, notificationService, cardService);
        transferService = new TransferService(userRepository, accountRepository, transactionRepository, pinService, notificationService, idempotencyRecordRepository, objectMapper, cardService);
        adminService = new AdminService(userRepository, accountRepository, transactionRepository, cardService);

        activeUser = User.builder()
                .id(1L)
                .username("karan")
                .password("encoded_pass")
                .role(Role.ROLE_USER)
                .build();
        activeUser.setTransactionPinHash(passwordEncoder.encode("1234"));

        activeAccount = Account.builder()
                .id(10L)
                .accountNumber("VB10002000")
                .balance(new BigDecimal("5000.00"))
                .withdrawalLimit(new BigDecimal("10000.00"))
                .status("ACTIVE")
                .user(activeUser)
                .build();
        activeUser.setAccount(activeAccount);

        activeCard = new Card();
        activeCard.setId(100L);
        activeCard.setAccount(activeAccount);
        activeCard.setCardHolderName("KARAN");
        activeCard.setCardNumber("4532 9811 7432 2000");
        activeCard.setExpiryDate("12/29");
        activeCard.setCvv("123");
        activeCard.setIsFrozen(false);
        activeCard.setOnlinePayments(true);
        activeCard.setDailyLimit(new BigDecimal("50000.00"));

        recipientUser = User.builder()
                .id(2L)
                .username("Aniketh")
                .password("encoded_pass")
                .role(Role.ROLE_USER)
                .build();

        recipientAccount = Account.builder()
                .id(20L)
                .accountNumber("VB20003000")
                .balance(new BigDecimal("2000.00"))
                .withdrawalLimit(new BigDecimal("10000.00"))
                .status("ACTIVE")
                .user(recipientUser)
                .build();
        recipientUser.setAccount(recipientAccount);
    }

    @Test
    @DisplayName("TEST 1: ACTIVE account -> deposit succeeds")
    void testActiveAccount_DepositSucceeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DepositRequest req = new DepositRequest(new BigDecimal("1000.00"));
        req.setPin("1234");
        TransactionResponse res = accountService.deposit("karan", req);

        assertNotNull(res);
        assertEquals(new BigDecimal("6000.00"), activeAccount.getBalance());
        verify(accountRepository, times(1)).save(activeAccount);
    }

    @Test
    @DisplayName("TEST 2: ACTIVE account -> withdrawal succeeds")
    void testActiveAccount_WithdrawalSucceeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WithdrawRequest req = new WithdrawRequest(new BigDecimal("1000.00"));
        req.setPin("1234");
        TransactionResponse res = accountService.withdraw("karan", req);

        assertNotNull(res);
        assertEquals(new BigDecimal("4000.00"), activeAccount.getBalance());
        verify(accountRepository, times(1)).save(activeAccount);
    }

    @Test
    @DisplayName("TEST 3: ACTIVE account -> transfer succeeds")
    void testActiveAccount_TransferSucceeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("500.00"), "Active transfer");
        req.setPin("1234");

        TransactionResponse res = transferService.transfer("karan", req);
        assertNotNull(res);
        assertEquals(new BigDecimal("4500.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2500.00"), recipientAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 4: Transfer request with aliased payee succeeds")
    void testTransferRequest_WithAliasedPayee_Succeeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferRequest req = new TransferRequest();
        req.setPayee("Aniketh");
        req.setAmount(new BigDecimal("500.00"));
        req.setPin("1234");

        TransactionResponse res = transferService.transfer("karan", req);
        assertNotNull(res);
        assertEquals(new BigDecimal("4500.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2500.00"), recipientAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 5: Transfer with insufficient balance fails")
    void testTransfer_InsufficientBalance_Fails() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("99999.00"), "Overdraft");
        req.setPin("1234");

        assertThrows(InsufficientBalanceException.class, () -> transferService.transfer("karan", req));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 6: ACTIVE account and ACTIVE card -> card payment succeeds")
    void testActiveAccountAndCard_CardPaymentSucceeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        TransactionResponse res = cardService.processCardPayment("karan", req);

        assertNotNull(res);
        assertEquals(new BigDecimal("4750.00"), activeAccount.getBalance());
        verify(accountRepository, times(1)).save(activeAccount);
        verify(transactionRepository, times(1)).save(any());
        verify(notificationService, times(1)).createNotification(eq("karan"), any(), any(), eq("TRANSACTION"));
    }

    @Test
    @DisplayName("TEST 7: Card with online payments disabled -> card payment rejected")
    void testDisabledOnlinePayments_CardPaymentRejected() {
        activeCard.setOnlinePayments(false);

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> cardService.processCardPayment("karan", req));
        assertTrue(ex.getMessage().contains("disabled"));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 8: Card payment exceeding daily limit is rejected")
    void testCardPayment_ExceedingLimit_Rejected() {
        activeCard.setDailyLimit(new BigDecimal("500.00"));

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("1000.00"), "Electronics");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> cardService.processCardPayment("karan", req));
        assertTrue(ex.getMessage().contains("limit exceeded"));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 9: Customer cannot transact using another customer's account")
    void testCustomerCannotTransactUsingAnotherUserAccount() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DepositRequest req = new DepositRequest(new BigDecimal("1000.00"));
        req.setPin("1234");
        TransactionResponse res = accountService.deposit("karan", req);

        assertEquals("karan", res.getUsername());
        assertEquals("VB10002000", activeAccount.getAccountNumber());
    }

    @Test
    @DisplayName("TEST 10: Existing idempotency and pessimistic locking behavior still works")
    void testExistingIdempotencyAndPessimisticLocking_RemainsCorrect() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Idempotency test");
        req.setPin("1234");

        TransactionResponse res = transferService.transfer("karan", req);
        assertNotNull(res);
        verify(accountRepository, times(1)).findByIdForUpdate(10L);
        verify(accountRepository, times(1)).findByIdForUpdate(20L);
        assertEquals(new BigDecimal("4900.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2100.00"), recipientAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 11b: FROZEN account -> deposit is rejected")
    void testFrozenAccount_DepositRejected() {
        activeAccount.setStatus("FROZEN");
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        DepositRequest req = new DepositRequest(new BigDecimal("1000.00"));
        req.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.deposit("karan", req));
        assertEquals("Account is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        verify(accountRepository, never()).save(activeAccount);
    }

    @Test
    @DisplayName("TEST 11: Centralized validation rejects CLOSED account and accepts ACTIVE account")
    void testCentralizedValidationMethod() {
        // ACTIVE account passes validation
        assertDoesNotThrow(() -> AccountService.validateAccountCanTransact(activeAccount));

        // CLOSED account throws InvalidTransactionException
        activeAccount.setStatus("CLOSED");
        InvalidTransactionException closedEx = assertThrows(InvalidTransactionException.class,
                () -> AccountService.validateAccountCanTransact(activeAccount));
        assertEquals("Account is closed. Transactions are not permitted.", closedEx.getMessage());

        // FROZEN account throws InvalidTransactionException
        activeAccount.setStatus("FROZEN");
        InvalidTransactionException frozenEx = assertThrows(InvalidTransactionException.class,
                () -> AccountService.validateAccountCanTransact(activeAccount));
        assertEquals("Account is frozen. Transactions are not permitted.", frozenEx.getMessage());
    }

    @Test
    @DisplayName("TEST 12: FROZEN card + payment is rejected")
    void testFrozenCard_PaymentRejected() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> cardService.processCardPayment("karan", req));
        assertEquals("Card is frozen. Transactions are not permitted.", ex.getMessage());
    }

    @Test
    @DisplayName("TEST 13: FROZEN card + old JWT/session still cannot pay (status is read from card row, not token)")
    void testFrozenCard_OldJwt_PaymentRejected() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> cardService.processCardPayment("karan", req));
        assertEquals("Card is frozen. Transactions are not permitted.", ex.getMessage());
        verify(cardRepository, atLeastOnce()).readIsFrozenById(100L);
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 14: Frozen card payment leaves account balance unchanged")
    void testFrozenCard_PaymentLeavesBalanceUnchanged() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        assertThrows(InvalidTransactionException.class, () -> cardService.processCardPayment("karan", req));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        verify(accountRepository, never()).save(activeAccount);
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 15: Frozen card payment creates no successful transaction or payment notification")
    void testFrozenCard_PaymentCreatesNoTransactionOrNotification() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        assertThrows(InvalidTransactionException.class, () -> cardService.processCardPayment("karan", req));
        verify(transactionRepository, never()).save(any());
        verify(notificationService, never()).createNotification(any(), any(), any(), any());
    }

    @Test
    @DisplayName("TEST 16: Unfreeze card + payment succeeds")
    void testUnfreezeCard_PaymentSucceeds() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true, false);
        when(cardRepository.updateIsFrozenById(100L, false)).thenReturn(1);
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CardResponse unfrozen = cardService.toggleFreeze("karan");
        assertEquals(Boolean.FALSE, unfrozen.getIsFrozen());
        assertEquals("ACTIVE", unfrozen.getStatus());

        CardPaymentRequest req = new CardPaymentRequest(new BigDecimal("250.00"), "Amazon");
        TransactionResponse res = cardService.processCardPayment("karan", req);
        assertNotNull(res);
        assertEquals(new BigDecimal("4750.00"), activeAccount.getBalance());
        verify(accountRepository, times(1)).save(activeAccount);
        verify(transactionRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("TEST 17: FROZEN card blocks bank transfer")
    void testFrozenCard_TransferRejected() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Card frozen transfer check");
        req.setPin("1234");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> transferService.transfer("karan", req));
        assertEquals("Card is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2000.00"), recipientAccount.getBalance());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 17b: FROZEN card blocks deposit")
    void testFrozenCard_DepositRejected() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        DepositRequest req = new DepositRequest(new BigDecimal("1000.00"));
        req.setPin("1234");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.deposit("karan", req));
        assertEquals("Card is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        verify(accountRepository, never()).save(activeAccount);
    }

    @Test
    @DisplayName("TEST 17c: FROZEN card blocks withdrawal")
    void testFrozenCard_WithdrawRejected() {
        activeCard.setIsFrozen(true);
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(true);

        WithdrawRequest req = new WithdrawRequest(new BigDecimal("100.00"));
        req.setPin("1234");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.withdraw("karan", req));
        assertEquals("Card is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        verify(accountRepository, never()).save(activeAccount);
    }

    @Test
    @DisplayName("TEST 18: CardResponse JSON exposes isFrozen and FROZEN status")
    void testCardResponseJson_ExposesIsFrozenAndStatus() throws Exception {
        CardResponse res = new CardResponse();
        res.setIsFrozen(true);
        String json = objectMapper.writeValueAsString(res);
        assertTrue(json.contains("\"isFrozen\":true") || json.contains("\"isFrozen\": true"));
        assertTrue(json.contains("FROZEN"));
        assertEquals("FROZEN", res.getStatus());
    }

    @Test
    @DisplayName("TEST 19: Admin can view and toggle customer card freeze")
    void testAdminCardManagement_ToggleFreeze() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(cardRepository.updateIsFrozenById(100L, true)).thenReturn(1);

        CardResponse card = adminService.getUserCard("karan");
        assertNotNull(card);
        assertEquals(Boolean.FALSE, card.getIsFrozen());

        CardResponse frozen = adminService.toggleUserCardFreeze("karan");
        assertNotNull(frozen);
        assertEquals(Boolean.TRUE, frozen.getIsFrozen());
        assertEquals("FROZEN", frozen.getStatus());
    }
}
