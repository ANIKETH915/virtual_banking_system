package com.virtualbanking.service;

import com.virtualbanking.dto.JwtResponse;
import com.virtualbanking.dto.LoginRequest;
import com.virtualbanking.dto.RegisterRequest;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.UserRepository;
import com.virtualbanking.util.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private NotificationService notificationService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private JwtTokenProvider tokenProvider;
    private AuthenticationService authenticationService;

    private User testUser;
    private Account testAccount;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret", "test-strong-jwt-secret-key-must-be-32-bytes-long!");
        ReflectionTestUtils.setField(tokenProvider, "jwtExpirationMs", 86400000L);
        tokenProvider.init();

        authenticationService = new AuthenticationService(
                userRepository,
                accountRepository,
                passwordEncoder,
                authenticationManager,
                tokenProvider,
                notificationService
        );

        testUser = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@virtualbank.com")
                .password(passwordEncoder.encode("password123"))
                .role(Role.ROLE_USER)
                .build();

        testAccount = Account.builder()
                .id(100L)
                .accountNumber("VB1234567890")
                .balance(new BigDecimal("1000.00"))
                .withdrawalLimit(new BigDecimal("50000.00"))
                .status("ACTIVE")
                .user(testUser)
                .build();

        testUser.setAccount(testAccount);
    }

    @Test
    void registrationRejectsUsernameThatMatchesExistingIdentity() {
        when(userRepository.lockIdentityCoordinator()).thenReturn(Optional.of(testUser));
        when(userRepository.findIdentityMatches("TestUser")).thenReturn(java.util.List.of(testUser));
        RegisterRequest request = new RegisterRequest("TestUser", "a suitable passphrase", null, null, null);
        assertThrows(InvalidTransactionException.class, () -> authenticationService.register(request));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registrationRejectsEmailThatMatchesAnotherIdentity() {
        when(userRepository.lockIdentityCoordinator()).thenReturn(Optional.of(testUser));
        when(userRepository.findIdentityMatches("newuser")).thenReturn(java.util.List.of());
        when(userRepository.findIdentityMatches("TEST@virtualbank.com")).thenReturn(java.util.List.of(testUser));
        RegisterRequest request = new RegisterRequest("newuser", "a suitable passphrase", null, "TEST@virtualbank.com", null);
        assertThrows(InvalidTransactionException.class, () -> authenticationService.register(request));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void ambiguousLegacyLoginIsRejected() {
        User second = User.builder().id(2L).username("other").password("hash").role(Role.ROLE_USER).build();
        when(userRepository.findIdentityMatches("shared")).thenReturn(java.util.List.of(testUser, second));
        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
                () -> service.loadUserByUsername("shared"));
    }

    @Test
    @DisplayName("Login with valid username generates JWT and returns user details")
    void testLogin_Success_WithUsername() {
        Authentication auth = mock(Authentication.class);
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User("testuser", "password123", java.util.Collections.emptyList());
        when(auth.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userRepository.findIdentityMatches("testuser")).thenReturn(java.util.List.of(testUser));

        LoginRequest request = new LoginRequest("testuser", "password123");
        JwtResponse response = authenticationService.login(request);

        assertNotNull(response);
        assertNotNull(response.getToken());
        assertEquals("testuser", response.getUsername());
        assertEquals("ROLE_USER", response.getRole());
        assertEquals("VB1234567890", response.getAccountNumber());
    }

    @Test
    @DisplayName("Login with valid email identifier succeeds")
    void testLogin_Success_WithEmail() {
        Authentication auth = mock(Authentication.class);
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User("testuser", "password123", java.util.Collections.emptyList());
        when(auth.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userRepository.findIdentityMatches("test@virtualbank.com")).thenReturn(java.util.List.of(testUser));

        LoginRequest request = new LoginRequest("test@virtualbank.com", "password123");
        JwtResponse response = authenticationService.login(request);

        assertNotNull(response);
        assertEquals("testuser", response.getUsername());
    }

    @Test
    @DisplayName("Login with invalid credentials throws BadCredentialsException")
    void testLogin_InvalidCredentials() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        LoginRequest request = new LoginRequest("testuser", "wrongpassword");
        assertThrows(BadCredentialsException.class, () -> authenticationService.login(request));
    }

    @Test
    @DisplayName("Login with unknown user in database throws InvalidTransactionException")
    void testLogin_UnknownUserAfterAuth() {
        Authentication auth = mock(Authentication.class);
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User("ghost", "password123", java.util.Collections.emptyList());
        when(auth.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userRepository.findIdentityMatches("ghost")).thenReturn(java.util.List.of());

        LoginRequest request = new LoginRequest("ghost", "password123");
        assertThrows(InvalidTransactionException.class, () -> authenticationService.login(request));
    }

    @Test
    @DisplayName("JWT Token generation and validation works with strong secret")
    void testJwtTokenProvider_WithStrongKey() {
        String token = tokenProvider.generateTokenFromUsername("admin");
        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
        assertEquals("admin", tokenProvider.getUsernameFromJwt(token));
    }

    @Test
    @DisplayName("JWT Token initialization fails when secret is null or empty")
    void testJwtTokenProvider_MissingSecret() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", "   ");
        assertThrows(IllegalStateException.class, provider::init);
    }

    @Test
    @DisplayName("JWT Token initialization fails when secret is shorter than 32 characters")
    void testJwtTokenProvider_WeakSecret() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", "too-short");
        assertThrows(IllegalStateException.class, provider::init);
    }
}
