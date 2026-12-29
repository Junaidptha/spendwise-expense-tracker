package com.spendwise.repository;

import com.spendwise.dto.CategorySpend;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    boolean existsByCategoryId(Long categoryId);

    /** Total of one category for a date range (0 when there are no rows). Used for budgets. */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.user.id = :userId and t.category.id = :categoryId
              and t.type = :type and t.date between :from and :to""")
    BigDecimal sumByCategory(@Param("userId") Long userId, @Param("categoryId") Long categoryId,
                             @Param("type") TransactionType type,
                             @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Total income or expense of a user for a date range (0 when there are no rows). */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.user.id = :userId and t.type = :type and t.date between :from and :to""")
    BigDecimal sumByType(@Param("userId") Long userId, @Param("type") TransactionType type,
                         @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Totals per category (biggest first). "new ...CategorySpend(...)" builds our DTO straight from the query. */
    @Query("""
            select new com.spendwise.dto.CategorySpend(c.name, sum(t.amount))
            from Transaction t join t.category c
            where t.user.id = :userId and t.type = :type and t.date between :from and :to
            group by c.name
            order by sum(t.amount) desc""")
    List<CategorySpend> sumGroupedByCategory(@Param("userId") Long userId, @Param("type") TransactionType type,
                                             @Param("from") LocalDate from, @Param("to") LocalDate to);
}
