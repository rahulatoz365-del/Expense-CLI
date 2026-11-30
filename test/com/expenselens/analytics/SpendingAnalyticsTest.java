package com.expenselens.analytics;

import com.expenselens.io.CsvExpenseParser;
import com.expenselens.models.BudgetReport;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

public class SpendingAnalyticsTest {
    private static int passed = 0;

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        ensureAssertionsEnabled();

        runTest("EnumMap category totals and filter+map category sum", SpendingAnalyticsTest::testCategoryTotals);
        runTest("TreeMap subMap() + flatMap() inclusive date-range queries", SpendingAnalyticsTest::testDateRangeQuery);
        runTest("PriorityQueue tracks Top-K largest expenses in descending order", SpendingAnalyticsTest::testTopKPriorityQueue);
        runTest("ArrayDeque undoLastEntry removes from both stack and TreeMap", SpendingAnalyticsTest::testUndoWithArrayDeque);
        runTest("Streams groupingBy, partitioningBy, and Optional.orElseThrow()", SpendingAnalyticsTest::testStreamsAndOptional);
        runTest("End-to-end real CSV analytics & BudgetReport generation", SpendingAnalyticsTest::testEndToEndRealCsv);

        System.out.println("\nALL ANALYTICS TESTS PASSED (" + passed + " tests).");
    }

    private static void testCategoryTotals() {
        SpendingAnalytics analytics = new SpendingAnalytics(List.of(
                new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50.00")),
                new Expense(LocalDate.of(2022, 3, 1), "CUB", Category.FOOD, "Dinner", new BigDecimal("78.00")),
                new Expense(LocalDate.of(2022, 3, 1), "CUB", Category.TRANSPORTATION, "Metro", new BigDecimal("30.00"))
        ));

        EnumMap<Category, BigDecimal> totals = analytics.computeCategoryTotals();
        assert totals.get(Category.FOOD).equals(new BigDecimal("128.00"));
        assert totals.get(Category.TRANSPORTATION).equals(new BigDecimal("30.00"));
        assert totals.get(Category.HOUSEHOLD).equals(new BigDecimal("0.00"));
        assert analytics.getTotalForCategory(Category.FOOD).equals(new BigDecimal("128.00"));
    }

    private static void testDateRangeQuery() {
        Expense dec = new Expense(LocalDate.of(2021, 12, 5), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4800"));
        Expense jan1 = new Expense(LocalDate.of(2022, 1, 8), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4580"));
        Expense jan2 = new Expense(LocalDate.of(2022, 1, 8), "CUB", Category.FOOD, "Lunch", new BigDecimal("120"));
        Expense mar = new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50"));

        SpendingAnalytics analytics = new SpendingAnalytics(List.of(dec, jan1, jan2, mar));

        List<Expense> janRange = analytics.findExpensesInDateRange(
                LocalDate.of(2022, 1, 1),
                LocalDate.of(2022, 1, 31)
        );
        assert janRange.size() == 2;
        assert janRange.contains(jan1) && janRange.contains(jan2);

        // Inclusive boundary check
        List<Expense> exactDay = analytics.findExpensesInDateRange(
                LocalDate.of(2021, 12, 5),
                LocalDate.of(2021, 12, 5)
        );
        assert exactDay.size() == 1 && exactDay.get(0).equals(dec);

        // Invalid range (start > end)
        assertThrows(IllegalArgumentException.class, () -> analytics.findExpensesInDateRange(
                LocalDate.of(2022, 3, 1),
                LocalDate.of(2022, 1, 1)
        ));
    }

    private static void testTopKPriorityQueue() {
        SpendingAnalytics analytics = new SpendingAnalytics(List.of(
                new Expense(LocalDate.of(2022, 1, 1), "CUB", Category.FOOD, "A", new BigDecimal("100")),
                new Expense(LocalDate.of(2022, 1, 2), "CUB", Category.FOOD, "B", new BigDecimal("500")),
                new Expense(LocalDate.of(2022, 1, 3), "CUB", Category.FOOD, "C", new BigDecimal("250")),
                new Expense(LocalDate.of(2022, 1, 4), "CUB", Category.FOOD, "D", new BigDecimal("900")),
                new Expense(LocalDate.of(2022, 1, 5), "CUB", Category.FOOD, "E", new BigDecimal("700")),
                new Expense(LocalDate.of(2022, 1, 6), "CUB", Category.FOOD, "F", new BigDecimal("50"))
        ));

        List<Expense> top3 = analytics.getTopKExpenses(3);
        assert top3.size() == 3;
        assert top3.get(0).getAmount().equals(new BigDecimal("900.00"));
        assert top3.get(1).getAmount().equals(new BigDecimal("700.00"));
        assert top3.get(2).getAmount().equals(new BigDecimal("500.00"));

        assertThrows(IllegalArgumentException.class, () -> analytics.getTopKExpenses(0));
    }

    private static void testUndoWithArrayDeque() {
        SpendingAnalytics analytics = new SpendingAnalytics();
        assert analytics.undoLastEntry().isEmpty();

        Expense e1 = new Expense(LocalDate.of(2022, 3, 1), "CUB", Category.FOOD, "Dinner", new BigDecimal("78"));
        Expense e2 = new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50"));
        analytics.addExpense(e1);
        analytics.addExpense(e2);
        assert analytics.count() == 2;

        // LIFO undo: removes e2 first
        Optional<Expense> undone = analytics.undoLastEntry();
        assert undone.isPresent() && undone.get().equals(e2);
        assert analytics.count() == 1;
        assert analytics.findExpensesInDateRange(LocalDate.of(2022, 3, 2), LocalDate.of(2022, 3, 2)).isEmpty();
        assert analytics.getTotalForCategory(Category.FOOD).equals(new BigDecimal("78.00"));
    }

    private static void testStreamsAndOptional() {
        SpendingAnalytics empty = new SpendingAnalytics();
        assertThrows(NoSuchElementException.class, empty::getLargestExpenseOrThrow);

        SpendingAnalytics analytics = new SpendingAnalytics(List.of(
                new Expense(LocalDate.of(2021, 12, 5), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4800")),
                new Expense(LocalDate.of(2022, 1, 8), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4580")),
                new Expense(LocalDate.of(2022, 1, 9), "CUB", Category.FOOD, "Snacks", new BigDecimal("60"))
        ));

        Map<YearMonth, List<Expense>> byMonth = analytics.groupByMonth();
        assert byMonth.get(YearMonth.of(2021, 12)).size() == 1;
        assert byMonth.get(YearMonth.of(2022, 1)).size() == 2;

        Map<Boolean, List<Expense>> partitioned = analytics.partitionByThreshold(new BigDecimal("1000.00"));
        assert partitioned.get(true).size() == 2;
        assert partitioned.get(false).size() == 1;

        assert analytics.getLargestExpenseOrThrow().getAmount().equals(new BigDecimal("4800.00"));
    }

    private static void testEndToEndRealCsv() throws IOException {
        CsvExpenseParser parser = new CsvExpenseParser();
        List<Expense> expenses = parser.parseFile(Path.of("data/expense_data_1.csv"));

        SpendingAnalytics analytics = new SpendingAnalytics(expenses);
        BudgetReport report = analytics.generateReport("2021-11 to 2022-03", 5);

        assert report.getTotalSpent().equals(new BigDecimal("59024.00"));
        assert report.getCategoryTotals().get(Category.FOOD).equals(new BigDecimal("23396.76"));
        assert report.getCategoryTotals().get(Category.HOUSEHOLD).equals(new BigDecimal("12188.00"));

        List<Expense> top5 = report.getTopExpenses();
        assert top5.size() == 5;
        assert top5.get(0).getAmount().equals(new BigDecimal("4800.00"));
        assert top5.get(1).getAmount().equals(new BigDecimal("4580.00"));
        assert top5.get(2).getAmount().equals(new BigDecimal("2099.00"));
        assert top5.get(3).getAmount().equals(new BigDecimal("1800.00"));
        assert top5.get(4).getAmount().equals(new BigDecimal("1700.00"));
    }

    private static void runTest(String name, ThrowingRunnable test) throws Exception {
        test.run();
        passed++;
        System.out.println("[PASS] " + name);
    }

    private static <T extends Throwable> T assertThrows(Class<T> expectedType, ThrowingRunnable action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expectedType.isInstance(actual)) {
                return expectedType.cast(actual);
            }
            throw new AssertionError(
                    "Expected " + expectedType.getSimpleName() + " but caught " + actual.getClass().getSimpleName(),
                    actual
            );
        }
        throw new AssertionError("Expected " + expectedType.getSimpleName() + " to be thrown, but nothing was thrown.");
    }

    private static void ensureAssertionsEnabled() {
        boolean enabled = false;
        assert enabled = true;
        if (!enabled) {
            throw new IllegalStateException("Assertions are disabled! Run with: java -ea -cp out com.expenselens.analytics.SpendingAnalyticsTest");
        }
    }
}