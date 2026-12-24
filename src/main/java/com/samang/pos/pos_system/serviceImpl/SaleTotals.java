package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.PaymentPartDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.StoreSettings;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out what a sale comes to and how it is paid. Throws before anything is saved if the numbers don't add up.
 * Cash can be dollars, riel or both; change is worked out in dollars and also shown in riel.
 */
@Component
@RequiredArgsConstructor
public class SaleTotals {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final DiscountPolicy discountPolicy;
    private final Points points;
    private final KhqrService khqrService;

    /** Fills in the sale's totals and payment, and returns the KHQR payments it uses. */
    public List<KhqrPayment> apply(Sale sale, BigDecimal beforeDiscounts, BigDecimal lineDiscounts, SaleDTO dto, StoreSettings settings) {
        Customer customer = sale.getCustomer() == null ? null : points.lock(sale.getCustomer());
        int redeemed = dto.getRedeemPoints() == null ? 0 : dto.getRedeemPoints();

        BigDecimal total = price(sale, beforeDiscounts, lineDiscounts, customer, redeemed, dto, settings);
        List<KhqrPayment> khqrs = pay(sale, total, dto, settings.getExchangeRate());

        if (customer != null) {
            int earned = Points.earned(total, settings);
            sale.setPointsRedeemed(redeemed);
            sale.setPointsEarned(earned);
            customer.setPoints(customer.getPoints() - redeemed + earned);
        }
        return khqrs;
    }

    /** Discount, points and tax. */
    private BigDecimal price(Sale sale, BigDecimal beforeDiscounts, BigDecimal lineDiscounts, Customer customer, int redeemed,
                             SaleDTO dto, StoreSettings settings) {
        BigDecimal subtotal = beforeDiscounts.subtract(lineDiscounts);
        BigDecimal discount = discount(dto, subtotal);
        // The limit counts everything the cashier takes off by hand; promotions don't count.
        sale.setDiscountApprovedBy(discountPolicy.check(Money.usd(beforeDiscounts), lineDiscounts.add(discount),
                settings.getMaxCashierDiscount(), sale.getCashier(), dto.getDiscountApproval()));

        BigDecimal taxable = subtotal.subtract(discount);
        BigDecimal pointsDiscount = points.redeem(customer, redeemed, Money.usd(taxable), settings);
        taxable = taxable.subtract(pointsDiscount);
        BigDecimal taxRate = settings.getTaxRate() == null ? BigDecimal.ZERO : settings.getTaxRate();
        BigDecimal tax = percent(taxable, taxRate);
        BigDecimal total = Money.usd(taxable.add(tax));
        if (dto.getExpectedTotal() != null && Money.usd(dto.getExpectedTotal()).compareTo(total) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Prices have changed: this sale now comes to $%s, not $%s"
                    .formatted(total, Money.usd(dto.getExpectedTotal())));
        }

        sale.setSubtotal(Money.usd(subtotal));
        sale.setDiscountAmount(discount);
        sale.setPointsDiscount(pointsDiscount);
        sale.setTaxRate(taxRate.setScale(2, RoundingMode.HALF_UP));
        sale.setTaxAmount(tax);
        sale.setTotalAmount(total);
        return total;
    }

    private static BigDecimal discount(SaleDTO dto, BigDecimal subtotal) {
        if (dto.getDiscountAmount() != null && dto.getDiscountPercent() != null) {
            throw new BadRequestException("Give either a discount amount or a discount percent, not both");
        }
        BigDecimal discount = dto.getDiscountPercent() != null
                ? percent(subtotal, dto.getDiscountPercent())
                : Money.usd(dto.getDiscountAmount());
        if (discount.compareTo(subtotal) > 0) {
            throw new BadRequestException("Discount (%s) can not be more than the subtotal (%s)".formatted(discount, Money.usd(subtotal)));
        }
        return discount;
    }

    private static BigDecimal percent(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    /** Exchange credit first, then the card and QR parts; the main payment method pays what is left. */
    private List<KhqrPayment> pay(Sale sale, BigDecimal total, SaleDTO dto, BigDecimal rate) {
        PaymentMethod method = mainMethod(dto);
        List<KhqrPayment> khqrs = new ArrayList<>();
        Map<PaymentMethod, BigDecimal> parts = new LinkedHashMap<>();
        BigDecimal due = total;
        if (dto.getExchangeCredit() != null) {
            BigDecimal credit = dto.getExchangeCredit().min(total);
            parts.put(PaymentMethod.CREDIT, credit);
            due = due.subtract(credit);
        }
        if (dto.getOtherPayments() != null) {
            for (PaymentPartDTO part : dto.getOtherPayments()) {
                checkPart(part, method, parts);
                BigDecimal amount = Money.usd(part.amount());
                if (part.khqrPaymentId() != null) {
                    khqrs.add(khqrService.claimForSale(part.khqrPaymentId(), amount));
                }
                parts.put(part.method(), amount);
                due = due.subtract(amount);
                if (due.signum() <= 0) {
                    throw new BadRequestException("The other parts already cover the total of $%s".formatted(total));
                }
            }
        }

        BigDecimal paid = due;
        boolean coveredByCredit = due.signum() == 0 && parts.containsKey(PaymentMethod.CREDIT);
        if (!coveredByCredit) {
            parts.put(method, due);
            if (method == PaymentMethod.CASH) {
                paid = takeCash(sale, due, dto, rate);
            }
        }
        if (dto.getKhqrPaymentId() != null) {
            khqrs.add(khqrService.claimForSale(dto.getKhqrPaymentId(), due));
        }

        sale.setExchangeRate(rate);
        sale.setPaymentMethod(parts.size() > 1 ? PaymentMethod.SPLIT : parts.keySet().iterator().next());
        sale.setAmountPaid(total.subtract(due).add(paid));
        sale.setChangeAmount(paid.subtract(due));
        parts.forEach(sale::addPayment);
        return khqrs;
    }

    private static PaymentMethod mainMethod(SaleDTO dto) {
        PaymentMethod method = dto.getPaymentMethod() != null ? dto.getPaymentMethod() : PaymentMethod.CASH;
        if (method == PaymentMethod.SPLIT || method == PaymentMethod.CREDIT) {
            throw new BadRequestException("Choose cash, card or QR");
        }
        if (dto.getKhqrPaymentId() != null && method != PaymentMethod.QR) {
            throw new BadRequestException("A KHQR payment can only pay for a QR sale");
        }
        return method;
    }

    private static void checkPart(PaymentPartDTO part, PaymentMethod main, Map<PaymentMethod, BigDecimal> parts) {
        if (part.method() != PaymentMethod.CARD && part.method() != PaymentMethod.QR) {
            throw new BadRequestException("Only card and QR can be added to a split payment");
        }
        if (part.method() == main || parts.containsKey(part.method())) {
            throw new BadRequestException("Each part of a split payment needs a different method");
        }
        if (part.khqrPaymentId() != null && part.method() != PaymentMethod.QR) {
            throw new BadRequestException("A KHQR payment can only pay for a QR part");
        }
    }

    /** What the customer handed over, in dollars; at least what was due. */
    private static BigDecimal takeCash(Sale sale, BigDecimal due, SaleDTO dto, BigDecimal rate) {
        if (dto.getAmountPaid() == null && dto.getAmountPaidKhr() == null) {
            throw new BadRequestException("Amount paid is required for cash payment");
        }
        BigDecimal usd = Money.usd(dto.getAmountPaid());
        if (dto.getAmountPaidKhr() == null || dto.getAmountPaidKhr().signum() <= 0) {
            if (usd.compareTo(due) < 0) {
                throw new BadRequestException("Amount paid (%s) is less than the total (%s)".formatted(usd, due));
            }
            return usd;
        }
        if (rate == null || rate.signum() <= 0) {
            throw new BadRequestException("Set the riel exchange rate in Settings before taking riel");
        }
        BigDecimal khr = dto.getAmountPaidKhr().setScale(0, RoundingMode.HALF_UP);
        // Compared in riel, rounded to 100: a $10.01 total is settled by 41,000 riel at 4,100.
        BigDecimal dueKhr = Money.khr(due, rate);
        if (usd.multiply(rate).add(khr).compareTo(dueKhr) < 0) {
            throw new BadRequestException("Paid $%s and %,d riel, which is less than the total of $%s (%,d riel)"
                    .formatted(usd, khr.longValue(), due, dueKhr.longValue()));
        }
        sale.setAmountPaidKhr(khr);
        return usd.add(Money.khrToUsd(khr, rate)).max(due);
    }
}
