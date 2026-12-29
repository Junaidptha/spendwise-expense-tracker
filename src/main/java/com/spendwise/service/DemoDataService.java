package com.spendwise.service;

import com.spendwise.entity.Budget;
import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import com.spendwise.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates a demo user with 6 months of realistic transactions and budgets, so the dashboard
 * looks alive right after the first start. Dates are relative to today, so charts always have data.
 */
@Service
public class DemoDataService {

    public static final String DEMO_EMAIL = "demo@spendwise.com";
    public static final String DEMO_PASSWORD = "Demo@1234"; // public demo login, shown in the README
    static final int MONTHS_OF_HISTORY = 6; // matches the 6-month chart

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final DefaultCategoryService defaultCategoryService;
    private final AlertService alertService;
    private final PasswordEncoder passwordEncoder;

    public DemoDataService(UserRepository userRepository, CategoryRepository categoryRepository,
                           TransactionRepository transactionRepository, BudgetRepository budgetRepository,
                           DefaultCategoryService defaultCategoryService, AlertService alertService,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.defaultCategoryService = defaultCategoryService;
        this.alertService = alertService;
        this.passwordEncoder = passwordEncoder;
    }

    /** @return true if the demo data was created, false if the demo user already existed */
    @Transactional
    public boolean seed() {
        return seed(LocalDate.now());
    }

    boolean seed(LocalDate today) {
        if (userRepository.existsByEmail(DEMO_EMAIL)) {
            return false; // running twice must not create duplicates
        }
        User user = userRepository.save(new User("Demo User", DEMO_EMAIL, passwordEncoder.encode(DEMO_PASSWORD)));
        defaultCategoryService.createDefaultCategories(user);
        Map<String, Category> categories = new HashMap<>();
        for (Category category : categoryRepository.findByUserIdOrderByNameAsc(user.getId())) {
            categories.put(category.getName(), category);
        }

        Random random = new Random(42); // fixed seed: same demo data every time
        Map<String, BigDecimal> spentThisMonth = new HashMap<>();
        for (int back = MONTHS_OF_HISTORY - 1; back >= 0; back--) {
            YearMonth month = YearMonth.from(today).minusMonths(back);
            int lastDay = back == 0 ? today.getDayOfMonth() : month.lengthOfMonth(); // no future dates
            for (Transaction tx : monthTransactions(user, categories, month, lastDay, random)) {
                transactionRepository.save(tx);
                if (back == 0 && tx.getType() == TransactionType.EXPENSE) {
                    spentThisMonth.merge(tx.getCategory().getName(), tx.getAmount(), BigDecimal::add);
                }
            }
        }
        createBudgets(user, categories, YearMonth.from(today), spentThisMonth);
        return true;
    }

    private List<Transaction> monthTransactions(User user, Map<String, Category> cat, YearMonth month,
                                                int lastDay, Random random) {
        List<Transaction> list = new ArrayList<>();
        list.add(tx(user, cat.get("Salary"), TransactionType.INCOME, 60000, month, 1, "Monthly salary"));
        if (random.nextInt(3) == 0) {
            list.add(tx(user, cat.get("Salary"), TransactionType.INCOME, 5000 + random.nextInt(5000), month, Math.min(15, lastDay), "Freelance project"));
        }
        list.add(tx(user, cat.get("Rent"), TransactionType.EXPENSE, 15000, month, Math.min(3, lastDay), "House rent"));
        list.add(tx(user, cat.get("Bills"), TransactionType.EXPENSE, 900 + random.nextInt(600), month, Math.min(5, lastDay), "Electricity bill"));
        list.add(tx(user, cat.get("Bills"), TransactionType.EXPENSE, 799, month, Math.min(8, lastDay), "Internet"));
        addRandom(list, user, cat.get("Food"), 8, 150, 900, month, lastDay, random,
                "Groceries", "Lunch with friends", "Dinner out", "Swiggy order");
        addRandom(list, user, cat.get("Transport"), 5, 60, 450, month, lastDay, random,
                "Metro card recharge", "Auto fare", "Cab to office", "Petrol");
        addRandom(list, user, cat.get("Shopping"), 2, 500, 3000, month, lastDay, random,
                "New shoes", "Online order", "Clothes");
        addRandom(list, user, cat.get("Entertainment"), 2, 200, 1200, month, lastDay, random,
                "Movie tickets", "Streaming subscription", "Concert");
        if (random.nextBoolean()) {
            addRandom(list, user, cat.get("Health"), 1, 300, 1500, month, lastDay, random, "Pharmacy", "Doctor visit");
        }
        return list;
    }

    private void addRandom(List<Transaction> list, User user, Category category, int count, int min, int max,
                           YearMonth month, int lastDay, Random random, String... notes) {
        for (int i = 0; i < count; i++) {
            int day = 1 + random.nextInt(lastDay);
            int amount = min + random.nextInt(max - min + 1);
            list.add(tx(user, category, TransactionType.EXPENSE, amount, month, day, notes[random.nextInt(notes.length)]));
        }
    }

    private Transaction tx(User user, Category category, TransactionType type, int amount, YearMonth month,
                           int day, String note) {
        return new Transaction(BigDecimal.valueOf(amount).setScale(2), type, month.atDay(day), note, category, user);
    }

    /**
     * Budgets are chosen from this month's real spending so that the demo shows all three states:
     * Food 60% used (OK), Transport 90% (WARNING), Entertainment 125% (EXCEEDED), Shopping 50% (OK).
     */
    private void createBudgets(User user, Map<String, Category> cat, YearMonth month, Map<String, BigDecimal> spent) {
        Map<String, Double> targetUsage = Map.of("Food", 0.60, "Transport", 0.90, "Entertainment", 1.25, "Shopping", 0.50);
        for (Map.Entry<String, Double> entry : targetUsage.entrySet()) {
            BigDecimal spentSoFar = spent.getOrDefault(entry.getKey(), BigDecimal.ZERO);
            BigDecimal limit = spentSoFar.signum() == 0
                    ? new BigDecimal("5000.00")
                    : spentSoFar.divide(BigDecimal.valueOf(entry.getValue()), 2, RoundingMode.HALF_UP);
            Budget budget = budgetRepository.save(new Budget(month.toString(), limit, cat.get(entry.getKey()), user));
            alertService.checkBudget(budget); // creates the 80% / 100% alerts just like in normal use
        }
        budgetRepository.save(new Budget(month.toString(), new BigDecimal("16000.00"), cat.get("Rent"), user));
    }
}
