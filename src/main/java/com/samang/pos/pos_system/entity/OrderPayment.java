package com.samang.pos.pos_system.entity;

/** How the shopper chose to pay for an online order at checkout. */
public enum OrderPayment {
    /** Cash, card or QR when collecting. */
    COUNTER,
    /** In advance, by Bakong KHQR, right after placing the order. */
    KHQR
}
