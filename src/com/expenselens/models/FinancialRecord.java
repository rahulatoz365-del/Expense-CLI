package com.expenselens.models;

import java.math.*;
import java.time.LocalDate;

public abstract class FinancialRecord {
    private final LocalDate date;
    private final String account;
    private final String note;
    private final BigDecimal amount;

    protected FinancialRecord(LocalDate date, String account, String note, BigDecimal amount) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }

        this.date = date;
        this.account = (account == null || account.isBlank()) ? "Unknown" : account.trim();
        this.note = (note == null || note.isBlank()) ? "No note" : note.trim();
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDate getDate() {
        return date;
    }

    public String getAccount() {
        return account;
    }

    public String getNote() {
        return note;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public abstract String getRecordType();
}