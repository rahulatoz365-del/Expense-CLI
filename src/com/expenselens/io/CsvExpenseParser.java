package com.expenselens.io;

import com.expenselens.exception.InvalidTransactionException;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class CsvExpenseParser{
    private static final int EXPECTED_COLUMNS = 11;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("M/d/yyyy H:mm");

    public List<Expense> parseFile (Path file) throws IOException{
        List<Expense> expenses = new ArrayList<>();
        try(BufferedReader br = Files.newBufferedReader(file)){
            String header = br.readLine();
            if (header == null){
                return expenses;
            }
            String line;
            int lineNumber = 1;
            while ((line = br.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                Expense expense = parseLine(line, lineNumber);
                if (expense != null) {
                    expenses.add(expense);
                }
            }
        }
        return expenses;
    }
     Expense parseLine(String line, int lineNumber){
        String[] columns = line.split(",",-1);
        if(columns.length != EXPECTED_COLUMNS){
            throw new InvalidTransactionException(
                    "Expected " + EXPECTED_COLUMNS + " columns, found " + columns.length,
                    lineNumber
            );
        }
        String rawDate = columns[0].trim();
        String account = columns[1].trim();
        String rawCategory = columns[2].trim();
        String note = columns[4].trim();
        String rawAmount = columns[5].trim();
        String recordType = columns[6].trim();
        if(recordType.equalsIgnoreCase("income")){
            return null;
        }
        if (!recordType.equalsIgnoreCase("expense")){
            throw new InvalidTransactionException(
                    "Invalid Income/Expense value: '" + recordType + "'",
                    lineNumber
            );
        }
        try{
            LocalDate localDate = LocalDateTime.parse(rawDate, DATE_TIME_FORMATTER).toLocalDate();
            Category category = Category.fromCsvLabel(rawCategory);
            BigDecimal amount = new BigDecimal(rawAmount);
            return new Expense(localDate,account,category,note,amount);
        }catch (DateTimeParseException e){
            throw new InvalidTransactionException(
                    "Invalid date format: '" + rawDate + "'",
                    e,
                    lineNumber
            );
        }catch (NumberFormatException e){
            throw new InvalidTransactionException(
                    "Invalid Amount: '" +  rawAmount + "'",
                    e,
                    lineNumber
            );
        }catch (IllegalArgumentException e){
            throw new InvalidTransactionException(
                    e.getMessage(),
                    e,
                    lineNumber
            );
        }
    }
}
