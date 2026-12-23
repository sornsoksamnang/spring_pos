package com.samang.pos.pos_system.dto.shop;

import com.samang.pos.pos_system.entity.OrderPayment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** An order from the public shop. Limits keep one person from emptying the shelves by mistake (or on purpose). */
public record ShopOrderRequestDTO(
        @NotBlank(message = "Your name is required") @Size(max = 100) String name,
        @NotBlank(message = "Your phone number is required") @Size(max = 40) String phone,
        @Size(max = 255, message = "The note can be at most 255 characters") String note,
        @NotEmpty(message = "Your cart is empty")
        @Size(max = 10, message = "An order can have at most 10 different products") List<@Valid Line> items,
        /** KHQR to pay right away, or COUNTER (the default) to pay when collecting. */
        OrderPayment payBy) {

    public ShopOrderRequestDTO(String name, String phone, String note, List<Line> items) {
        this(name, phone, note, items, OrderPayment.COUNTER);
    }

    public record Line(
            @NotNull(message = "Product id is required") Long productId,
            @NotNull @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 5, message = "You can order at most 5 of each product online") Integer quantity) {
    }
}
