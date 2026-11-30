package com.expenselens.analytics;

import com.expenselens.models.BudgetReport;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.stream.Collectors;

public class SpendingAnalytics {
    private static final BigDecimal ZERO_INR = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    // ArrayDeque used as a LIFO stack for "undo last entry"
    private final Deque<Expense> historyStack = new ArrayDeque<>();

    // TreeMap keeps expenses sorted by date for O(log n) subMap() date-range queries
    private final TreeMap<LocalDate, List<Expense>> dateIndex = new TreeMap<>();

    public SpendingAnalytics() {
    }

    public SpendingAnalytics(List<Expense> initialExpenses) {
        if (initialExpenses == null) {
            throw new IllegalArgumentException("Initial expenses list cannot be null.");
        }
        for (Expense expense : initialExpenses) {
            addExpense(expense);
        }
    }

    public void addExpense(Expense expense) {
        if (expense == null) {
            throw new IllegalArgumentException("Expense cannot be null.");
        }
        historyStack.push(expense);
        dateIndex.computeIfAbsent(expense.getDate(), d -> new ArrayList<>()).add(expense);
    }

    /**
     * Undoes the most recently added expense using ArrayDeque (LIFO)
     * and removes it from the TreeMap date index.
     */
    public Optional<Expense> undoLastEntry() {
        if (historyStack.isEmpty()) {
            return Optional.empty();
        }

        Expense removed = historyStack.pop();
        List<Expense> onDate = dateIndex.get(removed.getDate());
        if (onDate != null) {
            onDate.remove(removed);
            if (onDate.isEmpty()) {
                dateIndex.remove(removed.getDate());
            }
        }
        return Optional.of(removed);
    }

    public int count() {
        return historyStack.size();
    }

    /**
     * Computes total spending per Category using EnumMap.
     */
    public EnumMap<Category, BigDecimal> computeCategoryTotals() {
        EnumMap<Category, BigDecimal> totals = new EnumMap<>(Category.class);
        for (Category category : Category.values()) {
            totals.put(category, ZERO_INR);
        }
        for (Expense expense : historyStack) {
            totals.merge(expense.getCategory(), expense.getAmount(), BigDecimal::add);
        }
        return totals;
    }

    /**
     * Uses TreeMap.subMap() + Stream.flatMap() to fetch all expenses
     * within an inclusive [startDate, endDate] range.
     */
    public List<Expense> findExpensesInDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start and end dates cannot be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date.");
        }

        return dateIndex.subMap(startDate, true, endDate, true)
                .values()
                .stream()
                .flatMap(List::stream)
                .toList();
    }

    /**
     * Tracks the top-K largest expenses using a min-heap PriorityQueue
     * with a lambda Comparator, then returns them sorted largest-first.
     */
    public List<Expense> getTopKExpenses(int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than zero.");
        }

        PriorityQueue<Expense> minHeap = new PriorityQueue<>(
                (a, b) -> a.getAmount().compareTo(b.getAmount())
        );

        for (Expense expense : historyStack) {
            minHeap.offer(expense);
            if (minHeap.size() > k) {
                minHeap.poll();
            }
        }

        List<Expense> topK = new ArrayList<>(minHeap);
        topK.sort((a, b) -> b.getAmount().compareTo(a.getAmount()));
        return Collections.unmodifiableList(topK);
    }

    /**
     * Stream filter + map + reduce to compute total spending for a single category.
     */
    public BigDecimal getTotalForCategory(Category category) {
        if (category == null) {
            throw new IllegalArgumentException("Category cannot be null.");
        }
        return historyStack.stream()
                .filter(e -> e.getCategory() == category)
                .map(Expense::getAmount)
                .reduce(ZERO_INR, BigDecimal::add);
    }

    /**
     * Uses Collectors.groupingBy to group expenses by YearMonth.
     */
    public Map<YearMonth, List<Expense>> groupByMonth() {
        return historyStack.stream()
                .collect(Collectors.groupingBy(e -> YearMonth.from(e.getDate())));
    }

    /**
     * Uses Collectors.partitioningBy to split expenses into
     * high-value (>= threshold) vs. regular (< threshold).
     */
    public Map<Boolean, List<Expense>> partitionByThreshold(BigDecimal threshold) {
        if (threshold == null || threshold.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Threshold cannot be null or negative.");
        }
        return historyStack.stream()
                .collect(Collectors.partitioningBy(e -> e.getAmount().compareTo(threshold) >= 0));
    }

    /**
     * Uses Stream.max + Optional.orElseThrow() to retrieve the largest expense.
     */
    public Expense getLargestExpenseOrThrow() {
        return historyStack.stream()
                .max((a, b) -> a.getAmount().compareTo(b.getAmount()))
                .orElseThrow(() -> new NoSuchElementException("No expenses available to analyze."));
    }

    /**
     * Builds the immutable BudgetReport for all loaded expenses.
     */
    public BudgetReport generateReport(String reportPeriod, int topN) {
        EnumMap<Category, BigDecimal> categoryTotals = computeCategoryTotals();
        BigDecimal totalSpent = historyStack.stream()
                .map(Expense::getAmount)
                .reduce(ZERO_INR, BigDecimal::add);
        List<Expense> topExpenses = getTopKExpenses(topN);

        return new BudgetReport(reportPeriod, totalSpent, categoryTotals, topExpenses);
    }
}