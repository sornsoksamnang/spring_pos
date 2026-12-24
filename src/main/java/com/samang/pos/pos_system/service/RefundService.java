package com.samang.pos.pos_system.service;

import java.util.List;
import java.math.BigDecimal;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.ExchangeRequestDTO;
import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.entity.AppUser;

public interface RefundService {
    /** Gives back some units of a sale; returns the updated receipt. */
    SaleResponseDTO refund(Long saleId, RefundRequestDTO request, AppUser user);

    /** Cancels a sale that has no refunds: all units go back to stock and it drops out of the reports. */
    /** Takes goods back and sells others against their value in one step; returns the new receipt. */
    SaleResponseDTO exchange(Long saleId, ExchangeRequestDTO request, AppUser user);

    /** What giving these units back would come to, without doing it. */
    BigDecimal quote(Long saleId, List<ProductSoldDTO> items, AppUser user);

    SaleResponseDTO voidSale(Long saleId, String reason, AppUser user);
}
