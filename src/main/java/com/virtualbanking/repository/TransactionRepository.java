package com.virtualbanking.repository;

import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByUsernameOrderByCreatedAtDesc(String username);

    @Query("SELECT t FROM Transaction t WHERE t.username = :username AND " +
           "(:type IS NULL OR t.type = :type) AND " +
           "(:query IS NULL OR LOWER(t.description) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY t.createdAt DESC")
    List<Transaction> searchTransactions(@Param("username") String username,
                                         @Param("type") TransactionType type,
                                         @Param("query") String query);
}
