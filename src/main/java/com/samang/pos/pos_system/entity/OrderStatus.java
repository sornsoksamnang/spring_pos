package com.samang.pos.pos_system.entity;

/** An online order's way through the shop: placed, confirmed by staff, ready to collect, then paid for (or cancelled). */
public enum OrderStatus {
    PENDING, CONFIRMED, READY, COMPLETED, CANCELLED;

    public boolean isOpen() {
        return this == PENDING || this == CONFIRMED || this == READY;
    }
}
