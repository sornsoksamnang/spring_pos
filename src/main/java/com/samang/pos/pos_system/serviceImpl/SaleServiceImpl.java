package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.SaleSummaryDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Promotion;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SaleDetail;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.repository.SaleDetailRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.repository.ShiftRepository;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.util.DateRange;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SaleServiceImpl implements SaleService {
    private final SaleRepository saleRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final CustomerRepository customerRepository;
    private final ShiftRepository shiftRepository;
    private final SettingsService settingsService;
    private final StockKeeper stock;
    private final SerialKeeper serials;
    private final Promotions promotions;
    private final Branches branches;
    private final ActivityLog activity;
    private final KhqrService khqrService;
    private final SaleTotals totals;
    private final SaleViews views;

    @Override
    @Transactional
    public SaleResponseDTO sell(SaleDTO dto, AppUser cashier) {
        String clientId = Texts.blankToNull(dto.getClientId());
        Sale already = clientId == null ? null : saleRepository.findByClientId(clientId).orElse(null);
        if (already != null) {
            if (!already.getCashier().getId().equals(cashier.getId())) {
                throw new BadRequestException("This sale was already sent by someone else");
            }
            return views.receipt(already);
        }
        if (dto.getProductSold() == null || dto.getProductSold().isEmpty()) {
            throw new BadRequestException("A sale needs at least one product");
        }
        LocalDateTime saleDate = saleDateFor(dto, cashier);
        Customer customer = dto.getCustomerId() == null ? null
                : customerRepository.findById(dto.getCustomerId())
                        .orElseThrow(() -> new ResponeNotFoundException("Customer", dto.getCustomerId()));
        Branch branch = branches.of(cashier);

        Map<Long, Line> lines = combine(dto.getProductSold());
        Map<Long, Product> products = stock.lock(lines.keySet());
        // Validate everything before changing anything.
        lines.forEach((productId, line) -> check(productId, products.get(productId), line, branch, dto));

        Sale sale = new Sale();
        sale.setSaleDate(saleDate);
        sale.setCashier(cashier);
        sale.setCustomer(customer);
        sale.setBranch(branch);
        sale.setClientId(clientId);
        sale.setExchangeOfSaleId(dto.getExchangeOfSaleId());
        sale.setStatus(SaleStatus.COMPLETED);
        sale.setRefundedAmount(BigDecimal.ZERO.setScale(2));
        // A sale recorded for an earlier time wasn't taken at today's till, so it stays out of the cash drawer count,
        // unless it was made offline during this shift.
        shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId())
                .filter(shift -> dto.getSaleDate() == null || (dto.isOffline() && !saleDate.isBefore(shift.getOpenedAt())))
                .ifPresent(sale::setShift);

        List<Promotion> running = dto.getFixedPrices() != null ? List.of()
                // The till charged that day's promotion price.
                : promotions.running(dto.isOffline() ? saleDate.toLocalDate() : LocalDateTime.now().toLocalDate());
        BigDecimal beforeDiscounts = BigDecimal.ZERO;
        BigDecimal lineDiscounts = BigDecimal.ZERO;
        for (Map.Entry<Long, Line> entry : lines.entrySet()) {
            Line line = entry.getValue();
            SaleDetail detail = detail(products.get(entry.getKey()), line, running, dto, saleDate);
            sale.addDetail(detail);
            beforeDiscounts = beforeDiscounts.add(detail.getAmount()).add(line.discount);
            lineDiscounts = lineDiscounts.add(line.discount);
        }
        List<KhqrPayment> khqrs = totals.apply(sale, beforeDiscounts, lineDiscounts, dto, settingsService.current());

        Sale saved = saleRepository.save(sale);
        khqrs.forEach(khqr -> khqrService.attach(khqr, saved));
        takeFromStock(saved);
        record(saved, dto);
        return views.receipt(saved);
    }

    /** Can this be sold here, now, in this quantity? Also settles which IMEI numbers go with the line. */
    private void check(Long productId, Product product, Line line, Branch branch, SaleDTO dto) {
        if (product == null) {
            throw new ResponeNotFoundException("Product", productId);
        }
        if (!product.isActive() && !dto.isFromOrder()) {
            throw new BadRequestException("Product [%s] is discontinued".formatted(product.getName()));
        }
        if (product.getSalePrice() == null && fixedPrice(dto, productId) == null) {
            throw new BadRequestException("Product [%s] has no sale price".formatted(product.getName()));
        }
        int available = stock.units(product, branch);
        if (available < line.units) {
            throw new BadRequestException("Product [%s] not enough in stock (available %d, requested %d)"
                    .formatted(product.getName(), available, line.units));
        }
        line.serials = serials.forSale(product, line.units, line.serials, branch);
    }

    /** One line of the receipt: the price after any promotion, less the line's own discount. */
    private static SaleDetail detail(Product product, Line line, List<Promotion> running, SaleDTO dto, LocalDateTime saleDate) {
        BigDecimal units = BigDecimal.valueOf(line.units);
        BigDecimal fixed = fixedPrice(dto, product.getId());
        BigDecimal price = fixed != null ? fixed : product.getSalePrice();
        Promotion promotion = Promotions.best(running, product).orElse(null);
        BigDecimal amount = (promotion == null ? price : Promotions.price(price, promotion)).multiply(units);
        if (line.discount.compareTo(amount) > 0) {
            throw new BadRequestException("The discount on %s is more than its price".formatted(product.getName()));
        }

        SaleDetail detail = new SaleDetail();
        detail.setProduct(product);
        detail.setUnit(line.units);
        detail.setAmount(amount.subtract(line.discount));
        detail.setDiscountAmount(line.discount);
        detail.setPromotionAmount(Money.usd(price.multiply(units).subtract(amount)));
        detail.setPromotionName(promotion == null ? null : promotion.getName());
        detail.setSerials(SerialKeeper.join(line.serials));
        if (product.getWarrantyMonths() != null && product.getWarrantyMonths() > 0) {
            detail.setWarrantyUntil(saleDate.toLocalDate().plusMonths(product.getWarrantyMonths()));
        }
        return detail;
    }

    private void takeFromStock(Sale sale) {
        for (SaleDetail detail : sale.getDetails()) {
            Product product = detail.getProduct();
            stock.change(product, sale.getBranch(), -detail.getUnit(), MovementType.SOLD, sale.getCashier(), null, sale.getId());
            serials.sold(product, SerialKeeper.split(detail.getSerials()), sale, sale.getBranch(), detail.getWarrantyUntil());
        }
    }

    private void record(Sale sale, SaleDTO dto) {
        if (sale.getDiscountApprovedBy() != null) {
            activity.record("DISCOUNT_APPROVED", "Sale #%d: approved by %s"
                    .formatted(sale.getId(), Texts.nameOf(sale.getDiscountApprovedBy())));
        }
        if (dto.isOffline()) {
            activity.record("OFFLINE_SALE", "Sale #%d made offline at %s".formatted(sale.getId(), sale.getSaleDate()));
        }
    }

    /** Everything asked for of one product: lines for the same product are added up, so checks see the real total. */
    private static final class Line {
        private int units;
        private BigDecimal discount = BigDecimal.ZERO.setScale(2);
        private List<String> serials = new ArrayList<>();
    }

    private static Map<Long, Line> combine(List<ProductSoldDTO> sold) {
        Map<Long, Line> lines = new LinkedHashMap<>();
        for (ProductSoldDTO ps : sold) {
            if (ps.getProductId() == null) {
                throw new BadRequestException("Product id can not be null");
            }
            if (ps.getNumberOfUnit() == null || ps.getNumberOfUnit() < 1) {
                throw new BadRequestException("Number of unit must be at least 1");
            }
            Line line = lines.computeIfAbsent(ps.getProductId(), id -> new Line());
            line.units += ps.getNumberOfUnit();
            if (ps.getSerials() != null) line.serials.addAll(ps.getSerials());
            if (ps.getDiscountAmount() != null) {
                if (ps.getDiscountAmount().signum() < 0) {
                    throw new BadRequestException("Discount can not be negative");
                }
                line.discount = line.discount.add(Money.usd(ps.getDiscountAmount()));
            }
        }
        return lines;
    }

    private static BigDecimal fixedPrice(SaleDTO dto, Long productId) {
        return dto.getFixedPrices() == null ? null : dto.getFixedPrices().get(productId);
    }

    /**
     * A sale is dated now, unless an admin records it for an earlier time (e.g. one written on paper
     * while the till was down) or the till made it offline in the last week. No sale is dated in the future.
     */
    private static LocalDateTime saleDateFor(SaleDTO dto, AppUser cashier) {
        LocalDateTime now = LocalDateTime.now();
        if (dto.getSaleDate() == null) {
            return now;
        }
        if (dto.isOffline() && !dto.getSaleDate().isBefore(now.minusDays(7))) {
            // The till's clock may run a little ahead.
            return dto.getSaleDate().isAfter(now) ? now : dto.getSaleDate();
        }
        if (cashier.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only an admin can record a sale for another time");
        }
        if (dto.getSaleDate().isAfter(now)) {
            throw new BadRequestException("Sale date can not be in the future");
        }
        return dto.getSaleDate();
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponseDTO getById(Long saleId, AppUser viewer) {
        Sale sale = saleRepository.findWithDetailsById(saleId)
                .filter(s -> viewer.getRole() == Role.ADMIN
                        || (s.getCashier() != null && s.getCashier().getId().equals(viewer.getId())))
                .orElseThrow(() -> new ResponeNotFoundException("Sale", saleId));
        return views.receipt(sale);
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
        return page.map(s -> SaleViews.summary(s, units.getOrDefault(s.getId(), 0L)));
    }
}
