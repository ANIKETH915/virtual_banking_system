package com.virtualbanking.repository;

import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Card;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CardRepository extends JpaRepository<Card, Long> {
    Optional<Card> findByAccount(Account account);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Card c WHERE c.id = :id")
    Optional<Card> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "SELECT is_frozen FROM cards WHERE id = :id", nativeQuery = true)
    Boolean readIsFrozenById(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE cards SET is_frozen = :frozen WHERE id = :id", nativeQuery = true)
    int updateIsFrozenById(@Param("id") Long id, @Param("frozen") boolean frozen);
}
