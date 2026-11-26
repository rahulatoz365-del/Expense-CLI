package com.expenselens.models;

import java.math.*;
import java.util.*;

public final class BudgetReport {
    private static final BigDecimal ZERO_INR = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final String reportPeriod;
    private final BigDecimal totalSpent;
    private final Map<Category, BigDecimal> categoryTotals;
    private final List<Expense> topExpenses;

    public BudgetReport(
            String reportPeriod,
            BigDecimal totalSpent,
            Map<Category, BigDecimal> categoryTotals,
            List<Expense> topExpenses
    ) {
        if (reportPeriod == null || reportPeriod.isBlank()) {
            throw new IllegalArgumentException("Report period cannot be null or blank.");
        }
        if (totalSpent == null || totalSpent.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total spent cannot be null or negative.");
        }
        if (categoryTotals == null) {
            throw new IllegalArgumentException("Category totals map cannot be null.");
        }
        if (topExpenses == null) {
            throw new IllegalArgumentException("Top expenses list cannot be null.");
        }

        this.reportPeriod = reportPeriod.trim();
        this.totalSpent = totalSpent.setScale(2, RoundingMode.HALF_UP);

        // Defensive copy of the incoming Map
        EnumMap<Category, BigDecimal> totalsCopy = new EnumMap<>(Category.class);
        for (Map.Entry<Category, BigDecimal> entry : categoryTotals.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException("Category totals cannot contain null keys or values.");
            }
            totalsCopy.put(entry.getKey(), entry.getValue().setScale(2, RoundingMode.HALF_UP));
        }
        this.categoryTotals = totalsCopy;

        // Defensive copy of the incoming List
        List<Expense> expensesCopy = new ArrayList<>(topExpenses.size());
        for (Expense expense : topExpenses) {
            if (expense == null) {
                throw new IllegalArgumentException("Top expenses list cannot contain null entries.");
            }
            expensesCopy.add(expense);
        }
        this.topExpenses = expensesCopy;
    }

    public String getReportPeriod() {
        return reportPeriod;
    }

    public BigDecimal getTotalSpent() {
        return totalSpent;
    }

    public Map<Category, BigDecimal> getCategoryTotals() {
        EnumMap<Category, BigDecimal> copy = new EnumMap<>(Category.class);
        copy.putAll(this.categoryTotals);
        return Collections.unmodifiableMap(copy);
    }

    public List<Expense> getTopExpenses() {
        return Collections.unmodifiableList(new ArrayList<>(this.topExpenses));
    }

    public String formatCliTable() {
        StringBuilder sb = new StringBuilder();
        String divider = "--------------------------------------------------------------------\n";

        sb.append("====================================================================\n");
        sb.append(String.format("               EXPENSE LENS REPORT (%s)%n", reportPeriod));
        sb.append("====================================================================\n");
        sb.append(String.format("%-18s | %12s | %12s | %-10s%n",
                "Category", "Spent (INR)", "Budget (INR)", "Status"));
        sb.append(divider);

        for (Category category : Category.values()) {
            BigDecimal spent = categoryTotals.getOrDefault(category, ZERO_INR);
            String status = category.isOverBudget(spent) ? "OVER" : "OK";
            sb.append(String.format("%-18s | %12s | %12s | %-10s%n",
                    category.getCsvLabel(),
                    spent,
                    category.getMonthlyLimit(),
                    status));
        }

        sb.append(divider);
        sb.append(String.format("%-18s | %12s%n", "TOTAL SPENT", totalSpent));
        sb.append("====================================================================\n\n");

        sb.append("TOP EXPENSES:\n");
        if (topExpenses.isEmpty()) {
            sb.append("  (No expenses recorded)\n");
        } else {
            for (int i = 0; i < topExpenses.size(); i++) {
                sb.append(String.format("  %d. %s%n", i + 1, topExpenses.get(i)));
            }
        }
        sb.append("====================================================================");

        return sb.toString();
    }
}