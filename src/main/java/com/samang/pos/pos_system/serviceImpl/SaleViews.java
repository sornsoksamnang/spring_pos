package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.PaymentPartDTO;
import com.samang.pos.pos_system.dto.RefundDTO;
import com.samang.pos.pos_system.dto.RefundItemDTO;
import com.samang.pos.pos_system.dto.SaleItemResponseDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.SaleSummaryDTO;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.Refund;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.repository.RefundRepository;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Turns a sale into what the API answers with: the receipt, or a row in the list of sales. */
@Component
@RequiredArgsConstructor
public class SaleViews {
    private final RefundRepository refundRepository;

    public static SaleSummaryDTO summary(Sale sale, long units) {
        return new SaleSummaryDTO(sale.getId(), sale.getSaleDate(), Texts.nameOf(sale.getCashier()),
                units, sale.getTotalAmount(), sale.getPaymentMethod(), statusOf(sale),
                Money.usd(sale.getRefundedAmount()),
                sale.getCustomer() == null ? null : sale.getCustomer().getName());
    }

    /** Sales made before refunds existed have no status: they are complete. */
    private static SaleStatus statusOf(Sale sale) {
        return sale.getStatus() == null ? SaleStatus.COMPLETED : sale.getStatus();
    }

    private static RefundDTO toRefundDTO(Refund r) {
        return new RefundDTO(r.getId(), r.getRefundDate(), r.getKind(), r.getReason(), Texts.nameOf(r.getUser()),
                r.getAmount(), r.getTaxAmount(),
                r.getDetails().stream()
                        .map(d -> new RefundItemDTO(d.getProduct().getId(), d.getProduct().getName(), d.getUnit(), d.getAmount(),
                                SerialKeeper.split(d.getSerials())))
                        .toList(), r.getMethod());
    }

    public SaleResponseDTO receipt(Sale sale) {
        List<SaleItemResponseDTO> items = sale.getDetails().stream()
                .map(d -> new SaleItemResponseDTO(
                        d.getProduct().getId(),
                        d.getProduct().getName(),
                        d.getUnit(),
                        d.getAmount().add(Money.usd(d.getDiscountAmount())).add(Money.usd(d.getPromotionAmount()))
                                .divide(BigDecimal.valueOf(d.getUnit()), 2, RoundingMode.HALF_UP),
                        d.getAmount(),
                        d.getProduct().getImagePath(),
                        Money.usd(d.getDiscountAmount()), Money.usd(d.getPromotionAmount()), d.getPromotionName(),
                        SerialKeeper.split(d.getSerials()), d.getWarrantyUntil()))
                .toList();
        BigDecimal rate = sale.getExchangeRate();
        Customer customer = sale.getCustomer();
        return SaleResponseDTO.builder()
                .saleId(sale.getId())
                .saleDate(sale.getSaleDate())
                .cashierName(Texts.nameOf(sale.getCashier()))
                .items(items)
                .subtotal(sale.getSubtotal())
                .discountAmount(sale.getDiscountAmount())
                .discountApprovedBy(Texts.nameOf(sale.getDiscountApprovedBy()))
                .totalAmount(sale.getTotalAmount())
                .paymentMethod(sale.getPaymentMethod())
                .amountPaid(sale.getAmountPaid())
                .changeAmount(sale.getChangeAmount())
                .status(statusOf(sale))
                .taxRate(sale.getTaxRate() == null ? BigDecimal.ZERO.setScale(2) : sale.getTaxRate())
                .taxAmount(Money.usd(sale.getTaxAmount()))
                .exchangeRate(rate)
                .totalKhr(Money.khr(sale.getTotalAmount(), rate))
                .amountPaidKhr(sale.getAmountPaidKhr())
                .changeKhr(Money.khr(sale.getChangeAmount(), rate))
                .payments(sale.getPayments().stream().map(p -> new PaymentPartDTO(p.getMethod(), p.getAmount(), null)).toList())
                .pointsEarned(sale.getPointsEarned() == null ? 0 : sale.getPointsEarned())
                .pointsRedeemed(sale.getPointsRedeemed() == null ? 0 : sale.getPointsRedeemed())
                .pointsDiscount(Money.usd(sale.getPointsDiscount()))
                .customerPoints(customer == null ? null : customer.getPoints())
                .branchName(sale.getBranch() == null ? null : sale.getBranch().getName())
                .exchangeOfSaleId(sale.getExchangeOfSaleId())
                .customerId(customer == null ? null : customer.getId())
                .customerName(customer == null ? null : customer.getName())
                .customerPhone(customer == null ? null : customer.getPhone())
                .refundedAmount(Money.usd(sale.getRefundedAmount()))
                .refunds(sale.getId() == null ? List.of()
                        : refundRepository.findBySaleIdOrderByRefundDateAscIdAsc(sale.getId()).stream()
                                .map(SaleViews::toRefundDTO).toList())
                .build();
    }
}
