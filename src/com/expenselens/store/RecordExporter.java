package com.expenselens.store;

import com.expenselens.models.FinancialRecord;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class RecordExporter {
    private RecordExporter() {
        // Utility class
    }

    /**
     * PECS (Producer Extends, Consumer Super):
     * - src produces FinancialRecord instances (or any subclass like Expense).
     * - dest consumes FinancialRecord instances (accepts List<FinancialRecord> or List<Object>).
     */
    public static int copyRecords(
            List<? extends FinancialRecord> src,
            List<? super FinancialRecord> dest
    ) {
        if (src == null) {
            throw new IllegalArgumentException("Source list cannot be null.");
        }
        if (dest == null) {
            throw new IllegalArgumentException("Destination list cannot be null.");
        }

        for (FinancialRecord record : src) {
            if (record == null) {
                throw new IllegalArgumentException("Source list cannot contain null records.");
            }
        }

        int copied = 0;
        for (FinancialRecord record : src) {
            dest.add(record);
            copied++;
        }
        return copied;
    }

    public static int copyRecordsAboveAmount(
            List<? extends FinancialRecord> src,
            List<? super FinancialRecord> dest,
            BigDecimal minAmount
    ) {
        if (src == null || dest == null) {
            throw new IllegalArgumentException("Source and destination lists cannot be null.");
        }
        if (minAmount == null || minAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum amount cannot be null or negative.");
        }

        int copied = 0;
        for (FinancialRecord record : src) {
            if (record == null) {
                throw new IllegalArgumentException("Source list cannot contain null records.");
            }
            if (record.getAmount().compareTo(minAmount) >= 0) {
                dest.add(record);
                copied++;
            }
        }
        return copied;
    }

    // Producer-only wildcard: reads from any FinancialRecord subtype list
    public static List<String> toSummaryLines(List<? extends FinancialRecord> src) {
        if (src == null) {
            throw new IllegalArgumentException("Source list cannot be null.");
        }

        List<String> lines = new ArrayList<>(src.size());
        for (FinancialRecord record : src) {
            if (record == null) {
                throw new IllegalArgumentException("Source list cannot contain null records.");
            }
            lines.add(String.format("[%s] %s | %s | INR %s",
                    record.getRecordType(),
                    record.getDate(),
                    record.getNote(),
                    record.getAmount()));
        }
        return lines;
    }
}