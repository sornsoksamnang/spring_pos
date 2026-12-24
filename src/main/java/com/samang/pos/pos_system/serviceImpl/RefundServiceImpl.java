package com.samang.pos.pos_system.serviceImpl;

import java.util.ArrayList;
import jakarta.persistence.EntityManager;
import com.samang.pos.pos_system.entity.SalePayment;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.ExchangeRequestDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Refund;
import com.samang.pos.pos_system.entity.RefundDetail;
import com.samang.pos.pos_system.entity.RefundKind;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SaleDetail;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.RefundRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.repository.ShiftRepository;
import com.samang.pos.pos_system.service.RefundService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {
    private final SaleRepository saleRepository;
    private final RefundRepository refundRepository;
    private final ShiftRepository shiftRepository;
    private final StockKeeper stock;
    private final SerialKeeper serials;
    private final Points points;
    private final Branches branches;
    private final ActivityLog activity;
    private final EntityManager entityManager;
    private final SaleService saleService;

    @Override
    @Transactional
    public SaleResponseDTO refund(Long saleId, RefundRequestDTO request, AppUser user) {
        Sale sale = loadForUpdate(saleId);
        PaymentMethod method = request.method() != null ? request.method() : sale.getPaymentMethod();
        if (method == PaymentMethod.SPLIT || method == PaymentMethod.CREDIT) {
            throw new BadRequestException("Choose how the money goes back: cash, card or QR");
        }
        Refund refund = give(sale, asked(request), request.reason().trim(), RefundKind.REFUND, user, method);
        activity.record("REFUND", "Sale #%d: $%s, %s".formatted(saleId, refund.getAmount(), refund.getReason()));
        return saleService.getById(saleId, user);
    }

    @Override
    @Transactional
    public SaleResponseDTO voidSale(Long saleId, String reason, AppUser user) {
        Sale sale = loadForUpdate(saleId);
        if (sale.getStatus() != null && sale.getStatus() != SaleStatus.COMPLETED) {
            throw new BadRequestException(sale.getStatus() == SaleStatus.VOIDED
                    ? "This sale is already voided"
                    : "This sale has refunds, so it can't be voided; refund the rest instead");
        }
        if (sale.getExchangeOfSaleId() != null) {
            throw new BadRequestException("This sale was part of an exchange, so it can't be voided; refund it instead");
        }
        Map<Long, Returned> everything = new LinkedHashMap<>();
        sale.getDetails().forEach(d -> everything.computeIfAbsent(d.getProduct().getId(), id -> new Returned()).units += d.getUnit());
        give(sale, everything, reason.trim(), RefundKind.VOID, user, sale.getPaymentMethod());
        activity.record("VOID", "Sale #%d: %s".formatted(saleId, reason.trim()));
        return saleService.getById(saleId, user);
    }

    @Override
    @Transactional
    public SaleResponseDTO exchange(Long saleId, ExchangeRequestDTO request, AppUser user) {
        Sale sale = loadForUpdate(saleId);
        Refund refund = give(sale, asked(request.returned()), request.returned().reason().trim(), RefundKind.REFUND, user, PaymentMethod.CREDIT);
        SaleDTO next = request.sale();
        next.setSaleDate(null);
        next.setOffline(false);
        next.setExchangeCredit(refund.getAmount());
        next.setExchangeOfSaleId(saleId);
        if (next.getCustomerId() == null && sale.getCustomer() != null) {
            next.setCustomerId(sale.getCustomer().getId());
        }
        SaleResponseDTO receipt = saleService.sell(next, user);
        // Goods worth more than what was taken: the rest goes back in cash.
        refund.setCashAmount(refund.getAmount().subtract(receipt.getTotalAmount()).max(BigDecimal.ZERO.setScale(2)));
        refundRepository.save(refund);
        activity.record("EXCHANGE", "Sale #%d returned for sale #%d, $%s back in cash"
                .formatted(saleId, receipt.getSaleId(), refund.getCashAmount()));
        return receipt;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal quote(Long saleId, List<ProductSoldDTO> items, AppUser user) {
        Sale sale = saleRepository.findWithDetailsById(saleId).orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
        return work(sale, asked(new RefundRequestDTO(items, ""))).amount;
    }

    private static final class Returned {
        private int units;
        private List<String> serials = new ArrayList<>();
    }

    private static Map<Long, Returned> asked(RefundRequestDTO request) {
        Map<Long, Returned> asked = new LinkedHashMap<>();
        for (ProductSoldDTO line : request.items()) {
            if (line.getProductId() == null) {
                throw new BadRequestException("Product id can not be null");
            }
            if (line.getNumberOfUnit() == null || line.getNumberOfUnit() < 1) {
                throw new BadRequestException("Number of unit must be at least 1");
            }
            Returned back = asked.computeIfAbsent(line.getProductId(), id -> new Returned());
            back.units += line.getNumberOfUnit();
            if (line.getSerials() != null) back.serials.addAll(line.getSerials());
        }
        return asked;
    }

    /** Locks first, then reads: a refund that had to wait sees what the one before it gave back. */
    private Sale loadForUpdate(Long saleId) {
        Sale locked = saleRepository.findByIdForUpdate(saleId).orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
        entityManager.refresh(locked);
        return saleRepository.findWithDetailsById(saleId).orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
    }

    /** What a refund comes to: the whole amount, its tax, and each product's part. */
    private static final class Worked {
        private BigDecimal amount;
        private BigDecimal tax;
        private BigDecimal earlierAmount;
        private boolean nothingLeft;
        private List<Refund> earlier;
        private final Map<Long, BigDecimal> lines = new LinkedHashMap<>();
    }

    private Worked work(Sale sale, Map<Long, Returned> asked) {
        if (sale.getStatus() == SaleStatus.VOIDED) {
            throw new BadRequestException("This sale was voided, so there is nothing to refund");
        }
        Map<Long, Integer> soldUnits = new HashMap<>();
        Map<Long, BigDecimal> soldAmount = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (SaleDetail d : sale.getDetails()) {
            Long id = d.getProduct().getId();
            soldUnits.merge(id, d.getUnit(), Integer::sum);
            soldAmount.merge(id, d.getAmount(), BigDecimal::add);
            names.put(id, d.getProduct().getName());
        }
        Map<Long, Integer> refunded = new HashMap<>();
        for (Object[] row : refundRepository.refundedUnitsBySale(sale.getId())) {
            refunded.put((Long) row[0], ((Number) row[1]).intValue());
        }
        asked.forEach((productId, back) -> {
            Integer sold = soldUnits.get(productId);
            if (sold == null) {
                throw new BadRequestException("Product %d is not on sale %d".formatted(productId, sale.getId()));
            }
            int left = sold - refunded.getOrDefault(productId, 0);
            if (back.units > left) {
                throw new BadRequestException(left == 0
                        ? "%s has already been refunded".formatted(names.get(productId))
                        : "Only %d of %s can still be refunded".formatted(left, names.get(productId)));
            }
        });

        BigDecimal subtotal = Money.usd(sale.getSubtotal());
        BigDecimal total = Money.usd(sale.getTotalAmount());
        BigDecimal tax = Money.usd(sale.getTaxAmount());
        Worked w = new Worked();
        w.nothingLeft = soldUnits.entrySet().stream().allMatch(e ->
                refunded.getOrDefault(e.getKey(), 0) + (asked.containsKey(e.getKey()) ? asked.get(e.getKey()).units : 0) == e.getValue());
        w.earlier = refundRepository.findBySaleIdOrderByRefundDateAscIdAsc(sale.getId());
        w.earlierAmount = w.earlier.stream().map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal earlierTax = w.earlier.stream().map(r -> Money.usd(r.getTaxAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal gross = BigDecimal.ZERO;
        for (Map.Entry<Long, Returned> e : asked.entrySet()) {
            BigDecimal lineGross = soldAmount.get(e.getKey())
                    .multiply(BigDecimal.valueOf(e.getValue().units))
                    .divide(BigDecimal.valueOf(soldUnits.get(e.getKey())), 6, RoundingMode.HALF_UP);
            gross = gross.add(lineGross);
            w.lines.put(e.getKey(), share(lineGross, subtotal, total));
        }
        // Refunds give back what was paid for those units: their share of the discount and the tax comes off too.
        // The last refund takes whatever is left, so rounding never leaves a cent behind or gives one too many.
        BigDecimal remaining = total.subtract(w.earlierAmount);
        w.amount = w.nothingLeft ? remaining : share(gross, subtotal, total).min(remaining);
        w.tax = w.nothingLeft ? tax.subtract(earlierTax)
                : total.signum() == 0 ? BigDecimal.ZERO.setScale(2) : w.amount.multiply(tax).divide(total, 2, RoundingMode.HALF_UP);
        return w;
    }

    private Refund give(Sale sale, Map<Long, Returned> asked, String reason, RefundKind kind, AppUser user, PaymentMethod method) {
        Worked w = work(sale, asked);
        Branch branch = branches.of(user);

        Refund refund = new Refund();
        refund.setSale(sale);
        refund.setRefundDate(LocalDateTime.now());
        refund.setUser(user);
        refund.setKind(kind);
        refund.setReason(reason);
        refund.setAmount(w.amount);
        refund.setTaxAmount(w.tax);
        refund.setMethod(method);
        refund.setCashAmount(cashBack(sale, kind, method, w.amount));
        shiftRepository.findFirstByCashierIdAndClosedAtIsNull(user.getId()).ifPresent(refund::setShift);

        Map<Long, Product> products = stock.lock(asked.keySet());
        w.lines.forEach((productId, amount) -> {
            Product product = products.get(productId);
            Returned back = asked.get(productId);
            RefundDetail detail = new RefundDetail();
            detail.setProduct(product);
            detail.setUnit(back.units);
            detail.setAmount(amount);
            detail.setSerials(SerialKeeper.join(serials.returned(product, back.units, back.serials, sale, branch)));
            refund.addDetail(detail);
        });

        if (sale.getCustomer() != null) {
            BigDecimal total = Money.usd(sale.getTotalAmount());
            int taken = w.earlier.stream().mapToInt(r -> r.getPointsTaken() == null ? 0 : r.getPointsTaken()).sum();
            int returned = w.earlier.stream().mapToInt(r -> r.getPointsReturned() == null ? 0 : r.getPointsReturned()).sum();
            refund.setPointsTaken(Points.share(sale.getPointsEarned(), taken, w.amount, total, w.nothingLeft));
            refund.setPointsReturned(Points.share(sale.getPointsRedeemed(), returned, w.amount, total, w.nothingLeft));
            Customer customer = points.lock(sale.getCustomer());
            // May go below zero when the points were already spent.
            customer.setPoints(customer.getPoints() - refund.getPointsTaken() + refund.getPointsReturned());
        }
        refundRepository.save(refund);

        String note = (kind == RefundKind.VOID ? "Void: " : "Refund: ") + reason;
        for (RefundDetail d : refund.getDetails()) {
            stock.change(d.getProduct(), branch, d.getUnit(), MovementType.REFUNDED, user, note, sale.getId());
        }

        sale.setRefundedAmount(w.earlierAmount.add(w.amount));
        sale.setStatus(kind == RefundKind.VOID ? SaleStatus.VOIDED
                : w.nothingLeft ? SaleStatus.REFUNDED : SaleStatus.PARTLY_REFUNDED);
        saleRepository.save(sale);
        return refund;
    }

    /** What leaves the drawer. A voided split payment gives each part back the way it was paid. */
    private static BigDecimal cashBack(Sale sale, RefundKind kind, PaymentMethod method, BigDecimal amount) {
        if (kind == RefundKind.VOID && method == PaymentMethod.SPLIT) {
            return sale.getPayments().stream().filter(p -> p.getMethod() == PaymentMethod.CASH)
                    .map(SalePayment::getAmount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        }
        return method == PaymentMethod.CASH ? amount : BigDecimal.ZERO.setScale(2);
    }

    private static BigDecimal share(BigDecimal gross, BigDecimal subtotal, BigDecimal total) {
        if (subtotal.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return gross.multiply(total).divide(subtotal, 2, RoundingMode.HALF_UP);
    }
}
