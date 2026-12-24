package com.samang.pos.pos_system.entity;

public enum PaymentMethod {
    CASH,
    CARD,
    QR,
    /** Paid in more than one way; the parts are in sale_payments. Never sent by the till. */
    SPLIT,
    /** Value of goods returned in an exchange. Never sent by the till. */
    CREDIT
}
