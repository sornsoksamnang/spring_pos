package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.entity.AppUser;

public interface RefundService {
    /** Gives back some units of a sale; returns the updated receipt. */
    SaleResponseDTO refund(Long saleId, RefundRequestDTO request, AppUser user);

    /** Cancels a sale that has no refunds: all units go back to stock and it drops out of the reports. */
    SaleResponseDTO voidSale(Long saleId, String reason, AppUser user);
}
