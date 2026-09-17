package com.virtualbanking.service;

import com.virtualbanking.dto.PinCreateRequest;
import com.virtualbanking.dto.PinStatusResponse;
import com.virtualbanking.dto.PinVerifyResponse;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.PinLockedException;
import com.virtualbanking.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class TransactionPinService {

    public static final int MAX_ATTEMPTS = 3;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(2);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    public TransactionPinService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this(userRepository, passwordEncoder, null);
    }

    @Autowired
    public TransactionPinService(UserRepository userRepository, PasswordEncoder passwordEncoder, NotificationService notificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PinStatusResponse status(String username) {
        User user = requireUser(username);
        if (user.getRole() == Role.ROLE_ADMIN) {
            return new PinStatusResponse(true, false, 0);
        }
        long wait = remainingLockSeconds(user);
        return new PinStatusResponse(user.hasTransactionPin(), wait > 0, wait);
    }

    @Transactional
    public void create(String username, PinCreateRequest request) {
        User user = requireUser(username);
        if (user.getRole() == Role.ROLE_ADMIN) {
            throw new InvalidTransactionException("Transaction PIN is not used for administrator accounts.");
        }
        String pin = request.getPin();
        String confirm = request.getConfirmPin();
        assertFourDigits(pin);
        assertFourDigits(confirm);
        if (!pin.equals(confirm)) {
            throw new InvalidTransactionException("PINs do not match. Please try again.");
        }
        if (user.hasTransactionPin()) {
            throw new InvalidTransactionException("Transaction PIN already exists.");
        }
        user.setTransactionPinHash(passwordEncoder.encode(pin));
        user.setPinFailedAttempts(0);
        user.setPinLockedUntil(null);
        userRepository.save(user);
        if (notificationService != null) {
            notificationService.createNotification(username, "Security Alert: PIN Created", "Your 4-digit transaction PIN has been successfully set.", "SECURITY");
        }
    }

    public void verifyPin(String username, String pin) {
        verify(username, pin);
    }

    /**
     * Runs in a new transaction so failed-attempt / lockout updates survive
     * when a surrounding deposit, withdrawal or transfer rolls back.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = { InvalidTransactionException.class, PinLockedException.class })
    public PinVerifyResponse verify(String username, String pin) {
        User user = requireUser(username);
        if (user.getRole() == Role.ROLE_ADMIN) {
            return new PinVerifyResponse(true);
        }

        long wait = remainingLockSeconds(user);
        if (wait > 0) {
            throw new PinLockedException(wait);
        }

        assertFourDigits(pin);

        if (!user.hasTransactionPin() || !passwordEncoder.matches(pin, user.getTransactionPinHash())) {
            registerFailure(user);
            wait = remainingLockSeconds(user);
            if (wait > 0) {
                throw new PinLockedException(wait);
            }
            throw new InvalidTransactionException("Incorrect PIN. Please try again.");
        }

        user.setPinFailedAttempts(0);
        user.setPinLockedUntil(null);
        userRepository.save(user);
        return new PinVerifyResponse(true);
    }

    private void registerFailure(User user) {
        int attempts = user.pinAttemptCount() + 1;
        user.setPinFailedAttempts(attempts);
        if (attempts >= MAX_ATTEMPTS) {
            user.setPinLockedUntil(LocalDateTime.now().plus(LOCK_DURATION));
            user.setPinFailedAttempts(0);
        }
        userRepository.save(user);
    }

    private long remainingLockSeconds(User user) {
        LocalDateTime until = user.getPinLockedUntil();
        if (until == null) {
            return 0;
        }
        long seconds = Duration.between(LocalDateTime.now(), until).getSeconds();
        if (seconds <= 0) {
            user.setPinLockedUntil(null);
            return 0;
        }
        return seconds;
    }

    private void assertFourDigits(String pin) {
        if (pin == null || !pin.matches("^\\d{4}$")) {
            throw new InvalidTransactionException("PIN must be exactly 4 digits.");
        }
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new InvalidTransactionException("User not found"));
    }
}
