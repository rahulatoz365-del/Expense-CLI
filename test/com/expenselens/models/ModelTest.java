package com.expenselens.models;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModelTest {
    private static int passed = 0;

    public static void main(String[] args) {
        ensureAssertionsEnabled();

        runTest("Category enum lookup and budget checks", ModelTest::testCategoryEnum);
        runTest("FinancialRecord polymorphism and normalization", ModelTest::testFinancialRecordPolymorphismAndNormalization);
        runTest("Expense validation rejects invalid inputs", ModelTest::testExpenseValidation);
        runTest("Expense equals, hashCode, and toString contract", ModelTest::testExpenseEqualsHashCodeAndToString);
        runTest("BudgetReport immutability and defensive copying", ModelTest::testBudgetReportImmutability);
        runTest("BudgetReport validation rejects invalid inputs", ModelTest::testBudgetReportValidation);
        runTest("BudgetReport CLI table formatting", ModelTest::testBudgetReportFormatting);

        System.out.println("\nALL MODEL TESTS PASSED (" + passed + " tests).");
    }

    private static void testCategoryEnum() {
        // Exact, spaced, hyphenated, case-insensitive, and padded CSV labels
        assert Category.fromCsvLabel("Food") == Category.FOOD;
        assert Category.fromCsvLabel("Social Life") == Category.SOCIAL_LIFE;
        assert Category.fromCsvLabel("Self-development") == Category.SELF_DEVELOPMENT;
        assert Category.fromCsvLabel("  transportation  ") == Category.TRANSPORTATION;
        assert Category.fromCsvLabel("HOUSEHOLD") == Category.HOUSEHOLD;

        // Invalid labels
        assertThrows(IllegalArgumentException.class, () -> Category.fromCsvLabel(null));
        assertThrows(IllegalArgumentException.class, () -> Category.fromCsvLabel(""));
        assertThrows(IllegalArgumentException.class, () -> Category.fromCsvLabel("   "));
        assertThrows(IllegalArgumentException.class, () -> Category.fromCsvLabel("Crypto"));

        // Monthly limits & budget boundary checks
        assert Category.FOOD.getMonthlyLimit().equals(new BigDecimal("5000.00"));
        assert !Category.FOOD.isOverBudget(new BigDecimal("4999.99"));
        assert !Category.FOOD.isOverBudget(new BigDecimal("5000.00")); // Exact limit is NOT over
        assert Category.FOOD.isOverBudget(new BigDecimal("5000.01"));
        assert !Category.FOOD.isOverBudget(null);
    }

    private static void testFinancialRecordPolymorphismAndNormalization() {
        FinancialRecord record = new Expense(
                LocalDate.of(2022, 3, 2),
                "  CUB - online payment  ",
                Category.FOOD,
                "   ",
                new BigDecimal("339.156")
        );

        assert record.getRecordType().equals("EXPENSE");
        assert record.getDate().equals(LocalDate.of(2022, 3, 2));
        assert record.getAccount().equals("CUB - online payment");
        assert record.getNote().equals("No note"); // Blank note fallback
        assert record.getAmount().equals(new BigDecimal("339.16")); // Scale 2 HALF_UP

        // Null account and null note fallbacks
        Expense nullTextFields = new Expense(
                LocalDate.of(2022, 1, 10),
                null,
                Category.OTHER,
                null,
                new BigDecimal("50")
        );
        assert nullTextFields.getAccount().equals("Unknown");
        assert nullTextFields.getNote().equals("No note");
        assert nullTextFields.getAmount().equals(new BigDecimal("50.00"));
    }

    private static void testExpenseValidation() {
        LocalDate validDate = LocalDate.of(2022, 2, 1);
        BigDecimal validAmount = new BigDecimal("100.00");

        assertThrows(IllegalArgumentException.class,
                () -> new Expense(null, "Cash", Category.FOOD, "Tea", validAmount));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(validDate, "Cash", null, "Tea", validAmount));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(validDate, "Cash", Category.FOOD, "Tea", null));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(validDate, "Cash", Category.FOOD, "Tea", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(validDate, "Cash", Category.FOOD, "Tea", new BigDecimal("-10.00")));
    }

    private static void testExpenseEqualsHashCodeAndToString() {
        Expense e1 = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50"));
        Expense e2 = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));
        Expense differentAmount = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("51.00"));
        Expense differentCategory = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.OTHER, "Brownie", new BigDecimal("50.00"));
        Expense differentNote = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Cake", new BigDecimal("50.00"));
        Expense differentDate = new Expense(LocalDate.of(2022, 3, 1), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));
        Expense differentAccount = new Expense(LocalDate.of(2022, 3, 2), "Cash",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));

        // Reflexive, symmetric, scale-independent equality + hashCode contract
        assert e1.equals(e1);
        assert e1.equals(e2);
        assert e2.equals(e1);
        assert e1.hashCode() == e2.hashCode();

        // Inequality checks
        assert !e1.equals(differentAmount);
        assert !e1.equals(differentCategory);
        assert !e1.equals(differentNote);
        assert !e1.equals(differentDate);
        assert !e1.equals(differentAccount);
        assert !e1.equals(null);
        assert !e1.equals("not an expense");

        // toString check
        String text = e1.toString();
        assert text.contains("2022-03-02");
        assert text.contains("Food");
        assert text.contains("Brownie");
        assert text.contains("50.00");
    }

    private static void testBudgetReportImmutability() {
        Expense rent = new Expense(LocalDate.of(2021, 12, 5), "CUB - online payment",
                Category.HOUSEHOLD, "Rent", new BigDecimal("4800.00"));

        Map<Category, BigDecimal> inputTotals = new EnumMap<>(Category.class);
        inputTotals.put(Category.HOUSEHOLD, new BigDecimal("4800"));

        List<Expense> inputTop = new ArrayList<>();
        inputTop.add(rent);

        BudgetReport report = new BudgetReport(
                "  2021-12  ",
                new BigDecimal("4800"),
                inputTotals,
                inputTop
        );

        // 1. Mutate caller's original collections after construction
        inputTotals.put(Category.FOOD, new BigDecimal("9999.00"));
        inputTotals.remove(Category.HOUSEHOLD);
        inputTop.clear();

        assert report.getReportPeriod().equals("2021-12");
        assert report.getTotalSpent().equals(new BigDecimal("4800.00"));
        assert report.getCategoryTotals().size() == 1;
        assert report.getCategoryTotals().get(Category.HOUSEHOLD).equals(new BigDecimal("4800.00"));
        assert report.getTopExpenses().size() == 1;
        assert report.getTopExpenses().get(0).equals(rent);

        // 2. Attempting to mutate collections returned by getters must fail
        assertThrows(UnsupportedOperationException.class,
                () -> report.getCategoryTotals().put(Category.FOOD, BigDecimal.TEN));
        assertThrows(UnsupportedOperationException.class,
                () -> report.getTopExpenses().clear());
    }

    private static void testBudgetReportValidation() {
        Map<Category, BigDecimal> validMap = new EnumMap<>(Category.class);
        List<Expense> validList = new ArrayList<>();

        // Null/blank period, null/negative total, null collections
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport(null, BigDecimal.ZERO, validMap, validList));
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("   ", BigDecimal.ZERO, validMap, validList));
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", null, validMap, validList));
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", new BigDecimal("-1.00"), validMap, validList));
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", BigDecimal.ZERO, null, validList));
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", BigDecimal.ZERO, validMap, null));

        // Null key or null value inside categoryTotals map
        Map<Category, BigDecimal> mapWithNullKey = new HashMap<>();
        mapWithNullKey.put(null, BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", BigDecimal.TEN, mapWithNullKey, validList));

        Map<Category, BigDecimal> mapWithNullValue = new EnumMap<>(Category.class);
        mapWithNullValue.put(Category.FOOD, null);
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", BigDecimal.TEN, mapWithNullValue, validList));

        // Null element inside topExpenses list
        List<Expense> listWithNull = new ArrayList<>();
        listWithNull.add(null);
        assertThrows(IllegalArgumentException.class,
                () -> new BudgetReport("2022-01", BigDecimal.ZERO, validMap, listWithNull));

        // Valid empty report (zero total and no expenses)
        BudgetReport emptyReport = new BudgetReport("2022-03", BigDecimal.ZERO, validMap, validList);
        assert emptyReport.formatCliTable().contains("(No expenses recorded)");
    }

    private static void testBudgetReportFormatting() {
        Expense rent = new Expense(LocalDate.of(2021, 12, 5), "CUB - online payment",
                Category.HOUSEHOLD, "Rent", new BigDecimal("4800.00"));
        Expense brownie = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));

        Map<Category, BigDecimal> totals = new EnumMap<>(Category.class);
        totals.put(Category.HOUSEHOLD, new BigDecimal("4800.00")); // Over 4500.00 limit
        totals.put(Category.FOOD, new BigDecimal("50.00"));        // Under 5000.00 limit

        BudgetReport report = new BudgetReport(
                "2021-12",
                new BigDecimal("4850.00"),
                totals,
                List.of(rent, brownie)
        );

        String table = report.formatCliTable();
        assert table.contains("EXPENSE LENS REPORT (2021-12)");
        assert table.contains("Household");
        assert table.contains("4800.00");
        assert table.contains("OVER");
        assert table.contains("OK");
        assert table.contains("TOTAL SPENT");
        assert table.contains("4850.00");
        assert table.contains("1. 2021-12-05");
        assert table.contains("2. 2022-03-02");
    }

    private static void runTest(String name, Runnable test) {
        test.run();
        passed++;
        System.out.println("[PASS] " + name);
    }

    private static <T extends Throwable> void assertThrows(Class<T> expectedType, Runnable action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expectedType.isInstance(actual)) {
                return;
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
            throw new IllegalStateException("Assertions are disabled! Run with: java -ea -cp out com.expenselens.model.ModelTest");
        }
    }
}
