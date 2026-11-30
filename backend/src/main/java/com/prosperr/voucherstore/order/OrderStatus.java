package com.prosperr.voucherstore.order;

public enum OrderStatus {
    COMPLETED,
    FAILED,
    REVERSED;

    public static OrderStatus parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("orderStatus is missing");
        }
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown orderStatus: " + value);
        }
    }
}
