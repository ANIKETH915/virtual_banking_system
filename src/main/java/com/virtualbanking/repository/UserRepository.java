package com.virtualbanking.repository;

import com.virtualbanking.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query("select u from User u where lower(u.username) = lower(:identifier) or lower(u.email) = lower(:identifier)")
    List<User> findIdentityMatches(@Param("identifier") String identifier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = 'admin'")
    Optional<User> lockIdentityCoordinator();

    @Query("SELECT u FROM User u JOIN u.account a WHERE a.balance BETWEEN :minBalance AND :maxBalance")
    List<User> findUsersByBalanceRange(@Param("minBalance") BigDecimal minBalance, 
                                      @Param("maxBalance") BigDecimal maxBalance);
}
