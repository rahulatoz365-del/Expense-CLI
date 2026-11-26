package com.expenselens.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public class Expense extends FinancialRecord {
    private final Category category;

    public Expense(LocalDate date, String account, Category category, String note, BigDecimal amount) {
        super(date, account, note, amount);
        if (category == null) {
            throw new IllegalArgumentException("Category cannot be null.");
        }
        this.category = category;
    }

    public Category getCategory() {
        return category;
    }

    @Override
    public String getRecordType() {
        return "EXPENSE";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Expense other = (Expense) obj;
        return Objects.equals(getDate(), other.getDate())
                && Objects.equals(getAccount(), other.getAccount())
                && Objects.equals(getNote(), other.getNote())
                && Objects.equals(getAmount(), other.getAmount())
                && category == other.category;
    }

    @Override
    public int hashCode() {
        return Objects.hash(getDate(), getAccount(), getNote(), getAmount(), category);
    }

    @Override
    public String toString() {
        return String.format(
                "%s | %-16s | %-24s | INR %8s",
                getDate(),
                category.getCsvLabel(),
                getNote(),
                getAmount()
        );
    }
}