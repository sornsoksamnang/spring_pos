package com.samang.pos.pos_system.serviceImpl;

import java.util.Comparator;
import com.samang.pos.pos_system.dto.report.StaffSalesDTO;
import com.samang.pos.pos_system.repository.ExpenseRepository;
import com.samang.pos.pos_system.repository.SalePaymentRepository;
import com.samang.pos.pos_system.dto.report.DailySalesDTO;
import com.samang.pos.pos_system.dto.report.LowStockDTO;
import com.samang.pos.pos_system.dto.report.SalesSummaryReportDTO;
import com.samang.pos.pos_system.dto.report.TopProductDTO;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.repository.ProductImportHistoryRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.RefundRepository;
import com.samang.pos.pos_system.repository.SaleDetailRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.service.ReportService;
import com.samang.pos.pos_system.util.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {
    private final SaleRepository saleRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final ProductRepository productRepository;
    private final ProductImportHistoryRepository importHistoryRepository;
    private final RefundRepository refundRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final ExpenseRepository expenseRepository;

    @Override
    public SalesSummaryReportDTO summary(DateRange range) {
        LocalDateTime from = range.start();
        LocalDateTime to = range.endExclusive();

        Object[] totals = saleRepository.totalsBetween(from, to).get(0);
        long numberOfSales = ((Number) totals[0]).longValue();
        BigDecimal subtotal = money(totals[1]);
        BigDecimal discounts = money(totals[2]);
        BigDecimal salesTotal = money(totals[3]);
        BigDecimal salesTax = money(totals[4]);
        BigDecimal average = numberOfSales == 0 ? money(BigDecimal.ZERO)
                : salesTotal.divide(BigDecimal.valueOf(numberOfSales), 2, RoundingMode.HALF_UP);

        Object[] refundTotals = refundRepository.totalsBetween(from, to).get(0);
        long numberOfRefunds = ((Number) refundTotals[0]).longValue();
        BigDecimal refunds = money(refundTotals[1]);
        BigDecimal taxes = salesTax.subtract(money(refundTotals[2]));
        BigDecimal revenue = salesTotal.subtract(refunds);

        Map<PaymentMethod, BigDecimal> byMethod = new EnumMap<>(PaymentMethod.class);
        for (Object[] row : saleRepository.revenueByPaymentMethod(from, to)) {
            if (row[0] != null) {
                byMethod.put((PaymentMethod) row[0], money(row[1]));
            }
        }
        for (Object[] row : salePaymentRepository.byMethodBetween(from, to)) {
            byMethod.merge((PaymentMethod) row[0], money(row[1]), BigDecimal::add);
        }
        for (Object[] row : refundRepository.byPaymentMethodBetween(from, to)) {
            PaymentMethod method = row[0] != null ? (PaymentMethod) row[0] : (PaymentMethod) row[1];
            if (method == null) {
                continue;
            }
            BigDecimal amount = money(row[2]);
            BigDecimal cash = row[3] != null ? money(row[3]) : method == PaymentMethod.CASH ? amount : money(BigDecimal.ZERO);
            if (cash.signum() != 0) byMethod.merge(PaymentMethod.CASH, cash.negate(), BigDecimal::add);
            if (method != PaymentMethod.CASH) byMethod.merge(method, amount.subtract(cash).negate(), BigDecimal::add);
        }
        // Goods given back in an exchange pay for goods taken: it isn't money.
        byMethod.computeIfPresent(PaymentMethod.CREDIT, (m, left) -> left.signum() == 0 ? null : left);

        // Cost of goods: units sold x average import price of each product.
        Map<Long, Long> unitsByProduct = new HashMap<>();
        for (Object[] row : saleDetailRepository.unitsByProductBetween(from, to)) {
            unitsByProduct.put((Long) row[0], ((Number) row[1]).longValue());
        }
        // Units that came back no longer count as sold, so their cost comes off too.
        for (Object[] row : refundRepository.unitsByProductBetween(from, to)) {
            unitsByProduct.merge((Long) row[0], -((Number) row[1]).longValue(), Long::sum);
        }
        Map<Long, BigDecimal> averageCost = new HashMap<>();
        if (!unitsByProduct.isEmpty()) {
            for (Object[] row : importHistoryRepository.importCostsByProduct(unitsByProduct.keySet())) {
                BigDecimal totalCost = toBigDecimal(row[1]);
                long units = ((Number) row[2]).longValue();
                averageCost.put((Long) row[0], totalCost.divide(BigDecimal.valueOf(units), 6, RoundingMode.HALF_UP));
            }
        }
        BigDecimal costOfGoods = BigDecimal.ZERO;
        long unitsSold = 0;
        long unitsWithoutCost = 0;
        for (Map.Entry<Long, Long> e : unitsByProduct.entrySet()) {
            unitsSold += e.getValue();
            BigDecimal cost = averageCost.get(e.getKey());
            if (cost == null) {
                unitsWithoutCost += e.getValue();
            } else {
                costOfGoods = costOfGoods.add(cost.multiply(BigDecimal.valueOf(e.getValue())));
            }
        }
        costOfGoods = money(costOfGoods);

        BigDecimal grossProfit = revenue.subtract(taxes).subtract(costOfGoods);
        BigDecimal expenses = money(expenseRepository.totalBetween(range.from(), range.to()));
        return new SalesSummaryReportDTO(range.from(), range.to(), numberOfSales, unitsSold, subtotal, discounts,
                taxes, numberOfRefunds, refunds, revenue, average, costOfGoods,
                grossProfit, unitsWithoutCost, byMethod, expenses, grossProfit.subtract(expenses));
    }

    @Override
    public List<DailySalesDTO> daily(DateRange range) {
        Map<LocalDate, long[]> counts = new TreeMap<>();
        Map<LocalDate, BigDecimal> revenue = new TreeMap<>();
        for (LocalDate d = range.from(); !d.isAfter(range.to()); d = d.plusDays(1)) {
            counts.put(d, new long[1]);
            revenue.put(d, BigDecimal.ZERO);
        }
        for (Object[] row : saleRepository.datesAndTotalsBetween(range.start(), range.endExclusive())) {
            LocalDate day = ((LocalDateTime) row[0]).toLocalDate();
            counts.get(day)[0]++;
            revenue.merge(day, row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1], BigDecimal::add);
        }
        for (Object[] row : refundRepository.datesAndAmountsBetween(range.start(), range.endExclusive())) {
            revenue.merge(((LocalDateTime) row[0]).toLocalDate(), ((BigDecimal) row[1]).negate(), BigDecimal::add);
        }
        return counts.keySet().stream()
                .map(d -> new DailySalesDTO(d, counts.get(d)[0], money(revenue.get(d))))
                .toList();
    }

    @Override
    public List<TopProductDTO> topProducts(DateRange range, int limit) {
        int size = Math.clamp(limit, 1, 100);
        return saleDetailRepository.topProductsBetween(range.start(), range.endExclusive(), PageRequest.of(0, size))
                .stream()
                .map(r -> new TopProductDTO((Long) r[0], (String) r[1], ((Number) r[2]).longValue(), money(r[3]), (String) r[4]))
                .toList();
    }

    @Override
    public List<LowStockDTO> lowStock(int threshold) {
        return productRepository.findLowStock(Math.max(threshold, 0)).stream()
                .map(p -> new LowStockDTO(p.getId(), p.getName(),
                        p.getAvailableUnit() == null ? 0 : p.getAvailableUnit(), p.getSalePrice(), p.getImagePath()))
                .toList();
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal b) return b;
        return new BigDecimal(value.toString());
    }

    private static BigDecimal money(Object value) {
        return toBigDecimal(value).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public List<StaffSalesDTO> byStaff(DateRange range) {
        return saleRepository.byBranchAndCashier(range.start(), range.endExclusive()).stream()
                .map(r -> new StaffSalesDTO(r[0] == null ? "Main shop" : (String) r[0], (String) r[1], ((Number) r[2]).longValue(), money(r[3])))
                .sorted(Comparator.comparing(StaffSalesDTO::salesTotal).reversed())
                .toList();
    }
}
