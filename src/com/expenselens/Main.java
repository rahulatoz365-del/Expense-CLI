package com.expenselens;

import com.expenselens.analytics.SpendingAnalytics;
import com.expenselens.exception.InvalidTransactionException;
import com.expenselens.io.CsvExpenseParser;
import com.expenselens.models.BudgetReport;
import com.expenselens.models.Expense;
import com.expenselens.models.FinancialRecord;
import com.expenselens.store.GenericStore;
import com.expenselens.store.RecordExporter;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Main {
    private static final String DEFAULT_CSV_PATH = "data/expense_data_1.csv";

    public static void main(String[] args) {
        Path csvPath = Path.of(args.length > 0 ? args[0] : DEFAULT_CSV_PATH);
        CsvExpenseParser parser = new CsvExpenseParser();

        try {
            // Step 2: Parse CSV safely with BufferedReader & custom exceptions
            List<Expense> parsedExpenses = parser.parseFile(csvPath);

            // Step 3: Store in bounded GenericStore & archive via PECS exporter
            GenericStore<Expense> store = new GenericStore<>();
            store.addAll(parsedExpenses);
            List<FinancialRecord> auditArchive = new ArrayList<>();
            RecordExporter.copyRecords(store.getAll(), auditArchive);

            // Step 4: Analyze with EnumMap, TreeMap, PriorityQueue, ArrayDeque, Streams & Optional
            SpendingAnalytics analytics = new SpendingAnalytics(store.getAll());
            BudgetReport report = analytics.generateReport("2021-11 to 2022-03", 5);

            // Print formatted console report (category totals + Top-5 expenses)
            System.out.println(report.formatCliTable());

            // Quick analytics highlights
            LocalDate rangeStart = LocalDate.of(2022, 1, 1);
            LocalDate rangeEnd = LocalDate.of(2022, 1, 31);
            List<Expense> janExpenses = analytics.findExpensesInDateRange(rangeStart, rangeEnd);

            Map<Boolean, List<Expense>> partitioned =
                    analytics.partitionByThreshold(new BigDecimal("1000.00"));

            System.out.println();
            System.out.println("ANALYTICS HIGHLIGHTS:");
            System.out.println("  Total Records Analyzed : " + analytics.count());
            System.out.println("  Archived via PECS      : " + auditArchive.size());
            System.out.println("  Jan 2022 Transactions  : " + janExpenses.size());
            System.out.println("  High-Value (>= 1000)   : " + partitioned.get(true).size());
            System.out.println("  Largest Single Expense : " + analytics.getLargestExpenseOrThrow());
        } catch (IOException e) {
            System.err.println("I/O error reading file '" + csvPath + "': " + e.getMessage());
        } catch (InvalidTransactionException e) {
            System.err.println("Data validation error -> " + e.getMessage());
        }
    }
}