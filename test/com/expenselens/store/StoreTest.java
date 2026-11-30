package com.expenselens.store;

import com.expenselens.io.CsvExpenseParser;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;
import com.expenselens.models.FinancialRecord;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class StoreTest {
    private static int passed = 0;

    // Second FinancialRecord subclass to prove GenericStore and PECS work across subtypes
    private static final class TestIncomeRecord extends FinancialRecord {
        TestIncomeRecord(LocalDate date, String account, String note, BigDecimal amount) {
            super(date, account, note, amount);
        }

        @Override
        public String getRecordType() {
            return "INCOME";
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        ensureAssertionsEnabled();

        runTest("GenericStore basic add, addAll, iteration, and defensive copies", StoreTest::testGenericStoreBasicOperations);
        runTest("GenericStore bounded methods (total, findByDate, findByMinAmount)", StoreTest::testGenericStoreBoundedOperations);
        runTest("GenericStore works with any FinancialRecord subclass", StoreTest::testGenericStoreWithAnotherSubtype);
        runTest("GenericStore validation rejects invalid inputs", StoreTest::testGenericStoreValidation);
        runTest("RecordExporter.copyRecords PECS covariance and contravariance", StoreTest::testPecsCopyRecords);
        runTest("RecordExporter filtered copy and summary lines", StoreTest::testExporterFilteredAndSummary);
        runTest("RecordExporter validation rejects null lists and elements", StoreTest::testExporterValidation);
        runTest("End-to-end integration: CSV -> GenericStore -> RecordExporter", StoreTest::testEndToEndCsvIntegration);

        System.out.println("\nALL STORE & PECS TESTS PASSED (" + passed + " tests).");
    }

    private static void testGenericStoreBasicOperations() {
        GenericStore<Expense> store = new GenericStore<>();
        assert store.isEmpty();
        assert store.size() == 0;
        assert store.calculateTotalAmount().equals(new BigDecimal("0.00"));

        Expense brownie = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));
        Expense metro = new Expense(LocalDate.of(2022, 3, 1), "CUB - online payment",
                Category.TRANSPORTATION, "Metro", new BigDecimal("30.00"));
        Expense pizza = new Expense(LocalDate.of(2022, 2, 28), "CUB - online payment",
                Category.FOOD, "Pizza", new BigDecimal("339.15"));

        store.add(brownie);
        store.addAll(List.of(metro, pizza));

        assert !store.isEmpty();
        assert store.size() == 3;

        // Iterable support (enhanced for-loop)
        int iteratedCount = 0;
        for (Expense e : store) {
            assert e != null;
            iteratedCount++;
        }
        assert iteratedCount == 3;

        // Returned list must be unmodifiable and detached from internal storage
        List<Expense> snapshot = store.getAll();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(brownie));
        assertThrows(UnsupportedOperationException.class, snapshot::clear);

        store.clear();
        assert store.isEmpty();
        assert snapshot.size() == 3 : "Snapshot should stay intact after store.clear()";
    }

    private static void testGenericStoreBoundedOperations() {
        GenericStore<Expense> store = new GenericStore<>();
        LocalDate marchFirst = LocalDate.of(2022, 3, 1);

        Expense dinner = new Expense(marchFirst, "CUB", Category.FOOD, "Dinner", new BigDecimal("78.00"));
        Expense metro = new Expense(marchFirst, "CUB", Category.TRANSPORTATION, "Metro", new BigDecimal("30.00"));
        Expense rent = new Expense(LocalDate.of(2021, 12, 5), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4800.00"));
        store.addAll(List.of(dinner, metro, rent));

        assert store.calculateTotalAmount().equals(new BigDecimal("4908.00"));

        List<Expense> onMarchFirst = store.findByDate(marchFirst);
        assert onMarchFirst.size() == 2;
        assert onMarchFirst.contains(dinner) && onMarchFirst.contains(metro);
        assert store.findByDate(LocalDate.of(2020, 1, 1)).isEmpty();

        List<Expense> bigPurchases = store.findByMinAmount(new BigDecimal("78.00"));
        assert bigPurchases.size() == 2 : "Boundary >= 78.00 should include Dinner and Rent";
        assert bigPurchases.contains(dinner) && bigPurchases.contains(rent);
        assert store.findByMinAmount(new BigDecimal("5000.00")).isEmpty();
    }

    private static void testGenericStoreWithAnotherSubtype() {
        GenericStore<TestIncomeRecord> incomeStore = new GenericStore<>();
        incomeStore.add(new TestIncomeRecord(LocalDate.of(2022, 3, 1), "CUB", "From dad", new BigDecimal("500")));
        incomeStore.add(new TestIncomeRecord(LocalDate.of(2022, 3, 1), "CUB", "From vicky", new BigDecimal("100")));

        assert incomeStore.size() == 2;
        assert incomeStore.calculateTotalAmount().equals(new BigDecimal("600.00"));
        assert incomeStore.getAll().get(0).getRecordType().equals("INCOME");
    }

    private static void testGenericStoreValidation() {
        GenericStore<Expense> store = new GenericStore<>();
        Expense valid = new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50"));

        assertThrows(IllegalArgumentException.class, () -> store.add(null));
        assertThrows(IllegalArgumentException.class, () -> store.addAll(null));

        // Atomic validation: a list containing a null element must add NOTHING
        List<Expense> withNull = Arrays.asList(valid, null);
        assertThrows(IllegalArgumentException.class, () -> store.addAll(withNull));
        assert store.isEmpty() : "Failed addAll should not partially mutate store";

        assertThrows(IllegalArgumentException.class, () -> store.findByDate(null));
        assertThrows(IllegalArgumentException.class, () -> store.findByMinAmount(null));
        assertThrows(IllegalArgumentException.class, () -> store.findByMinAmount(new BigDecimal("-0.01")));
    }

    private static void testPecsCopyRecords() {
        List<Expense> expenses = List.of(
                new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50.00")),
                new Expense(LocalDate.of(2021, 12, 5), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4800.00"))
        );
        List<TestIncomeRecord> incomes = List.of(
                new TestIncomeRecord(LocalDate.of(2022, 3, 1), "CUB", "From dad", new BigDecimal("500.00"))
        );

        // 1. Multiple subtype producers -> single FinancialRecord consumer
        List<FinancialRecord> combinedLedger = new ArrayList<>();
        int copiedExpenses = RecordExporter.copyRecords(expenses, combinedLedger);
        int copiedIncomes = RecordExporter.copyRecords(incomes, combinedLedger);

        assert copiedExpenses == 2;
        assert copiedIncomes == 1;
        assert combinedLedger.size() == 3 : "copyRecords should append without clearing existing entries";
        assert combinedLedger.get(0).getRecordType().equals("EXPENSE");
        assert combinedLedger.get(2).getRecordType().equals("INCOME");

        // 2. Contravariance: supertype consumer List<Object>
        List<Object> objectSink = new ArrayList<>();
        int copiedToObjects = RecordExporter.copyRecords(expenses, objectSink);
        assert copiedToObjects == 2;
        assert objectSink.size() == 2;
        assert objectSink.get(1) instanceof Expense;

        // 3. Empty producer copies cleanly
        assert RecordExporter.copyRecords(List.of(), combinedLedger) == 0;
        assert combinedLedger.size() == 3;
    }

    private static void testExporterFilteredAndSummary() {
        List<Expense> expenses = List.of(
                new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50.00")),
                new Expense(LocalDate.of(2021, 12, 5), "CUB", Category.HOUSEHOLD, "Rent", new BigDecimal("4800.00"))
        );

        List<FinancialRecord> highValue = new ArrayList<>();
        int count = RecordExporter.copyRecordsAboveAmount(expenses, highValue, new BigDecimal("1000.00"));
        assert count == 1;
        assert highValue.size() == 1;
        assert highValue.get(0).getNote().equals("Rent");

        List<String> lines = RecordExporter.toSummaryLines(expenses);
        assert lines.size() == 2;
        assert lines.get(0).equals("[EXPENSE] 2022-03-02 | Brownie | INR 50.00");
        assert lines.get(1).equals("[EXPENSE] 2021-12-05 | Rent | INR 4800.00");
    }

    private static void testExporterValidation() {
        List<Expense> validList = List.of(
                new Expense(LocalDate.of(2022, 3, 2), "CUB", Category.FOOD, "Brownie", new BigDecimal("50.00"))
        );
        List<FinancialRecord> dest = new ArrayList<>();
        List<Expense> listWithNull = Arrays.asList(validList.get(0), null);

        assertThrows(IllegalArgumentException.class, () -> RecordExporter.copyRecords(null, dest));
        assertThrows(IllegalArgumentException.class, () -> RecordExporter.copyRecords(validList, null));
        assertThrows(IllegalArgumentException.class, () -> RecordExporter.copyRecords(listWithNull, dest));
        assert dest.isEmpty() : "Failed copyRecords must not partially populate dest";

        assertThrows(IllegalArgumentException.class,
                () -> RecordExporter.copyRecordsAboveAmount(validList, dest, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> RecordExporter.toSummaryLines(null));
        assertThrows(IllegalArgumentException.class, () -> RecordExporter.toSummaryLines(listWithNull));
    }

    private static void testEndToEndCsvIntegration() throws IOException {
        CsvExpenseParser parser = new CsvExpenseParser();
        List<Expense> parsed = parser.parseFile(Path.of("data/expense_data_1.csv"));

        GenericStore<Expense> store = new GenericStore<>();
        store.addAll(parsed);

        assert store.size() == 231;
        assert store.calculateTotalAmount().equals(new BigDecimal("59024.00"));

        List<FinancialRecord> archived = new ArrayList<>();
        int exported = RecordExporter.copyRecords(store.getAll(), archived);
        assert exported == 231;
        assert archived.size() == 231;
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
            throw new IllegalStateException("Assertions are disabled! Run with: java -ea -cp out com.expenselens.store.StoreTest");
        }
    }
}