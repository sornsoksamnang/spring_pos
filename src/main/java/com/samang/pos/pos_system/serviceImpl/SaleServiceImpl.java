package com.samang.pos.pos_system.serviceImpl;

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

    @Override
    @Transactional
    public SaleResponseDTO sell(SaleDTO saleDTO, AppUser cashier) {
        if (saleDTO.getProductSold() == null || saleDTO.getProductSold().isEmpty()) {
            throw new BadRequestException("A sale needs at least one product");
        }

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
        sale.setSaleDate(saleDTO.getSaleDate() != null ? saleDTO.getSaleDate() : LocalDateTime.now());
        sale.setCashier(cashier);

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
        applyTotals(sale, subtotal, saleDTO);

        return toResponse(saleRepository.save(sale));
    }

    /** Works out discount, total, payment and change. Throws before anything is saved if the numbers don't add up. */
    private void applyTotals(Sale sale, BigDecimal subtotal, SaleDTO dto) {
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
        BigDecimal total = money(subtotal.subtract(discount));

        PaymentMethod method = dto.getPaymentMethod() != null ? dto.getPaymentMethod() : PaymentMethod.CASH;
        BigDecimal paid;
        if (method == PaymentMethod.CASH) {
            if (dto.getAmountPaid() == null) {
                throw new BadRequestException("Amount paid is required for cash payment");
            }
            paid = money(dto.getAmountPaid());
            if (paid.compareTo(total) < 0) {
                throw new BadRequestException("Amount paid (%s) is less than the total (%s)".formatted(paid, total));
            }
        } else {
            paid = total;
        }

        sale.setSubtotal(money(subtotal));
        sale.setDiscountAmount(discount);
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
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "saleDate").and(Sort.by(Sort.Direction.DESC, "id")));

        Page<Sale> page = saleRepository.findAll(spec, sorted);
        Map<Long, Long> units = new HashMap<>();
        if (page.hasContent()) {
            for (Object[] row : saleDetailRepository.unitCountsBySale(page.map(Sale::getId).getContent())) {
                units.put((Long) row[0], ((Number) row[1]).longValue());
            }
        }
        return page.map(s -> new SaleSummaryDTO(s.getId(), s.getSaleDate(), cashierName(s.getCashier()),
                units.getOrDefault(s.getId(), 0L), s.getTotalAmount(), s.getPaymentMethod()));
    }

    private static String cashierName(AppUser cashier) {
        if (cashier == null) return null;
        return cashier.getFullName() != null ? cashier.getFullName() : cashier.getUsername();
    }

    private SaleResponseDTO toResponse(Sale sale) {
        List<SaleItemResponseDTO> items = sale.getDetails().stream()
                .map(d -> new SaleItemResponseDTO(
                        d.getProduct().getId(),
                        d.getProduct().getName(),
                        d.getUnit(),
                        d.getAmount().divide(BigDecimal.valueOf(d.getUnit()), 2, RoundingMode.HALF_UP),
                        d.getAmount()))
                .toList();
        return SaleResponseDTO.builder()
                .saleId(sale.getId())
                .saleDate(sale.getSaleDate())
                .cashierName(cashierName(sale.getCashier()))
                .items(items)
                .subtotal(sale.getSubtotal())
                .discountAmount(sale.getDiscountAmount())
                .totalAmount(sale.getTotalAmount())
                .paymentMethod(sale.getPaymentMethod())
                .amountPaid(sale.getAmountPaid())
                .changeAmount(sale.getChangeAmount())
                .build();
    }
}
