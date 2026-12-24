package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.util.Texts;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SaleDetail;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.SaleDetailRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.service.ExportService;
import com.samang.pos.pos_system.util.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExportServiceImpl implements ExportService {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SaleRepository saleRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final ProductRepository productRepository;

    @Override
    public byte[] sales(DateRange range) {
        Specification<Sale> spec = (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("saleDate"), range.start()),
                cb.lessThan(root.get("saleDate"), range.endExclusive()));
        List<Sale> sales = saleRepository.findAll(spec, Sort.by("saleDate").and(Sort.by("id")));
        return csv(Stream.concat(
                Stream.<List<Object>>of(List.of("Sale", "Date", "Cashier", "Customer", "Status", "Payment", "Subtotal",
                        "Discount", "Tax", "Total", "Refunded", "Paid", "Paid in riel", "Change")),
                sales.stream().map(s -> List.<Object>of(
                        s.getId(), s.getSaleDate().format(TIME), text(Texts.nameOf(s.getCashier())),
                        s.getCustomer() == null ? "" : s.getCustomer().getName(),
                        s.getStatus() == null ? SaleStatus.COMPLETED : s.getStatus(),
                        s.getPaymentMethod() == null ? "" : s.getPaymentMethod(),
                        num(s.getSubtotal()), num(s.getDiscountAmount()), num(s.getTaxAmount()), num(s.getTotalAmount()),
                        num(s.getRefundedAmount()), num(s.getAmountPaid()),
                        s.getAmountPaidKhr() == null ? "" : s.getAmountPaidKhr().toPlainString(), num(s.getChangeAmount())))));
    }

    @Override
    public byte[] saleItems(DateRange range) {
        List<SaleDetail> lines = saleDetailRepository.linesBetween(range.start(), range.endExclusive());
        return csv(Stream.concat(
                Stream.<List<Object>>of(List.of("Sale", "Date", "Product", "Units", "Unit price", "Amount", "Sale status", "IMEI", "Warranty until")),
                lines.stream().map(d -> List.<Object>of(
                        d.getSale().getId(), d.getSale().getSaleDate().format(TIME), d.getProduct().getName(), d.getUnit(),
                        num(d.getAmount().divide(BigDecimal.valueOf(d.getUnit()), 2, RoundingMode.HALF_UP)), num(d.getAmount()),
                        d.getSale().getStatus() == null ? SaleStatus.COMPLETED : d.getSale().getStatus(),
                        text(d.getSerials()).replace(",", " "), d.getWarrantyUntil() == null ? "" : d.getWarrantyUntil()))));
    }

    @Override
    public byte[] products() {
        List<Product> products = productRepository.findAllByOrderByNameAsc();
        return csv(Stream.concat(
                Stream.<List<Object>>of(List.of("Product", "Name", "Brand", "Model", "Colour", "Barcode", "In stock", "Price")),
                products.stream().map(p -> List.<Object>of(
                        p.getId(), p.getName(),
                        p.getModel() == null || p.getModel().getBrand() == null ? "" : p.getModel().getBrand().getName(),
                        p.getModel() == null ? "" : p.getModel().getName(),
                        p.getColor() == null ? "" : p.getColor().getName(),
                        text(p.getBarcode()),
                        p.getAvailableUnit() == null ? 0 : p.getAvailableUnit(), num(p.getSalePrice())))));
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String num(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static byte[] csv(Stream<List<Object>> rows) {
        String body = rows.map(row -> row.stream().map(ExportServiceImpl::cell).collect(Collectors.joining(",")))
                .collect(Collectors.joining("\r\n", "﻿", "\r\n"));
        return body.getBytes(StandardCharsets.UTF_8);
    }

    /** Quotes cells that need it, and stops spreadsheet apps from running a cell that starts like a formula. */
    private static String cell(Object value) {
        String s = Objects.toString(value, "");
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !s.matches("-?\\d+(\\.\\d+)?")) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
