package com.virtualbanking.service;

import com.virtualbanking.dto.PinCreateRequest;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.PinLockedException;
import com.virtualbanking.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionPinServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private TransactionPinService transactionPinService;

    private User customer;

    @BeforeEach
    void setUp() {
        transactionPinService = new TransactionPinService(userRepository, passwordEncoder);
        customer = User.builder()
                .id(2L)
                .username("karan")
                .password("encoded")
                .role(Role.ROLE_USER)
                .build();
        when(userRepository.findByUsername("karan")).thenReturn(Optional.of(customer));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createHashesPinAndNeverStoresPlaintext() {
        PinCreateRequest request = new PinCreateRequest();
        request.setPin("4821");
        request.setConfirmPin("4821");

        transactionPinService.create("karan", request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertNotEquals("4821", saved.getTransactionPinHash());
        assertTrue(passwordEncoder.matches("4821", saved.getTransactionPinHash()));
        assertTrue(saved.hasTransactionPin());
    }

    @Test
    void verifyRejectsWrongPinThenLocksAfterThreeFailures() {
        customer.setTransactionPinHash(passwordEncoder.encode("2580"));

        assertThrows(InvalidTransactionException.class, () -> transactionPinService.verify("karan", "0000"));
        assertThrows(InvalidTransactionException.class, () -> transactionPinService.verify("karan", "0000"));
        assertThrows(PinLockedException.class, () -> transactionPinService.verify("karan", "0000"));
        assertThrows(PinLockedException.class, () -> transactionPinService.verify("karan", "2580"));
    }

    @Test
    void verifyAcceptsCorrectPin() {
        customer.setTransactionPinHash(passwordEncoder.encode("1234"));
        assertTrue(transactionPinService.verify("karan", "1234").isVerified());
        assertEquals(0, customer.pinAttemptCount());
    }
}
