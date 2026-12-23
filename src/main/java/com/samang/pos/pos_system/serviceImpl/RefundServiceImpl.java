package com.samang.pos.pos_system.serviceImpl;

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
    private final ProductRepository productRepository;
    private final ShiftRepository shiftRepository;
    private final StockLedger stockLedger;
    private final SaleService saleService;

    @Override
    @Transactional
    public SaleResponseDTO refund(Long saleId, RefundRequestDTO request, AppUser user) {
        Sale sale = loadForUpdate(saleId);
        if (sale.getStatus() == SaleStatus.VOIDED) {
            throw new BadRequestException("This sale was voided, so there is nothing to refund");
        }
        Map<Long, Integer> asked = new LinkedHashMap<>();
        for (ProductSoldDTO line : request.items()) {
            if (line.getProductId() == null) {
                throw new BadRequestException("Product id can not be null");
            }
            if (line.getNumberOfUnit() == null || line.getNumberOfUnit() < 1) {
                throw new BadRequestException("Number of unit must be at least 1");
            }
            asked.merge(line.getProductId(), line.getNumberOfUnit(), Integer::sum);
        }
        give(sale, asked, request.reason().trim(), RefundKind.REFUND, user);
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
        Map<Long, Integer> everything = new LinkedHashMap<>();
        sale.getDetails().forEach(d -> everything.merge(d.getProduct().getId(), d.getUnit(), Integer::sum));
        give(sale, everything, reason.trim(), RefundKind.VOID, user);
        return saleService.getById(saleId, user);
    }

    /** Locks first, then reads: a refund that had to wait sees what the one before it gave back. */
    private Sale loadForUpdate(Long saleId) {
        saleRepository.findByIdForUpdate(saleId).orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
        return saleRepository.findWithDetailsById(saleId).orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
    }

    private void give(Sale sale, Map<Long, Integer> asked, String reason, RefundKind kind, AppUser user) {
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

        asked.forEach((productId, units) -> {
            Integer sold = soldUnits.get(productId);
            if (sold == null) {
                throw new BadRequestException("Product %d is not on sale %d".formatted(productId, sale.getId()));
            }
            int left = sold - refunded.getOrDefault(productId, 0);
            if (units > left) {
                throw new BadRequestException(left == 0
                        ? "%s has already been refunded".formatted(names.get(productId))
                        : "Only %d of %s can still be refunded".formatted(left, names.get(productId)));
            }
        });
        boolean nothingLeft = soldUnits.entrySet().stream().allMatch(e ->
                refunded.getOrDefault(e.getKey(), 0) + asked.getOrDefault(e.getKey(), 0) == e.getValue());

        BigDecimal subtotal = Money.usd(sale.getSubtotal());
        BigDecimal total = Money.usd(sale.getTotalAmount());
        BigDecimal tax = Money.usd(sale.getTaxAmount());
        List<Refund> earlier = refundRepository.findBySaleIdOrderByRefundDateAscIdAsc(sale.getId());
        BigDecimal earlierAmount = earlier.stream().map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal earlierTax = earlier.stream().map(r -> Money.usd(r.getTaxAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);

        Refund refund = new Refund();
        refund.setSale(sale);
        refund.setRefundDate(LocalDateTime.now());
        refund.setUser(user);
        refund.setKind(kind);
        refund.setReason(reason);
        shiftRepository.findFirstByCashierIdAndClosedAtIsNull(user.getId()).ifPresent(refund::setShift);

        Map<Long, Product> products = productRepository.findAllByIdForUpdate(asked.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        BigDecimal gross = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> e : asked.entrySet()) {
            Product product = products.get(e.getKey());
            int units = e.getValue();
            BigDecimal lineGross = soldAmount.get(e.getKey())
                    .multiply(BigDecimal.valueOf(units))
                    .divide(BigDecimal.valueOf(soldUnits.get(e.getKey())), 6, RoundingMode.HALF_UP);
            gross = gross.add(lineGross);

            RefundDetail detail = new RefundDetail();
            detail.setProduct(product);
            detail.setUnit(units);
            detail.setAmount(share(lineGross, subtotal, total));
            refund.addDetail(detail);

            product.setAvailableUnit((product.getAvailableUnit() == null ? 0 : product.getAvailableUnit()) + units);
        }

        // Refunds give back what was paid for those units: their share of the discount and the tax comes off too.
        // The last refund takes whatever is left, so rounding never leaves a cent behind or gives one too many.
        BigDecimal remaining = total.subtract(earlierAmount);
        BigDecimal amount = nothingLeft ? remaining : share(gross, subtotal, total).min(remaining);
        BigDecimal refundTax = nothingLeft ? tax.subtract(earlierTax)
                : total.signum() == 0 ? BigDecimal.ZERO.setScale(2) : amount.multiply(tax).divide(total, 2, RoundingMode.HALF_UP);
        refund.setAmount(amount);
        refund.setTaxAmount(refundTax);
        refundRepository.save(refund);

        String note = (kind == RefundKind.VOID ? "Void: " : "Refund: ") + reason;
        for (RefundDetail d : refund.getDetails()) {
            stockLedger.record(d.getProduct(), MovementType.REFUNDED, d.getUnit(), user, note, sale.getId());
        }

        sale.setRefundedAmount(earlierAmount.add(amount));
        sale.setStatus(kind == RefundKind.VOID ? SaleStatus.VOIDED
                : nothingLeft ? SaleStatus.REFUNDED : SaleStatus.PARTLY_REFUNDED);
        saleRepository.save(sale);
    }

    private static BigDecimal share(BigDecimal gross, BigDecimal subtotal, BigDecimal total) {
        if (subtotal.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return gross.multiply(total).divide(subtotal, 2, RoundingMode.HALF_UP);
    }
}
