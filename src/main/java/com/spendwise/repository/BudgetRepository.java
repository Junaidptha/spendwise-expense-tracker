package com.spendwise.repository;

import com.spendwise.entity.Budget;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdOrderByMonthDescIdAsc(Long userId);

    List<Budget> findByUserIdAndMonthOrderByIdAsc(Long userId, String month);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    Optional<Budget> findByUserIdAndCategoryIdAndMonth(Long userId, Long categoryId, String month);

    boolean existsByCategoryId(Long categoryId);
}
