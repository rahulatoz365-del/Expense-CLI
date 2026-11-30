package com.expenselens.store;

import com.expenselens.models.FinancialRecord;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public class GenericStore<T extends FinancialRecord> implements Iterable<T> {
    private static final BigDecimal ZERO_INR = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private final List<T> records = new ArrayList<>();

    public void add(T record) {
        if (record == null) {
            throw new IllegalArgumentException("Record cannot be null.");
        }
        records.add(record);
    }

    public void addAll(Collection<? extends T> incomingRecords) {
        if (incomingRecords == null) {
            throw new IllegalArgumentException("Incoming records collection cannot be null.");
        }
        for (T record : incomingRecords) {
            if (record == null) {
                throw new IllegalArgumentException("Incoming records cannot contain null elements.");
            }
        }
        records.addAll(incomingRecords);
    }

    public List<T> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(records));
    }

    public int size() {
        return records.size();
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public void clear() {
        records.clear();
    }

    // Possible without casting because T is bounded by FinancialRecord
    public BigDecimal calculateTotalAmount() {
        BigDecimal total = ZERO_INR;
        for (T record : records) {
            total = total.add(record.getAmount());
        }
        return total;
    }

    public List<T> findByDate(LocalDate targetDate) {
        if (targetDate == null) {
            throw new IllegalArgumentException("Target date cannot be null.");
        }
        List<T> matches = new ArrayList<>();
        for (T record : records) {
            if (record.getDate().equals(targetDate)) {
                matches.add(record);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    public List<T> findByMinAmount(BigDecimal minAmount) {
        if (minAmount == null || minAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum amount cannot be null or negative.");
        }
        List<T> matches = new ArrayList<>();
        for (T record : records) {
            if (record.getAmount().compareTo(minAmount) >= 0) {
                matches.add(record);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    @Override
    public Iterator<T> iterator() {
        return getAll().iterator();
    }
}