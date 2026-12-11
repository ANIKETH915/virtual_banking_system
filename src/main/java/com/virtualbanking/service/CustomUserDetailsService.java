package com.virtualbanking.service;

import com.virtualbanking.entity.User;
import com.virtualbanking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (identifier == null || identifier.trim().isEmpty()) {
            throw new UsernameNotFoundException("Username or email cannot be empty");
        }
        String cleanId = identifier.trim();
        User user = userRepository.findByUsernameIgnoreCase(cleanId)
                .or(() -> userRepository.findByEmailIgnoreCase(cleanId))
                .orElseThrow(() -> new UsernameNotFoundException("User not found with username or email: " + cleanId));

        String roleName = user.getRole() != null ? user.getRole().name() : com.virtualbanking.entity.Role.ROLE_USER.name();

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                Collections.singletonList(new SimpleGrantedAuthority(roleName))
        );
    }
}
