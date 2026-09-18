package com.virtualbanking.service;

import com.virtualbanking.dto.JwtResponse;
import com.virtualbanking.dto.LoginRequest;
import com.virtualbanking.dto.PasswordResetRequest;
import com.virtualbanking.dto.RegisterRequest;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.util.JwtTokenProvider;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private static final Logger logger = LoggerFactory.getLogger(AuthenticationService.class);

    @Value("${app.admin.password:vinay}")
    private String defaultAdminPassword;

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final NotificationService notificationService;

    private final java.util.Map<String, Integer> resetFailedAttempts = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, Long> resetLockUntil = new java.util.concurrent.ConcurrentHashMap<>();

    @PostConstruct
    @Transactional
    public void initDefaultAdmin() {
        try {
            java.util.Optional<User> existingAdminOpt = userRepository.findByUsername("admin");
            if (existingAdminOpt.isEmpty()) {
                logger.info("[INIT] Creating default admin user in database...");
                User admin = User.builder()
                        .username("admin")
                        .password(passwordEncoder.encode(defaultAdminPassword))
                        .phone("9999999999")
                        .email("admin@virtualbank.com")
                        .gender("other")
                        .role(Role.ROLE_ADMIN)
                        .build();

                Account adminAccount = Account.builder()
                        .accountNumber(generateAccountNumber())
                        .balance(BigDecimal.ZERO)
                        .withdrawalLimit(BigDecimal.ZERO)
                        .status("ACTIVE")
                        .user(admin)
                        .build();

                admin.setAccount(adminAccount);
                User savedAdmin = userRepository.saveAndFlush(admin);
                logger.info("[INIT] Default admin created with ID: {}, Account: {}", 
                        savedAdmin.getId(), savedAdmin.getAccount() != null ? savedAdmin.getAccount().getAccountNumber() : "N/A");
            } else {
                User existingAdmin = existingAdminOpt.get();
                boolean updated = false;
                if (existingAdmin.getRole() == null || existingAdmin.getRole() != Role.ROLE_ADMIN) {
                    existingAdmin.setRole(Role.ROLE_ADMIN);
                    updated = true;
                }
                if (existingAdmin.getAccount() == null) {
                    Account adminAccount = Account.builder()
                            .accountNumber(generateAccountNumber())
                            .balance(BigDecimal.ZERO)
                            .withdrawalLimit(BigDecimal.ZERO)
                            .status("ACTIVE")
                            .user(existingAdmin)
                            .build();
                    existingAdmin.setAccount(adminAccount);
                    updated = true;
                }
                if (updated) {
                    userRepository.saveAndFlush(existingAdmin);
                    logger.info("[INIT] Default admin repaired with valid role and account.");
                }
            }
        } catch (Exception e) {
            logger.error("[INIT] Failed to initialize/verify default admin user: {}", e.getMessage());
        }
    }

    @Transactional
    public JwtResponse register(RegisterRequest request) {
        logger.info("[REGISTER-START] Registration request received for username: '{}', email: '{}'", 
                request.getUsername(), request.getEmail());

        if (userRepository.existsByUsername(request.getUsername())) {
            logger.warn("[REGISTER-FAIL] Username '{}' is already taken", request.getUsername());
            throw new InvalidTransactionException("Username is already taken");
        }
        if (request.getEmail() != null && !request.getEmail().isBlank() && userRepository.existsByEmail(request.getEmail())) {
            logger.warn("[REGISTER-FAIL] Email '{}' is already registered", request.getEmail());
            throw new InvalidTransactionException("Email is already registered");
        }

        User user = User.builder()
                .username(request.getUsername().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .email(request.getEmail())
                .gender(request.getGender() != null ? request.getGender().toLowerCase() : "male")
                .role(Role.ROLE_USER)
                .build();

        String accNum = generateAccountNumber();
        Account account = Account.builder()
                .accountNumber(accNum)
                .balance(BigDecimal.ZERO)
                .withdrawalLimit(new BigDecimal("50000.00"))
                .status("ACTIVE")
                .user(user)
                .build();

        user.setAccount(account);

        logger.info("[REGISTER-SAVE] Executing userRepository.saveAndFlush() for username: '{}'...", request.getUsername());
        User savedUser = userRepository.saveAndFlush(user);
        logger.info("[REGISTER-PERSISTED] User persisted to PostgreSQL with generated ID: {}, Account Number: {}", 
                savedUser.getId(), savedUser.getAccount().getAccountNumber());

        // Generate token upon registration
        logger.info("[REGISTER-AUTH] Authenticating new user '{}' for JWT token...", savedUser.getUsername());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        logger.info("[REGISTER-SUCCESS] Registration & transaction completed for user ID: {}, username: '{}'", 
                savedUser.getId(), savedUser.getUsername());

        String roleName = savedUser.getRole() != null ? savedUser.getRole().name() : Role.ROLE_USER.name();
        String accountNumber = savedUser.getAccount() != null ? savedUser.getAccount().getAccountNumber() : "N/A";
        boolean pinSet = savedUser.hasTransactionPin() || (savedUser.getRole() != null && savedUser.getRole() == Role.ROLE_ADMIN);

        return JwtResponse.builder()
                .token(jwt)
                .username(savedUser.getUsername())
                .role(roleName)
                .accountNumber(accountNumber)
                .pinSet(pinSet)
                .build();
    }

    @Transactional(readOnly = true)
    public JwtResponse login(LoginRequest request) {
        String identifier = request.getUsername().trim();
        logger.info("[LOGIN-START] Attempting login for identifier: '{}'", identifier);
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier, request.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        User user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .orElseThrow(() -> new InvalidTransactionException("User not found"));

        logger.info("[LOGIN-SUCCESS] Login successful for user ID: {}, username: '{}'", user.getId(), user.getUsername());

        String roleName = user.getRole() != null ? user.getRole().name() : Role.ROLE_USER.name();
        String accountNumber = user.getAccount() != null ? user.getAccount().getAccountNumber() : "N/A";
        boolean pinSet = user.hasTransactionPin() || (user.getRole() != null && user.getRole() == Role.ROLE_ADMIN);

        return JwtResponse.builder()
                .token(jwt)
                .username(user.getUsername())
                .role(roleName)
                .accountNumber(accountNumber)
                .pinSet(pinSet)
                .build();
    }

    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        String username = request.getUsername().trim();
        long now = System.currentTimeMillis();

        Long lockUntil = resetLockUntil.get(username);
        if (lockUntil != null && now < lockUntil) {
            long remainingMinutes = Math.max(1, (lockUntil - now) / 60000);
            throw new InvalidTransactionException("Too many failed password reset attempts. Please wait " + remainingMinutes + " minute(s) before trying again.");
        }

        User user = userRepository.findByUsername(username).orElse(null);

        boolean valid = (user != null 
                && user.getAccount() != null 
                && user.getAccount().getAccountNumber().equalsIgnoreCase(request.getAccountNumber().trim()));

        if (!valid) {
            int attempts = resetFailedAttempts.getOrDefault(username, 0) + 1;
            resetFailedAttempts.put(username, attempts);
            if (attempts >= 3) {
                resetLockUntil.put(username, now + (5 * 60 * 1000)); // 5 min lockout
                resetFailedAttempts.remove(username);
                throw new InvalidTransactionException("Too many failed reset attempts. Account locked for 5 minutes.");
            }
            throw new InvalidTransactionException("Invalid username or account number");
        }

        resetFailedAttempts.remove(username);
        resetLockUntil.remove(username);

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        notificationService.createNotification(
                user.getUsername(),
                "Security Alert: Password Changed",
                "Your account login password was successfully changed.",
                "SECURITY"
        );

        logger.info("[RESET-PASSWORD] Password successfully updated for username: {}", user.getUsername());
    }

    private String generateAccountNumber() {
        Random random = new Random();
        String accountNumber;
        do {
            long number = 1000000000L + (long) (random.nextDouble() * 9000000000L);
            accountNumber = "VB" + number;
        } while (accountRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }
}
