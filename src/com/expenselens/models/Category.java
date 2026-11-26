package com.expenselens.models;

import java.math.*;

public enum Category {
    FOOD("Food", "5000.00"),
    HOUSEHOLD("Household", "4500.00"),
    TRANSPORTATION("Transportation", "2000.00"),
    APPAREL("Apparel", "1500.00"),
    SOCIAL_LIFE("Social Life", "1000.00"),
    EDUCATION("Education", "1500.00"),
    SELF_DEVELOPMENT("Self-development", "1000.00"),
    BEAUTY("Beauty", "500.00"),
    GIFT("Gift", "500.00"),
    OTHER("Other", "1500.00");

    private final String csvLabel;
    private final BigDecimal monthlyLimit;

    Category(String csvLabel, String monthlyLimit) {
        this.csvLabel = csvLabel;
        this.monthlyLimit = new BigDecimal(monthlyLimit).setScale(2, RoundingMode.HALF_UP);
    }

    public String getCsvLabel() {
        return csvLabel;
    }

    public BigDecimal getMonthlyLimit() {
        return monthlyLimit;
    }

    public boolean isOverBudget(BigDecimal spent) {
        if (spent == null) {
            return false;
        }
        return spent.compareTo(this.monthlyLimit) > 0;
    }

    public static Category fromCsvLabel(String rawLabel) {
        if (rawLabel == null || rawLabel.isBlank()) {
            throw new IllegalArgumentException("Category label cannot be null or blank.");
        }
        String normalized = rawLabel.trim();
        for (Category category : Category.values()) {
            if (category.csvLabel.equalsIgnoreCase(normalized)) {
                return category;
            }
        }
        throw new IllegalArgumentException("Unknown expense category: " + rawLabel);
    }
}