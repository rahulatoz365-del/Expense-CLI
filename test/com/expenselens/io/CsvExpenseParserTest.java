package com.expenselens.io;

import com.expenselens.exception.InvalidTransactionException;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class CsvExpenseParserTest {
    private static final String HEADER =
            "Date,Account,Category,Subcategory,Note,INR,Income/Expense,Note,Amount,Currency,Account\n";
    private static int passed = 0;

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        ensureAssertionsEnabled();

        runTest("InvalidTransactionException stores line number and cause", CsvExpenseParserTest::testInvalidTransactionException);
        runTest("Parse full real dataset (data/expense_data_1.csv)", CsvExpenseParserTest::testParseRealDatasetEndToEnd);
        runTest("parseLine handles valid Expense, Income skip, and blank note", CsvExpenseParserTest::testParseLineValidAndIncome);
        runTest("parseLine throws InvalidTransactionException for corrupted rows", CsvExpenseParserTest::testParseLineCorruptedRows);
        runTest("parseFile handles empty, header-only, blank lines, and bad line numbers", CsvExpenseParserTest::testParseFileEdgeCases);
        runTest("parseFile throws IOException for missing file", CsvExpenseParserTest::testParseMissingFileThrowsIOException);

        System.out.println("\nALL IO & EXCEPTION TESTS PASSED (" + passed + " tests).");
    }

    private static void testInvalidTransactionException() {
        InvalidTransactionException ex1 = new InvalidTransactionException("Bad column count", 7);
        assert ex1 instanceof RuntimeException;
        assert ex1.getLineNumber() == 7;
        assert ex1.getMessage().equals("Line 7: Bad column count");
        assert ex1.getCause() == null;

        NumberFormatException cause = new NumberFormatException("For input string: \"abc\"");
        InvalidTransactionException ex2 = new InvalidTransactionException("Invalid Amount", cause, 12);
        assert ex2.getLineNumber() == 12;
        assert ex2.getMessage().equals("Line 12: Invalid Amount");
        assert ex2.getCause() == cause;
    }

    private static void testParseRealDatasetEndToEnd() throws IOException {
        CsvExpenseParser parser = new CsvExpenseParser();
        List<Expense> expenses = parser.parseFile(Path.of("data/expense_data_1.csv"));

        // Exact expense count (277 data rows - 46 Income rows = 231)
        assert expenses.size() == 231 : "Expected 231 expenses, got " + expenses.size();

        // Exact total INR sum across all 231 expenses
        BigDecimal total = BigDecimal.ZERO;
        int noNoteCount = 0;
        Expense usdConvertedRow = null;

        for (Expense expense : expenses) {
            total = total.add(expense.getAmount());
            if (expense.getNote().equals("No note")) {
                noNoteCount++;
            }
            if (expense.getNote().equals("5 star")) {
                usdConvertedRow = expense;
            }
        }

        assert total.equals(new BigDecimal("59024.00")) : "Expected total 59024.00, got " + total;
        assert noNoteCount == 4 : "Expected 4 'No note' rows, got " + noNoteCount;

        // First expense row check (line 2)
        Expense first = expenses.get(0);
        assert first.equals(new Expense(
                LocalDate.of(2022, 3, 2),
                "CUB - online payment",
                Category.FOOD,
                "Brownie",
                new BigDecimal("50.00")
        ));

        // Last expense row check (line 277)
        Expense last = expenses.get(expenses.size() - 1);
        assert last.equals(new Expense(
                LocalDate.of(2021, 11, 21),
                "CUB - online payment",
                Category.FOOD,
                "Lunch",
                new BigDecimal("875.00")
        ));

        // USD-to-INR conversion row check (line 219: $15 USD -> 1120.72 INR, Cash)
        assert usdConvertedRow != null : "Expected '5 star' row to be present";
        assert usdConvertedRow.equals(new Expense(
                LocalDate.of(2021, 12, 8),
                "Cash",
                Category.FOOD,
                "5 star",
                new BigDecimal("1120.72")
        ));
    }

    private static void testParseLineValidAndIncome() {
        CsvExpenseParser parser = new CsvExpenseParser();

        // Standard expense row
        Expense e = parser.parseLine(
                "2/28/2022 11:56,CUB - online payment,Food,,Pizza,339.15,Expense,,339.15,INR,339.15",
                9
        );
        assert e != null;
        assert e.getDate().equals(LocalDate.of(2022, 2, 28));
        assert e.getCategory() == Category.FOOD;
        assert e.getNote().equals("Pizza");
        assert e.getAmount().equals(new BigDecimal("339.15"));

        // Blank note defaults cleanly to "No note"
        Expense blankNote = parser.parseLine(
                "2/26/2022 16:01,CUB - online payment,Social Life,,,1700.0,Expense,,1700.0,INR,1700.0",
                15
        );
        assert blankNote != null;
        assert blankNote.getCategory() == Category.SOCIAL_LIFE;
        assert blankNote.getNote().equals("No note");
        assert blankNote.getAmount().equals(new BigDecimal("1700.00"));

        // Income rows return null (valid row, intentionally skipped)
        assert parser.parseLine(
                "3/1/2022 18:21,CUB - online payment,Other,,From dad,500.00,Income,,500.00,INR,500.00",
                8
        ) == null;
        assert parser.parseLine(
                "3/1/2022 18:21,CUB - online payment,Salary,,Bonus,1000,income,,1000,INR,1000",
                9
        ) == null;
    }

    private static void testParseLineCorruptedRows() {
        CsvExpenseParser parser = new CsvExpenseParser();

        // 1. Too few columns
        InvalidTransactionException fewCols = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Food,missing_cols", 2));
        assert fewCols.getLineNumber() == 2;
        assert fewCols.getMessage().contains("Expected 11 columns");

        // 2. Too many columns
        InvalidTransactionException manyCols = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("a,b,c,d,e,f,g,h,i,j,k,extra", 3));
        assert manyCols.getLineNumber() == 3;

        // 3. Invalid date format
        InvalidTransactionException badDate = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("2022-99-99,CUB,Food,,Dinner,50,Expense,,50,INR,50", 4));
        assert badDate.getLineNumber() == 4;
        assert badDate.getCause() instanceof DateTimeParseException;

        // 4. Non-numeric amount
        InvalidTransactionException badAmount = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Food,,Dinner,abc,Expense,,50,INR,50", 5));
        assert badAmount.getLineNumber() == 5;
        assert badAmount.getCause() instanceof NumberFormatException;

        // 5. Zero amount
        InvalidTransactionException zeroAmount = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Food,,Dinner,0,Expense,,0,INR,0", 6));
        assert zeroAmount.getLineNumber() == 6;
        assert zeroAmount.getCause() instanceof IllegalArgumentException;

        // 6. Negative amount
        InvalidTransactionException negAmount = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Food,,Dinner,-25.50,Expense,,-25.50,INR,-25.50", 7));
        assert negAmount.getLineNumber() == 7;
        assert negAmount.getCause() instanceof IllegalArgumentException;

        // 7. Unknown category
        InvalidTransactionException badCategory = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Crypto,,BTC,500,Expense,,500,INR,500", 8));
        assert badCategory.getLineNumber() == 8;
        assert badCategory.getCause() instanceof IllegalArgumentException;

        // 8. Blank category
        InvalidTransactionException blankCategory = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,,,Tea,20,Expense,,20,INR,20", 9));
        assert blankCategory.getLineNumber() == 9;

        // 9. Unknown Income/Expense flag
        InvalidTransactionException badType = assertThrows(InvalidTransactionException.class,
                () -> parser.parseLine("3/2/2022 10:11,CUB,Food,,Dinner,50,Refund,,50,INR,50", 10));
        assert badType.getLineNumber() == 10;
        assert badType.getMessage().contains("Refund");
    }

    private static void testParseFileEdgeCases() throws Exception {
        CsvExpenseParser parser = new CsvExpenseParser();

        // 1. Empty file
        Path emptyFile = Files.createTempFile("expense-empty-", ".csv");
        try {
            assert parser.parseFile(emptyFile).isEmpty();
        } finally {
            Files.deleteIfExists(emptyFile);
        }

        // 2. Header-only file
        Path headerOnlyFile = Files.createTempFile("expense-header-", ".csv");
        try {
            Files.writeString(headerOnlyFile, HEADER);
            assert parser.parseFile(headerOnlyFile).isEmpty();
        } finally {
            Files.deleteIfExists(headerOnlyFile);
        }

        // 3. Blank lines + Income + Expense mixed
        Path mixedFile = Files.createTempFile("expense-mixed-", ".csv");
        try {
            String content = HEADER
                    + "\n"
                    + "3/2/2022 10:11,CUB - online payment,Food,,Brownie,50,Expense,,50,INR,50\n"
                    + "   \n"
                    + "3/1/2022 18:21,CUB - online payment,Other,,From dad,500,Income,,500,INR,500\n";
            Files.writeString(mixedFile, content);
            List<Expense> parsed = parser.parseFile(mixedFile);
            assert parsed.size() == 1;
            assert parsed.get(0).getNote().equals("Brownie");
        } finally {
            Files.deleteIfExists(mixedFile);
        }

        // 4. Corrupted row on exact line 4 inside a real file
        Path corruptedFile = Files.createTempFile("expense-corrupted-", ".csv");
        try {
            String content = HEADER                                                                       // Line 1
                    + "3/2/2022 10:11,CUB - online payment,Food,,Brownie,50,Expense,,50,INR,50\n"         // Line 2
                    + "\n"                                                                                // Line 3
                    + "3/2/2022 10:11,CUB - online payment,Food,,Broken,NOT_A_NUM,Expense,,0,INR,0\n";    // Line 4
            Files.writeString(corruptedFile, content);

            InvalidTransactionException ex = assertThrows(InvalidTransactionException.class,
                    () -> parser.parseFile(corruptedFile));
            assert ex.getLineNumber() == 4 : "Expected failure on line 4, got " + ex.getLineNumber();
        } finally {
            Files.deleteIfExists(corruptedFile);
        }
    }

    private static void testParseMissingFileThrowsIOException() {
        CsvExpenseParser parser = new CsvExpenseParser();
        assertThrows(IOException.class, () -> parser.parseFile(Path.of("data/does_not_exist_12345.csv")));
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
            throw new IllegalStateException("Assertions are disabled! Run with: java -ea -cp out com.expenselens.io.CsvExpenseParserTest");
        }
    }
}