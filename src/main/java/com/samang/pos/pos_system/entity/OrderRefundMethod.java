package com.samang.pos.pos_system.entity;

/** How a cancelled order's KHQR payment was given back: from the bank account, or in cash from the drawer. */
public enum OrderRefundMethod {
    TRANSFER, CASH
}
