package com.virtualbanking.service;

import com.virtualbanking.dto.ProfileUpdateRequest;
import com.virtualbanking.dto.UserProfileResponse;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.ResourceNotFoundException;
import com.virtualbanking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        return UserProfileResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .phone(user.getPhone())
                .email(user.getEmail())
                .gender(user.getGender())
                .role(user.getRole().name())
                .accountNumber(user.getAccount() != null ? user.getAccount().getAccountNumber() : "N/A")
                .balance(user.getAccount() != null ? user.getAccount().getBalance() : null)
                .withdrawalLimit(user.getAccount() != null ? user.getAccount().getWithdrawalLimit() : null)
                .createdAt(user.getCreatedAt())
                .build();
    }

    @Transactional
    public UserProfileResponse updateProfile(String currentUsername, ProfileUpdateRequest request) {
        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUsername));

        if (request.getField() != null && request.getNewValue() != null && !request.getNewValue().isBlank()) {
            String field = request.getField().toLowerCase();
            String newValue = request.getNewValue().trim();

            switch (field) {
                case "username":
                    throw new InvalidTransactionException("Username cannot be changed.");

                case "password":
                    changePassword(user, request.getCurrentPassword(), request.getNewValue());
                    break;

                case "phone":
                    user.setPhone(newValue);
                    break;

                case "email":
                    validateEmailIdentity(user, newValue);
                    user.setEmail(newValue);
                    break;

                case "gender":
                    user.setGender(newValue.toLowerCase());
                    break;

                default:
                    throw new InvalidTransactionException("Invalid profile field: " + field);
            }
        } else {
            boolean updated = false;
            if (request.getEmail() != null && !request.getEmail().isBlank()) {
                String newEmail = request.getEmail().trim();
                validateEmailIdentity(user, newEmail);
                user.setEmail(newEmail);
                updated = true;
            }
            if (request.getPhone() != null && !request.getPhone().isBlank()) {
                user.setPhone(request.getPhone().trim());
                updated = true;
            }
            if (request.getGender() != null && !request.getGender().isBlank()) {
                user.setGender(request.getGender().trim().toLowerCase());
                updated = true;
            }
            if (request.getPassword() != null && !request.getPassword().isBlank()) {
                changePassword(user, request.getCurrentPassword(), request.getPassword());
                updated = true;
            }
            if (!updated) {
                throw new InvalidTransactionException("No valid profile fields provided for update");
            }
        }

        User updatedUser = userRepository.save(user);

        return UserProfileResponse.builder()
                .id(updatedUser.getId())
                .username(updatedUser.getUsername())
                .phone(updatedUser.getPhone())
                .email(updatedUser.getEmail())
                .gender(updatedUser.getGender())
                .role(updatedUser.getRole().name())
                .accountNumber(updatedUser.getAccount() != null ? updatedUser.getAccount().getAccountNumber() : "N/A")
                .balance(updatedUser.getAccount() != null ? updatedUser.getAccount().getBalance() : null)
                .withdrawalLimit(updatedUser.getAccount() != null ? updatedUser.getAccount().getWithdrawalLimit() : null)
                .createdAt(updatedUser.getCreatedAt())
                .build();
    }

    private void changePassword(User user, String current, String replacement) {
        if (current == null || !passwordEncoder.matches(current, user.getPassword())) {
            throw new InvalidTransactionException("Current password is incorrect.");
        }
        if (replacement == null || replacement.isBlank() || replacement.length() < 12 || replacement.length() > 72
                || replacement.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new InvalidTransactionException("Use at least 12 characters and at most 72 UTF-8 bytes.");
        }
        user.setPassword(passwordEncoder.encode(replacement));
    }

    private void validateEmailIdentity(User user, String email) {
        userRepository.lockIdentityCoordinator().orElseThrow(() -> new IllegalStateException("Identity coordinator unavailable"));
        if (userRepository.findIdentityMatches(email).stream().anyMatch(match -> !match.getId().equals(user.getId())))
            throw new InvalidTransactionException("Unable to update with these details.");
        if (email.equalsIgnoreCase(user.getUsername()))
            throw new InvalidTransactionException("Unable to update with these details.");
    }
}
