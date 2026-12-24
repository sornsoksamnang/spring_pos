package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.report.StaffSalesDTO;
import com.samang.pos.pos_system.dto.report.DailySalesDTO;
import com.samang.pos.pos_system.dto.report.LowStockDTO;
import com.samang.pos.pos_system.dto.report.SalesSummaryReportDTO;
import com.samang.pos.pos_system.dto.report.TopProductDTO;
import com.samang.pos.pos_system.service.ReportService;
import com.samang.pos.pos_system.util.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Admin only (see SecurityConfig). Dates are yyyy-MM-dd, both days included, default today. */
@RestController
@RequiredArgsConstructor
@RequestMapping("reports")
public class ReportController {
    private final ReportService reportService;

    @GetMapping("summary")
    public ResponseEntity<SalesSummaryReportDTO> summary(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.summary(DateRange.of(from, to)));
    }

    @GetMapping("daily")
    public ResponseEntity<List<DailySalesDTO>> daily(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.daily(DateRange.of(from, to)));
    }

    @GetMapping("top-products")
    public ResponseEntity<List<TopProductDTO>> topProducts(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "limit", defaultValue = "10") int limit) {
        return ResponseEntity.ok(reportService.topProducts(DateRange.of(from, to), limit));
    }

    /** Sales per cashier and branch. */
    @GetMapping("staff")
    public ResponseEntity<List<StaffSalesDTO>> staff(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.byStaff(DateRange.of(from, to)));
    }

    @GetMapping("low-stock")
    public ResponseEntity<List<LowStockDTO>> lowStock(@RequestParam(name = "threshold", defaultValue = "5") int threshold) {
        return ResponseEntity.ok(reportService.lowStock(threshold));
    }
}
