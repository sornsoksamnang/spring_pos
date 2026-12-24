package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.report.StaffSalesDTO;
import com.samang.pos.pos_system.dto.report.DailySalesDTO;
import com.samang.pos.pos_system.dto.report.LowStockDTO;
import com.samang.pos.pos_system.dto.report.SalesSummaryReportDTO;
import com.samang.pos.pos_system.dto.report.TopProductDTO;
import com.samang.pos.pos_system.util.DateRange;

import java.util.List;

public interface ReportService {
    SalesSummaryReportDTO summary(DateRange range);

    List<DailySalesDTO> daily(DateRange range);

    List<TopProductDTO> topProducts(DateRange range, int limit);

    List<LowStockDTO> lowStock(int threshold);

    /** Sales per cashier and branch, biggest first. */
    List<StaffSalesDTO> byStaff(DateRange range);
}
