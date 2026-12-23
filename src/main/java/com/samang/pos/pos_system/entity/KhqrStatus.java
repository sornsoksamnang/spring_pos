package com.samang.pos.pos_system.entity;

/** A KHQR waits to be paid until Bakong confirms it, or until it runs out of time. */
public enum KhqrStatus {
    PENDING, PAID, EXPIRED
}
