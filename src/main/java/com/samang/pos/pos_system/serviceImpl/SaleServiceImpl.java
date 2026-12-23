package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.RefundDTO;
import com.samang.pos.pos_system.dto.RefundItemDTO;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Refund;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.entity.StoreSettings;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.repository.RefundRepository;
import com.samang.pos.pos_system.repository.ShiftRepository;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleItemResponseDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SaleDetail;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.SaleDetailRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.dto.SaleSummaryDTO;
import com.samang.pos.pos_system.util.DateRange;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import com.samang.pos.pos_system.service.SaleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
public class SaleServiceImpl implements SaleService {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final RefundRepository refundRepository;
    private final CustomerRepository customerRepository;
    private final ShiftRepository shiftRepository;
    private final SettingsService settingsService;
    private final StockLedger stockLedger;
    private final KhqrService khqrService;

    @Override
    @Transactional
    public SaleResponseDTO sell(SaleDTO saleDTO, AppUser cashier) {
        if (saleDTO.getProductSold() == null || saleDTO.getProductSold().isEmpty()) {
            throw new BadRequestException("A sale needs at least one product");
        }
        LocalDateTime saleDate = saleDateFor(saleDTO, cashier);
        Customer customer = saleDTO.getCustomerId() == null ? null
                : customerRepository.findById(saleDTO.getCustomerId())
                        .orElseThrow(() -> new ResponeNotFoundException("Customer", saleDTO.getCustomerId()));

        // Combine lines for the same product so the stock check sees the real total.
        Map<Long, Integer> unitsByProduct = new LinkedHashMap<>();
        for (ProductSoldDTO ps : saleDTO.getProductSold()) {
            if (ps.getProductId() == null) {
                throw new BadRequestException("Product id can not be null");
            }
            if (ps.getNumberOfUnit() == null || ps.getNumberOfUnit() < 1) {
                throw new BadRequestException("Number of unit must be at least 1");
            }
            unitsByProduct.merge(ps.getProductId(), ps.getNumberOfUnit(), Integer::sum);
        }

        Map<Long, Product> products = productRepository.findAllByIdForUpdate(unitsByProduct.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        // Validate everything before changing anything.
        unitsByProduct.forEach((productId, units) -> {
            Product product = products.get(productId);
            if (product == null) {
                throw new ResponeNotFoundException("Product", productId);
            }
            if (product.getSalePrice() == null) {
                throw new BadRequestException("Product [%s] has no sale price".formatted(product.getName()));
            }
            int available = product.getAvailableUnit() == null ? 0 : product.getAvailableUnit();
            if (available < units) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Product [%s] not enough in stock (available %d, requested %d)"
                                .formatted(product.getName(), available, units));
            }
        });

        Sale sale = new Sale();
        sale.setSaleDate(saleDate);
        sale.setCashier(cashier);
        sale.setCustomer(customer);
        sale.setStatus(SaleStatus.COMPLETED);
        sale.setRefundedAmount(BigDecimal.ZERO.setScale(2));
        // A sale recorded for an earlier time wasn't taken at today's till, so it stays out of the cash drawer count.
        if (saleDTO.getSaleDate() == null) {
            shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId()).ifPresent(sale::setShift);
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : unitsByProduct.entrySet()) {
            Product product = products.get(entry.getKey());
            int units = entry.getValue();

            product.setAvailableUnit(product.getAvailableUnit() - units);

            SaleDetail detail = new SaleDetail();
            detail.setProduct(product);
            detail.setUnit(units);
            detail.setAmount(product.getSalePrice().multiply(BigDecimal.valueOf(units)));
            sale.addDetail(detail);

            subtotal = subtotal.add(detail.getAmount());
        }
        applyTotals(sale, subtotal, saleDTO, settingsService.current());
        KhqrPayment khqr = null;
        if (saleDTO.getKhqrPaymentId() != null) {
            if (sale.getPaymentMethod() != PaymentMethod.QR) {
                throw new BadRequestException("A KHQR payment can only pay for a QR sale");
            }
            khqr = khqrService.claimForSale(saleDTO.getKhqrPaymentId(), sale.getTotalAmount());
        }

        Sale saved = saleRepository.save(sale);
        if (khqr != null) {
            khqrService.attach(khqr, saved);
        }
        for (SaleDetail detail : saved.getDetails()) {
            stockLedger.record(detail.getProduct(), MovementType.SOLD, -detail.getUnit(), cashier, null, saved.getId());
        }
        return toResponse(saved);
    }

    /**
     * A sale is dated now, unless an admin records it for an earlier time (e.g. one written on paper
     * while the till was down). Cashiers can't move sales between days, and no sale is dated in the future.
     */
    private static LocalDateTime saleDateFor(SaleDTO dto, AppUser cashier) {
        LocalDateTime now = LocalDateTime.now();
        if (dto.getSaleDate() == null) {
            return now;
        }
        if (cashier.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only an admin can record a sale for another time");
        }
        if (dto.getSaleDate().isAfter(now)) {
            throw new BadRequestException("Sale date can not be in the future");
        }
        return dto.getSaleDate();
    }

    /**
     * Works out discount, tax, total, payment and change. Throws before anything is saved if the numbers don't add up.
     * Cash can be dollars, riel or both; change is worked out in dollars and also shown in riel.
     */
    private void applyTotals(Sale sale, BigDecimal subtotal, SaleDTO dto, StoreSettings settings) {
        if (dto.getDiscountAmount() != null && dto.getDiscountPercent() != null) {
            throw new BadRequestException("Give either a discount amount or a discount percent, not both");
        }
        BigDecimal discount = BigDecimal.ZERO;
        if (dto.getDiscountAmount() != null) {
            discount = dto.getDiscountAmount();
        } else if (dto.getDiscountPercent() != null) {
            discount = subtotal.multiply(dto.getDiscountPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }
        discount = money(discount);
        if (discount.compareTo(subtotal) > 0) {
            throw new BadRequestException("Discount (%s) can not be more than the subtotal (%s)".formatted(discount, money(subtotal)));
        }
        BigDecimal taxRate = settings.getTaxRate() == null ? BigDecimal.ZERO : settings.getTaxRate();
        BigDecimal afterDiscount = subtotal.subtract(discount);
        BigDecimal tax = money(afterDiscount.multiply(taxRate).divide(HUNDRED, 2, RoundingMode.HALF_UP));
        BigDecimal total = money(afterDiscount.add(tax));
        BigDecimal rate = settings.getExchangeRate();

        PaymentMethod method = dto.getPaymentMethod() != null ? dto.getPaymentMethod() : PaymentMethod.CASH;
        BigDecimal paid;
        BigDecimal paidKhr = null;
        if (method == PaymentMethod.CASH) {
            if (dto.getAmountPaid() == null && dto.getAmountPaidKhr() == null) {
                throw new BadRequestException("Amount paid is required for cash payment");
            }
            BigDecimal usd = money(dto.getAmountPaid() == null ? BigDecimal.ZERO : dto.getAmountPaid());
            if (dto.getAmountPaidKhr() != null && dto.getAmountPaidKhr().signum() > 0) {
                if (rate == null || rate.signum() <= 0) {
                    throw new BadRequestException("Set the riel exchange rate in Settings before taking riel");
                }
                paidKhr = dto.getAmountPaidKhr().setScale(0, RoundingMode.HALF_UP);
                // Compared in riel, rounded to 100: a $10.01 total is settled by 41,000 riel at 4,100.
                BigDecimal paidInRiel = usd.multiply(rate).add(paidKhr);
                BigDecimal totalKhr = Money.khr(total, rate);
                if (paidInRiel.compareTo(totalKhr) < 0) {
                    throw new BadRequestException("Paid $%s and %,d riel, which is less than the total of $%s (%,d riel)"
                            .formatted(usd, paidKhr.longValue(), total, totalKhr.longValue()));
                }
                paid = usd.add(Money.khrToUsd(paidKhr, rate)).max(total);
            } else {
                paid = usd;
                if (paid.compareTo(total) < 0) {
                    throw new BadRequestException("Amount paid (%s) is less than the total (%s)".formatted(paid, total));
                }
            }
        } else {
            paid = total;
        }

        sale.setSubtotal(money(subtotal));
        sale.setDiscountAmount(discount);
        sale.setTaxRate(taxRate.setScale(2, RoundingMode.HALF_UP));
        sale.setTaxAmount(tax);
        sale.setExchangeRate(rate);
        sale.setAmountPaidKhr(paidKhr);
        sale.setTotalAmount(total);
        sale.setPaymentMethod(method);
        sale.setAmountPaid(paid);
        sale.setChangeAmount(paid.subtract(total));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponseDTO getById(Long saleId, AppUser viewer) {
        Sale sale = saleRepository.findWithDetailsById(saleId)
                .filter(s -> viewer.getRole() == Role.ADMIN
                        || (s.getCashier() != null && s.getCashier().getId().equals(viewer.getId())))
                .orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
        return toResponse(sale);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaleSummaryDTO> list(DateRange range, Long cashierId, AppUser viewer, Pageable pageable) {
        Long onlyCashier = viewer.getRole() == Role.ADMIN ? cashierId : viewer.getId();
        Specification<Sale> spec = (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("saleDate"), range.start()),
                cb.lessThan(root.get("saleDate"), range.endExclusive()),
                onlyCashier == null ? cb.conjunction() : cb.equal(root.get("cashier").get("id"), onlyCashier));
        return page(spec, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaleSummaryDTO> listForCustomer(Long customerId, AppUser viewer, Pageable pageable) {
        Long onlyCashier = viewer.getRole() == Role.ADMIN ? null : viewer.getId();
        Specification<Sale> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("customer").get("id"), customerId),
                onlyCashier == null ? cb.conjunction() : cb.equal(root.get("cashier").get("id"), onlyCashier));
        return page(spec, pageable);
    }

    private Page<SaleSummaryDTO> page(Specification<Sale> spec, Pageable pageable) {
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "saleDate").and(Sort.by(Sort.Direction.DESC, "id")));

        Page<Sale> page = saleRepository.findAll(spec, sorted);
        Map<Long, Long> units = new HashMap<>();
        if (page.hasContent()) {
            for (Object[] row : saleDetailRepository.unitCountsBySale(page.map(Sale::getId).getContent())) {
                units.put((Long) row[0], ((Number) row[1]).longValue());
            }
        }
        return page.map(s -> new SaleSummaryDTO(s.getId(), s.getSaleDate(), displayName(s.getCashier()),
                units.getOrDefault(s.getId(), 0L), s.getTotalAmount(), s.getPaymentMethod(), statusOf(s),
                money(s.getRefundedAmount() == null ? BigDecimal.ZERO : s.getRefundedAmount()),
                s.getCustomer() == null ? null : s.getCustomer().getName()));
    }

    static String displayName(AppUser user) {
        if (user == null) return null;
        return user.getFullName() != null ? user.getFullName() : user.getUsername();
    }

    /** Sales made before refunds existed have no status: they are complete. */
    private static SaleStatus statusOf(Sale sale) {
        return sale.getStatus() == null ? SaleStatus.COMPLETED : sale.getStatus();
    }

    private static RefundDTO toRefundDTO(Refund r) {
        return new RefundDTO(r.getId(), r.getRefundDate(), r.getKind(), r.getReason(), displayName(r.getUser()),
                r.getAmount(), r.getTaxAmount(),
                r.getDetails().stream()
                        .map(d -> new RefundItemDTO(d.getProduct().getId(), d.getProduct().getName(), d.getUnit(), d.getAmount()))
                        .toList());
    }

    private SaleResponseDTO toResponse(Sale sale) {
        List<SaleItemResponseDTO> items = sale.getDetails().stream()
                .map(d -> new SaleItemResponseDTO(
                        d.getProduct().getId(),
                        d.getProduct().getName(),
                        d.getUnit(),
                        d.getAmount().divide(BigDecimal.valueOf(d.getUnit()), 2, RoundingMode.HALF_UP),
                        d.getAmount(),
                        d.getProduct().getImagePath()))
                .toList();
        BigDecimal rate = sale.getExchangeRate();
        Customer customer = sale.getCustomer();
        return SaleResponseDTO.builder()
                .saleId(sale.getId())
                .saleDate(sale.getSaleDate())
                .cashierName(displayName(sale.getCashier()))
                .items(items)
                .subtotal(sale.getSubtotal())
                .discountAmount(sale.getDiscountAmount())
                .totalAmount(sale.getTotalAmount())
                .paymentMethod(sale.getPaymentMethod())
                .amountPaid(sale.getAmountPaid())
                .changeAmount(sale.getChangeAmount())
                .status(statusOf(sale))
                .taxRate(sale.getTaxRate() == null ? BigDecimal.ZERO.setScale(2) : sale.getTaxRate())
                .taxAmount(money(sale.getTaxAmount() == null ? BigDecimal.ZERO : sale.getTaxAmount()))
                .exchangeRate(rate)
                .totalKhr(Money.khr(sale.getTotalAmount(), rate))
                .amountPaidKhr(sale.getAmountPaidKhr())
                .changeKhr(Money.khr(sale.getChangeAmount(), rate))
                .customerId(customer == null ? null : customer.getId())
                .customerName(customer == null ? null : customer.getName())
                .customerPhone(customer == null ? null : customer.getPhone())
                .refundedAmount(money(sale.getRefundedAmount() == null ? BigDecimal.ZERO : sale.getRefundedAmount()))
                .refunds(sale.getId() == null ? List.of()
                        : refundRepository.findBySaleIdOrderByRefundDateAscIdAsc(sale.getId()).stream()
                                .map(SaleServiceImpl::toRefundDTO).toList())
                .build();
    }
}
