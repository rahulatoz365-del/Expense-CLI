# Expense Lens CLI

A zero-framework Java command-line **Personal Expense & Budget Analyzer** that parses CSV expense logs safely, models financial records with `BigDecimal` and immutable snapshots, applies bounded generics and PECS wildcards, and analyzes spending using specialized collections, Java Streams, and `Optional`[cite: 1, 2].

## Overview

`expense-lens-cli` reads a multi-column transaction CSV (`data/expense_data_1.csv`), filters out non-expense (`Income`) entries, normalizes monetary amounts using `BigDecimal`, enforces monthly category budgets, and prints a formatted CLI spending summary alongside Top-5 largest purchases and analytics highlights[cite: 2].

### Dataset Quirks Handled Out of the Box
* **Redundant / mixed columns:** The 11-column export includes empty columns (`Subcategory`, duplicate `Note`), repeated fields, and a foreign-currency row (`$15.00 USD` converted to `1120.72 INR`); the parser reads the normalized `INR` column and ignores redundant columns.
* **Blank notes & non-identifier category labels:** Empty `Note` cells fall back to `"No note"`, and labels containing spaces or hyphens (`Social Life`, `Self-development`) map cleanly via `Category.fromCsvLabel(...)`[cite: 2].
* **Mixed decimal scales:** Raw values like `50` and `50.00` are normalized to scale `2` (`RoundingMode.HALF_UP`) so `equals()` and `hashCode()` stay consistent[cite: 2].

## Project Structure

```text
expense-lens-cli/
├── data/
│   └── expense_data_1.csv
├── src/
│   └── com/
│       └── expenselens/
│           ├── Main.java
│           ├── analytics/
│           │   └── SpendingAnalytics.java
│           ├── exception/
│           │   └── InvalidTransactionException.java
│           ├── io/
│           │   └── CsvExpenseParser.java
│           ├── models/
│           │   ├── BudgetReport.java
│           │   ├── Category.java
│           │   ├── Expense.java
│           │   └── FinancialRecord.java
│           └── store/
│               ├── GenericStore.java
│               └── RecordExporter.java
├── test/
│   └── com/
│       └── expenselens/
│           ├── analytics/
│           │   └── SpendingAnalyticsTest.java
│           ├── io/
│           │   └── CsvExpenseParserTest.java
│           ├── models/
│           │   └── ModelTest.java
│           └── store/
│               └── StoreTest.java
├── out/
├── .gitignore
└── README.md
```

## Key Components & Important Functions

* **Models (`com.expenselens.models`)**
  * `Category`: Enum defining expense categories and monthly INR limits using `BigDecimal` (constructed from `String` values to avoid floating-point precision loss)[cite: 2]. Key methods: `fromCsvLabel(String)` resolves raw CSV labels case-insensitively, and `isOverBudget(BigDecimal)` checks whether spending exceeds `monthlyLimit`.
  * `FinancialRecord`: Abstract base class holding shared `private final` fields (`date`, `account`, `note`, `amount`), validating non-null dates and positive amounts, normalizing scale to `2`, and declaring the abstract `getRecordType()` method[cite: 2].
  * `Expense`: Concrete subclass extending `FinancialRecord` with a `Category` field, implementing `getRecordType()` (`"EXPENSE"`), and overriding `equals()`, `hashCode()`, and `toString()`[cite: 2].
  * `BudgetReport`: `final` immutable report class with `private final` fields and zero setters[cite: 2]. Defensively copies `categoryTotals` and `topExpenses` in the constructor and returns unmodifiable copies from getters so external mutations cannot corrupt a generated report[cite: 1, 2]. `formatCliTable()` builds the aligned console report with `StringBuilder`[cite: 2].

* **CSV Parser & Custom Exception (`com.expenselens.io`, `com.expenselens.exception`)**
  * `InvalidTransactionException`: Unchecked `RuntimeException` subclass carrying `lineNumber` and optional `Throwable cause` so malformed rows report exact line numbers and root causes without forcing boilerplate `try-catch` everywhere[cite: 1].
  * `CsvExpenseParser`: Uses `BufferedReader` inside try-with-resources (`Files.newBufferedReader`) for fast, auto-closing file reads[cite: 1, 2]. `parseFile(Path)` reads the header, skips blank lines, and delegates row parsing to `parseLine(String, int)`, which returns `null` for `Income` rows and wraps invalid column counts, dates, amounts, categories, or types in `InvalidTransactionException`[cite: 1, 2].

* **Generic Store & PECS Exporter (`com.expenselens.store`)**
  * `GenericStore<T extends FinancialRecord>`: Bounded generic `Iterable` container that enforces `FinancialRecord` subtypes at compile time, allowing direct calls to `getAmount()` and `getDate()` without casting, while returning unmodifiable snapshots from `getAll()`[cite: 1]. Key methods: `add`, `addAll`, `calculateTotalAmount`, `findByDate`, and `findByMinAmount`.
  * `RecordExporter`: Static utility applying **PECS** (*Producer Extends, Consumer Super*)[cite: 1]. `copyRecords(List<? extends FinancialRecord> src, List<? super FinancialRecord> dest)` reads safely from any subtype list (e.g., `List<Expense>`) and writes into any supertype destination (e.g., `List<FinancialRecord>` or `List<Object>`)[cite: 1].

* **Analytics Engine (`com.expenselens.analytics`)**
  * `SpendingAnalytics`: Combines specialized collections, Streams, and `Optional`[cite: 1].
    * `computeCategoryTotals()`: Aggregates spending into an `EnumMap<Category, BigDecimal>` keyed by enum ordinal[cite: 1].
    * `findExpensesInDateRange(LocalDate, LocalDate)`: Queries a `TreeMap<LocalDate, List<Expense>>` via `subMap(start, true, end, true)` and flattens matching daily lists with `Stream.flatMap`[cite: 1].
    * `getTopKExpenses(int)`: Maintains a size-`k` min-heap `PriorityQueue<Expense>` with a lambda `Comparator` to track the largest expenses and returns them sorted descending[cite: 1].
    * `addExpense(Expense)` & `undoLastEntry()`: Uses an `ArrayDeque<Expense>` as a LIFO stack to undo the most recent entry and keep `dateIndex` synchronized, returning `Optional<Expense>`[cite: 1].
    * `getTotalForCategory`, `groupByMonth`, `partitionByThreshold`, and `getLargestExpenseOrThrow`: Demonstrate `filter`, `map`, `Collectors.groupingBy`, `Collectors.partitioningBy`, and `Optional.orElseThrow()`[cite: 1].

* **CLI Entry Point (`com.expenselens.Main`)**
  * Coordinates the pipeline from CSV file path (`args[0]` or `data/expense_data_1.csv`) through `CsvExpenseParser`, `GenericStore`, `RecordExporter`, and `SpendingAnalytics`, printing the formatted `BudgetReport` table and summary highlights while handling `IOException` and `InvalidTransactionException` cleanly[cite: 1, 2].

## Getting Started

### Prerequisites
* **JDK 17+** (`javac` and `java` available on your `PATH`)[cite: 2]

### Compile & Run (Windows PowerShell)

```powershell
mkdir out -Force | Out-Null
javac -d out (Get-ChildItem src, test -Recurse -Filter *.java).FullName

# Run the CLI tool (defaults to data/expense_data_1.csv)
java -cp out com.expenselens.Main

# Or pass a custom CSV path as an argument
java -cp out com.expenselens.Main data/custom_expenses.csv
```

### Compile & Run (Linux / macOS / Bash)

```bash
mkdir -p out
javac -d out $(find src test -name "*.java")

java -cp out com.expenselens.Main
```

## Running Tests

All test suites use Java `assert` statements and require `-ea` (enable assertions):

```powershell
java -ea -cp out com.expenselens.models.ModelTest
java -ea -cp out com.expenselens.io.CsvExpenseParserTest
java -ea -cp out com.expenselens.store.StoreTest
java -ea -cp out com.expenselens.analytics.SpendingAnalyticsTest
```

## Sample Output

```text
====================================================================
               EXPENSE LENS REPORT (2021-11 to 2022-03)
====================================================================
Category           |  Spent (INR) | Budget (INR) | Status
--------------------------------------------------------------------
Food               |     24502.48 |      5000.00 | OVER
Household          |     12188.00 |      4500.00 | OVER
Transportation     |      9203.80 |      2000.00 | OVER
Apparel            |      3388.00 |      1500.00 | OVER
Social Life        |      2513.72 |      1000.00 | OVER
Education          |      1400.00 |      1500.00 | OK
Self-development   |       400.00 |      1000.00 | OK
Beauty             |       196.00 |       500.00 | OK
Gift               |       115.00 |       500.00 | OK
Other              |      5117.00 |      1500.00 | OVER
--------------------------------------------------------------------
TOTAL SPENT        |     59024.00
====================================================================

TOP EXPENSES:
  1. 2021-12-05 | Household        | Rent                     | INR  4800.00
  2. 2022-01-08 | Household        | Rent                     | INR  4580.00
  3. 2022-02-08 | Household        | Bean bag                 | INR  2099.00
  4. 2021-12-05 | Apparel          | Full hand and a hoodie   | INR  1800.00
  5. 2022-02-26 | Social Life      | No note                  | INR  1700.00
====================================================================
```