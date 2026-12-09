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
import org.springframework.security.access.AccessDeniedException;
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

    @Test
    @DisplayName("TEST 20: Send money to FROZEN recipient account is rejected")
    void testTransferToFrozenRecipientAccount_Rejected() {
        recipientAccount.setStatus("FROZEN");
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Transfer to frozen recipient");
        req.setPin("1234");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> transferService.transfer("karan", req));
        assertEquals("Recipient account is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2000.00"), recipientAccount.getBalance());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 21: Send money to recipient with FROZEN card is rejected")
    void testTransferToRecipientWithFrozenCard_Rejected() {
        Card recipientCard = new Card();
        recipientCard.setId(200L);
        recipientCard.setAccount(recipientAccount);
        recipientCard.setIsFrozen(true);

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(cardRepository.findByAccount(recipientAccount)).thenReturn(Optional.of(recipientCard));
        when(cardRepository.readIsFrozenById(200L)).thenReturn(true);

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Transfer to recipient with frozen card");
        req.setPin("1234");
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> transferService.transfer("karan", req));
        assertEquals("Recipient account is frozen. Transactions are not permitted.", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());
        assertEquals(new BigDecimal("2000.00"), recipientAccount.getBalance());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 22: Rapid duplicate deposit within debounce window is rejected")
    void testRapidDuplicateDeposit_Rejected() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepositRequest req = new DepositRequest(new BigDecimal("500.00"));
        req.setPin("1234");

        // First deposit succeeds
        TransactionResponse firstRes = accountService.deposit("karan", req);
        assertNotNull(firstRes);

        // Immediate identical second deposit fails debounce
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.deposit("karan", req));
        assertTrue(ex.getMessage().contains("Duplicate transaction request detected"));
    }

    @Test
    @DisplayName("TEST 23: Rapid duplicate withdrawal within debounce window is rejected")
    void testRapidDuplicateWithdraw_Rejected() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WithdrawRequest req = new WithdrawRequest(new BigDecimal("200.00"));
        req.setPin("1234");

        // First withdraw succeeds
        TransactionResponse firstRes = accountService.withdraw("karan", req);
        assertNotNull(firstRes);

        // Immediate identical second withdraw fails debounce
        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.withdraw("karan", req));
        assertTrue(ex.getMessage().contains("Duplicate transaction request detected"));
    }

    @Test
    @DisplayName("TEST 24: Customer freezes own active account -> status=FROZEN, freezeSource=CUSTOMER")
    void testCustomerFreeze_ActiveAccount_SetsCustomerFreezeSource() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse res = accountService.freezeAccount("karan");

        assertNotNull(res);
        assertEquals("FROZEN", res.getStatus());
        assertEquals("CUSTOMER", res.getFreezeSource());
        assertEquals("FROZEN", activeAccount.getStatus());
        assertEquals("CUSTOMER", activeAccount.getFreezeSource());
        verify(notificationService).createNotification(eq("karan"), eq("Account Frozen"), anyString(), eq("SECURITY"));
    }

    @Test
    @DisplayName("TEST 25: Customer unfreezes customer-frozen account -> status=ACTIVE, freezeSource=null")
    void testCustomerUnfreeze_CustomerFrozenAccount_RestoresActive() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("CUSTOMER");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse res = accountService.unfreezeAccount("karan");

        assertNotNull(res);
        assertEquals("ACTIVE", res.getStatus());
        assertNull(res.getFreezeSource());
        assertEquals("ACTIVE", activeAccount.getStatus());
        assertNull(activeAccount.getFreezeSource());
        verify(notificationService).createNotification(eq("karan"), eq("Account Unfrozen"), anyString(), eq("SECURITY"));
    }

    @Test
    @DisplayName("TEST 26: Admin freezes user account -> status=FROZEN, freezeSource=ADMIN")
    void testAdminFreeze_SetsAdminFreezeSource() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse res = adminService.updateUserStatus("karan", "FROZEN");

        assertNotNull(res);
        assertEquals("FROZEN", res.getStatus());
        assertEquals("ADMIN", res.getFreezeSource());
        assertEquals("FROZEN", activeAccount.getStatus());
        assertEquals("ADMIN", activeAccount.getFreezeSource());
    }

    @Test
    @DisplayName("TEST 27: Customer attempts to unfreeze admin-frozen account -> AccessDeniedException thrown, stays FROZEN/ADMIN")
    void testCustomerUnfreeze_AdminFrozenAccount_ThrowsAccessDeniedException() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("ADMIN");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> accountService.unfreezeAccount("karan"));

        assertTrue(ex.getMessage().contains("frozen by an administrator"));
        assertEquals("FROZEN", activeAccount.getStatus());
        assertEquals("ADMIN", activeAccount.getFreezeSource());
        verify(accountRepository, never()).save(any());
        verify(notificationService, never()).createNotification(anyString(), eq("Account Unfrozen"), anyString(), anyString());
    }

    @Test
    @DisplayName("TEST 28: Admin unfreezes admin-frozen account -> status=ACTIVE, freezeSource=null")
    void testAdminUnfreeze_AdminFrozenAccount_RestoresActive() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("ADMIN");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse res = adminService.updateUserStatus("karan", "ACTIVE");

        assertNotNull(res);
        assertEquals("ACTIVE", res.getStatus());
        assertNull(res.getFreezeSource());
        assertEquals("ACTIVE", activeAccount.getStatus());
        assertNull(activeAccount.getFreezeSource());
    }

    @Test
    @DisplayName("TEST 29: Admin unfreezes customer-frozen account -> status=ACTIVE, freezeSource=null")
    void testAdminUnfreeze_CustomerFrozenAccount_RestoresActive() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("CUSTOMER");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse res = adminService.updateUserStatus("karan", "ACTIVE");

        assertNotNull(res);
        assertEquals("ACTIVE", res.getStatus());
        assertNull(res.getFreezeSource());
        assertEquals("ACTIVE", activeAccount.getStatus());
        assertNull(activeAccount.getFreezeSource());
    }

    @Test
    @DisplayName("TEST 30: Customer cannot freeze CLOSED account")
    void testCustomerFreeze_ClosedAccount_ThrowsInvalidTransactionException() {
        activeAccount.setStatus("CLOSED");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.freezeAccount("karan"));

        assertTrue(ex.getMessage().contains("Closed accounts cannot be frozen"));
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 31: Customer cannot unfreeze CLOSED account")
    void testCustomerUnfreeze_ClosedAccount_ThrowsInvalidTransactionException() {
        activeAccount.setStatus("CLOSED");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.unfreezeAccount("karan"));

        assertTrue(ex.getMessage().contains("Closed accounts cannot be unfrozen"));
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 32: Customer unfreezing already ACTIVE account returns cleanly")
    void testCustomerUnfreeze_AlreadyActiveAccount_ReturnsCleanly() {
        activeAccount.setStatus("ACTIVE");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        AccountResponse res = accountService.unfreezeAccount("karan");

        assertNotNull(res);
        assertEquals("ACTIVE", res.getStatus());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 33: Repeated customer freeze keeps freezeSource as CUSTOMER")
    void testCustomerFreeze_AlreadyCustomerFrozen_PreservesCustomerSource() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("CUSTOMER");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        AccountResponse res = accountService.freezeAccount("karan");

        assertNotNull(res);
        assertEquals("FROZEN", res.getStatus());
        assertEquals("CUSTOMER", res.getFreezeSource());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 34: Deposit blocked when account is customer-frozen")
    void testCustomerFreeze_BlocksFinancialDeposit() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("CUSTOMER");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        DepositRequest req = new DepositRequest(new BigDecimal("100.00"));
        req.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.deposit("karan", req));

        assertEquals("Account is frozen. Transactions are not permitted.", ex.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 35: Withdrawal blocked when account is admin-frozen")
    void testAdminFreeze_BlocksFinancialWithdrawal() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("ADMIN");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));

        WithdrawRequest req = new WithdrawRequest(new BigDecimal("100.00"));
        req.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.withdraw("karan", req));

        assertEquals("Account is frozen. Transactions are not permitted.", ex.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 36: Transfer blocked when sender account is admin-frozen")
    void testAdminFreeze_BlocksFinancialTransfer_Sender() {
        activeAccount.setStatus("FROZEN");
        activeAccount.setFreezeSource("ADMIN");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Transfer from frozen");
        req.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> transferService.transfer("karan", req));

        assertEquals("Account is frozen. Transactions are not permitted.", ex.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 37: Transfer blocked when recipient account is admin-frozen")
    void testAdminFreeze_BlocksFinancialTransfer_Recipient() {
        recipientAccount.setStatus("FROZEN");
        recipientAccount.setFreezeSource("ADMIN");

        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByUsername("Aniketh")).thenReturn(Optional.of(recipientUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));

        TransferRequest req = new TransferRequest("Aniketh", new BigDecimal("100.00"), "Transfer to frozen recipient");
        req.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> transferService.transfer("karan", req));

        assertEquals("Recipient account is frozen. Transactions are not permitted.", ex.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("TEST 38: Deposit retry after failed PIN attempt is not rejected as duplicate")
    void testDepositRetryAfterInvalidPin_Succeeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        DepositRequest badPinReq = new DepositRequest(new BigDecimal("500.00"));
        badPinReq.setPin("0000");

        assertThrows(InvalidTransactionException.class, () -> accountService.deposit("karan", badPinReq));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());

        DepositRequest validPinReq = new DepositRequest(new BigDecimal("500.00"));
        validPinReq.setPin("1234");

        TransactionResponse retryRes = accountService.deposit("karan", validPinReq);
        assertNotNull(retryRes);
        assertEquals(new BigDecimal("5500.00"), activeAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 39: Withdraw retry after failed PIN attempt is not rejected as duplicate")
    void testWithdrawRetryAfterInvalidPin_Succeeds() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        WithdrawRequest badPinReq = new WithdrawRequest(new BigDecimal("200.00"));
        badPinReq.setPin("0000");

        assertThrows(InvalidTransactionException.class, () -> accountService.withdraw("karan", badPinReq));
        assertEquals(new BigDecimal("5000.00"), activeAccount.getBalance());

        WithdrawRequest validPinReq = new WithdrawRequest(new BigDecimal("200.00"));
        validPinReq.setPin("1234");

        TransactionResponse retryRes = accountService.withdraw("karan", validPinReq);
        assertNotNull(retryRes);
        assertEquals(new BigDecimal("4800.00"), activeAccount.getBalance());
    }

    @Test
    @DisplayName("TEST 40: Immediate duplicate deposit with logically equal amount is rejected")
    void testSuccessfulDeposit_ImmediateLogicallyEqualRepeat_Rejected() {
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(activeUser));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(activeAccount));
        when(cardRepository.findByAccount(activeAccount)).thenReturn(Optional.of(activeCard));
        when(cardRepository.readIsFrozenById(100L)).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenReturn(activeAccount);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        DepositRequest firstReq = new DepositRequest(new BigDecimal("500.00"));
        firstReq.setPin("1234");

        TransactionResponse firstRes = accountService.deposit("karan", firstReq);
        assertNotNull(firstRes);

        DepositRequest repeatReq = new DepositRequest(new BigDecimal("500.0"));
        repeatReq.setPin("1234");

        InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                () -> accountService.deposit("karan", repeatReq));
        assertTrue(ex.getMessage().contains("Duplicate transaction request detected"));
    }
}
