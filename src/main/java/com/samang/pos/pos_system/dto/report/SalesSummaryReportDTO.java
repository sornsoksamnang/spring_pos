package com.samang.pos.pos_system.dto.report;

import com.samang.pos.pos_system.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Totals for a date range (both days included).
 *
 * @param revenue          money kept: sale totals after discounts, tax included, minus refunds given in the range
 * @param taxes            VAT collected, minus VAT refunded
 * @param refunds          money given back in the range (voids are left out, as are the sales they cancel)
 * @param costOfGoods      estimated cost of what was sold, from the average import price of each product
 * @param grossProfit      revenue minus taxes minus costOfGoods
 * @param netProfit        grossProfit minus expenses
 * @param unitsWithoutCost units sold of products that were never imported with a price: their cost counts as 0,
 *                         so profit is overstated when this is above 0
 */
public record SalesSummaryReportDTO(
        LocalDate from,
        LocalDate to,
        long numberOfSales,
        long unitsSold,
        BigDecimal subtotal,
        BigDecimal discounts,
        BigDecimal taxes,
        long numberOfRefunds,
        BigDecimal refunds,
        BigDecimal revenue,
        BigDecimal averageSale,
        BigDecimal costOfGoods,
        BigDecimal grossProfit,
        long unitsWithoutCost,
        Map<PaymentMethod, BigDecimal> revenueByPaymentMethod,
        BigDecimal expenses,
        BigDecimal netProfit) {
}
