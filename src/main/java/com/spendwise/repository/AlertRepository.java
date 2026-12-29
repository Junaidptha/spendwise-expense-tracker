package com.spendwise.repository;

import com.spendwise.entity.Alert;
import com.spendwise.entity.AlertLevel;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    List<Alert> findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(Long userId);

    Optional<Alert> findByIdAndUserId(Long id, Long userId);

    boolean existsByBudgetIdAndLevel(Long budgetId, AlertLevel level);

    void deleteByBudgetId(Long budgetId);
}
