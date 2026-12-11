package com.virtualbanking.service;

import com.virtualbanking.dto.ProfileUpdateRequest;
import com.virtualbanking.entity.Role;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserPasswordChangeTest {
    @Test void rejectsPasswordChangeWithoutCurrentPassword() {
        UserRepository repository = mock(UserRepository.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        User user = User.builder().id(1L).username("demo").role(Role.ROLE_USER).password(encoder.encode("old password here")).build();
        when(repository.findByUsername("demo")).thenReturn(Optional.of(user));
        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setPassword("new password here");
        assertThrows(InvalidTransactionException.class, () -> new UserService(repository, encoder).updateProfile("demo", request));
        verify(repository, never()).save(any());
    }
    @Test void rejectsOverlongUtf8PasswordEvenWithCurrentPassword() {
        UserRepository repository = mock(UserRepository.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        User user = User.builder().id(1L).username("demo").role(Role.ROLE_USER).password(encoder.encode("old password here")).build();
        when(repository.findByUsername("demo")).thenReturn(Optional.of(user));
        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setCurrentPassword("old password here");
        request.setPassword("é".repeat(37));
        assertThrows(InvalidTransactionException.class, () -> new UserService(repository, encoder).updateProfile("demo", request));
        verify(repository, never()).save(any());
    }
}
