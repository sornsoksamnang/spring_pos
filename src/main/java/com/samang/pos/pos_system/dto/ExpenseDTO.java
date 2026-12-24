package com.samang.pos.pos_system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Money spent on something other than stock. fromDrawer takes it out of your open shift. */
public record ExpenseDTO(Long id, @NotNull(message = "Date is required") @PastOrPresent(message = "The date can not be in the future") LocalDate spentOn,
        @NotBlank(message = "Category is required") @Size(max = 60) String category,
        @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be more than 0") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Size(max = 255) String note, Boolean fromDrawer, String branchName, String userName) {
}
