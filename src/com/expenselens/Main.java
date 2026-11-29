package com.expenselens;


import com.expenselens.models.BudgetReport;
import com.expenselens.models.Category;
import com.expenselens.models.Expense;
import com.expenselens.models.FinancialRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public class Main{
    public static void main(String[] args){
        // Polymorphism of Financial Record
        FinancialRecord record = new Expense(
                LocalDate.of(2021, 12, 5),
                "CUB - online payment",
                Category.fromCsvLabel("household"),
                "Rent",
                new BigDecimal("4800")
        );
        System.out.println("Record Type: " + record.getRecordType());
        // Equals and hashcode check
        Expense expense1 = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50"));
        Expense expense2 = new Expense(LocalDate.of(2022, 3, 2), "CUB - online payment",
                Category.FOOD, "Brownie", new BigDecimal("50.00"));
        System.out.println("Equal function check: " + expense1.equals(expense2));
        System.out.println("Hashcode check: " + (expense1.hashCode() == expense2.hashCode()));
        // Blank note check
        Expense blank = new Expense(LocalDate.of(2022, 2, 26), "CUB - online payment",
                Category.fromCsvLabel("Social Life"), "", new BigDecimal("1700.0"));
        // Defensive Copying and CLI table test
        Map<Category,BigDecimal> map = new EnumMap<>(Category.class);
        map.put(Category.HOUSEHOLD, new BigDecimal("4800.00"));
        map.put(Category.SOCIAL_LIFE, new BigDecimal("1700.00"));
        map.put(Category.FOOD, new BigDecimal("50.00"));
        List<Expense> list = new ArrayList<>(List.of( (Expense) record , blank , expense1));
        BudgetReport report = new BudgetReport(
                "2021-12 Sample",
                new BigDecimal("6550.00"),
                map,
                list
        );
        map.clear();
        list.clear();
        System.out.println();
        System.out.println(report.formatCliTable());
    }
}