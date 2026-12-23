package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.SaleSummaryDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.util.DateRange;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SaleService {
    SaleResponseDTO sell(SaleDTO saleDTO, AppUser cashier);

    /** Admins see any sale; cashiers only their own. */
    SaleResponseDTO getById(Long saleId, AppUser viewer);

    /** Newest first. Cashiers only get their own sales; admins can filter by cashierId or see all. */
    Page<SaleSummaryDTO> list(DateRange range, Long cashierId, AppUser viewer, Pageable pageable);

    /** A customer's purchases, newest first, any date. Cashiers only see the ones they made. */
    Page<SaleSummaryDTO> listForCustomer(Long customerId, AppUser viewer, Pageable pageable);
}
