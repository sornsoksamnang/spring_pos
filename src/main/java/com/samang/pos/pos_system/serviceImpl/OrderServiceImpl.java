package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.util.Texts;
import java.time.LocalDateTime;
import com.samang.pos.pos_system.service.ShiftService;
import com.samang.pos.pos_system.entity.OrderRefundMethod;
import com.samang.pos.pos_system.entity.CashMovementType;
import com.samang.pos.pos_system.dto.shop.OrderRefundRequestDTO;
import com.samang.pos.pos_system.dto.CashMovementRequestDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.shop.CompleteOrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderItemDTO;
import com.samang.pos.pos_system.dto.shop.OrderStatusDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.KhqrStatus;
import com.samang.pos.pos_system.entity.OnlineOrder;
import com.samang.pos.pos_system.entity.OnlineOrderItem;
import com.samang.pos.pos_system.entity.OrderPayment;
import com.samang.pos.pos_system.entity.OrderStatus;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.repository.KhqrPaymentRepository;
import com.samang.pos.pos_system.repository.ShopAccountRepository;
import com.samang.pos.pos_system.repository.OnlineOrderRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.OrderService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    /** No 0/O or 1/I/L, so a code read out over the phone can't be misheard. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_OPEN_ORDERS_PER_PHONE = 3;
    private static final Set<OrderStatus> OPEN = EnumSet.of(OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.READY);
    private static final Map<OrderStatus, Set<OrderStatus>> NEXT = Map.of(
            OrderStatus.PENDING, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
            OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.READY, OrderStatus.CANCELLED),
            OrderStatus.READY, EnumSet.of(OrderStatus.CANCELLED));

    private final SecureRandom random = new SecureRandom();
    private final OnlineOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final ShopAccountRepository accountRepository;
    private final SaleRepository saleRepository;
    private final SaleService saleService;
    private final SettingsService settingsService;
    private final KhqrPaymentRepository khqrPaymentRepository;
    private final KhqrService khqrService;
    private final ShiftService shiftService;
    private final Promotions promotions;
    private final ActivityLog activity;

    @Override
    @Transactional
    public ShopOrderDTO place(ShopOrderRequestDTO request) {
        return place(request, null);
    }

    /** Strips spaces and dashes; the shop must be able to call it back. */
    public static String normalizePhone(String raw) {
        String phone = raw == null ? "" : raw.replaceAll("[\\s-]", "");
        if (!phone.matches("\\+?\\d{8,15}")) {
            throw new BadRequestException("Enter a phone number the shop can call, like 012 345 678");
        }
        return phone;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopOrderDTO> ordersOf(Long accountId) {
        return orderRepository.findTop50ByAccountIdOrderByCreatedAtDesc(accountId).stream().map(this::toShopDTO).toList();
    }

    @Override
    @Transactional
    public ShopOrderDTO place(ShopOrderRequestDTO request, Long accountId) {
        String phone = normalizePhone(request.phone());
        if (orderRepository.countByPhoneAndStatusIn(phone, OPEN) >= MAX_OPEN_ORDERS_PER_PHONE) {
            throw new BadRequestException("You already have %d orders waiting. Call the shop to change them."
                    .formatted(MAX_OPEN_ORDERS_PER_PHONE));
        }

        Map<Long, Integer> wanted = new LinkedHashMap<>();
        for (ShopOrderRequestDTO.Line line : request.items()) {
            wanted.merge(line.productId(), line.quantity(), Integer::sum);
        }
        Map<Long, Product> products = productRepository.findAllById(wanted.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        OnlineOrder order = new OnlineOrder();
        order.setCode(newCode());
        order.setCustomerName(request.name().trim());
        order.setPhone(phone);
        order.setNote(Texts.blankToNull(request.note()));
        OrderPayment payBy = request.payBy() == null ? OrderPayment.COUNTER : request.payBy();
        if (payBy == OrderPayment.KHQR && !khqrService.enabled()) {
            throw new BadRequestException("Paying by KHQR isn't available right now. Choose to pay at the counter.");
        }
        order.setPayBy(payBy);
        order.setStatus(OrderStatus.PENDING);
        if (accountId != null) {
            order.setAccount(accountRepository.getReferenceById(accountId));
        }
        wanted.forEach((productId, quantity) -> {
            Product product = products.get(productId);
            if (product == null || product.getSalePrice() == null || !product.isActive()) {
                throw new BadRequestException("One of the products is no longer for sale. Refresh the shop and try again.");
            }
            int stock = product.getAvailableUnit() == null ? 0 : product.getAvailableUnit();
            if (stock < quantity) {
                throw new BadRequestException(stock == 0
                        ? "%s just sold out.".formatted(product.getName())
                        : "Only %d of %s left.".formatted(stock, product.getName()));
            }
            OnlineOrderItem item = new OnlineOrderItem();
            item.setProduct(product);
            item.setQuantity(quantity);
            item.setUnitPrice(promotions.priceToday(product));
            order.addItem(item);
        });
        order.setCustomer(customerRepository.findByPhone(phone).orElseGet(() -> {
            Customer customer = new Customer();
            customer.setName(order.getCustomerName());
            customer.setPhone(phone);
            return customerRepository.save(customer);
        }));
        return toShopDTO(orderRepository.save(order));
    }

    private String newCode() {
        while (true) {
            StringBuilder code = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            if (!orderRepository.existsByCode(code.toString())) {
                return code.toString();
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ShopOrderDTO track(String code) {
        return orderRepository.findByCode(code == null ? "" : code.trim().toUpperCase())
                .map(this::toShopDTO)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No order has the code %s".formatted(code)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderDTO> list(Collection<OrderStatus> statuses, Pageable pageable) {
        Page<OnlineOrder> page = orderRepository.findByStatusInOrderByCreatedAtDesc(
                statuses == null || statuses.isEmpty() ? EnumSet.allOf(OrderStatus.class) : statuses, pageable);
        List<Long> ids = page.map(OnlineOrder::getId).getContent();
        Map<Long, Long> units = new HashMap<>();
        Map<Long, BigDecimal> subtotals = new HashMap<>();
        if (!ids.isEmpty()) {
            orderRepository.unitCounts(ids).forEach(r -> units.put((Long) r[0], ((Number) r[1]).longValue()));
            orderRepository.subtotals(ids).forEach(r -> subtotals.put((Long) r[0], Money.usd(new BigDecimal(r[1].toString()))));
        }
        return page.map(o -> toDTO(o, units.getOrDefault(o.getId(), 0L),
                subtotals.getOrDefault(o.getId(), Money.usd(BigDecimal.ZERO)), List.of()));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDTO get(Long orderId) {
        OnlineOrder order = load(orderId);
        List<OrderItemDTO> items = order.getItems().stream().map(i -> item(i, true)).toList();
        return toDTO(order, items.stream().mapToLong(OrderItemDTO::quantity).sum(), subtotal(order), items);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<OrderStatus, Long> counts() {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus s : OrderStatus.values()) {
            counts.put(s, 0L);
        }
        orderRepository.countByStatus().forEach(r -> counts.put((OrderStatus) r[0], ((Number) r[1]).longValue()));
        return counts;
    }

    @Override
    @Transactional
    public OrderDTO setStatus(Long orderId, OrderStatusDTO change) {
        OnlineOrder order = loadForUpdate(orderId);
        if (change.status() == OrderStatus.COMPLETED) {
            throw new BadRequestException("Ring the order up to complete it");
        }
        if (!NEXT.getOrDefault(order.getStatus(), Set.of()).contains(change.status())) {
            throw new BadRequestException("An order that is %s can't become %s"
                    .formatted(order.getStatus().name().toLowerCase(), change.status().name().toLowerCase()));
        }
        if (change.status() == OrderStatus.CANCELLED) {
            String reason = Texts.blankToNull(change.reason());
            if (reason == null) {
                throw new BadRequestException("Say why the order is cancelled; the customer will see it");
            }
            order.setCancelReason(reason);
        }
        order.setStatus(change.status());
        orderRepository.saveAndFlush(order);
        return get(orderId);
    }

    @Override
    @Transactional
    public SaleResponseDTO complete(Long orderId, CompleteOrderDTO payment, AppUser user) {
        OnlineOrder order = loadForUpdate(orderId);
        if (!order.getStatus().isOpen()) {
            throw new BadRequestException("This order is already %s".formatted(order.getStatus().name().toLowerCase()));
        }
        SaleDTO sale = new SaleDTO();
        sale.setFromOrder(true);
        if (order.getPaidAt() != null) {
            // Paid in advance by KHQR: hand it over at the price paid, nothing more to take.
            if (payment.discountAmount() != null || payment.discountPercent() != null) {
                throw new BadRequestException("This order was paid by KHQR, so it can't be discounted at the counter");
            }
            KhqrPayment paid = khqrPaymentRepository.findFirstByOrderIdAndStatus(order.getId(), KhqrStatus.PAID)
                    .orElseThrow(() -> new BadRequestException("Can't find the KHQR payment for this order"));
            sale.setPaymentMethod(PaymentMethod.QR);
            sale.setKhqrPaymentId(paid.getId());
        } else {
            sale.setPaymentMethod(payment.paymentMethod());
            sale.setAmountPaid(payment.amountPaid());
            sale.setAmountPaidKhr(payment.amountPaidKhr());
            sale.setDiscountAmount(payment.discountAmount());
            sale.setDiscountPercent(payment.discountPercent());
            sale.setDiscountApproval(payment.discountApproval());
            sale.setOtherPayments(payment.otherPayments());
        }
        sale.setProductSold(order.getItems().stream().map(i -> {
            ProductSoldDTO line = new ProductSoldDTO();
            line.setProductId(i.getProduct().getId());
            line.setNumberOfUnit(i.getQuantity());
            line.setSerials(payment.serials() == null ? null : payment.serials().get(i.getProduct().getId()));
            return line;
        }).toList());
        sale.setCustomerId(order.getCustomer() == null ? null : order.getCustomer().getId());

        // The customer pays the prices they ordered at, whatever changed since.
        sale.setFixedPrices(order.getItems().stream()
                .collect(Collectors.toMap(i -> i.getProduct().getId(), OnlineOrderItem::getUnitPrice, (a, b) -> a)));
        SaleResponseDTO receipt = saleService.sell(sale, user);
        order.setSale(saleRepository.getReferenceById(receipt.getSaleId()));
        order.setStatus(OrderStatus.COMPLETED);
        orderRepository.save(order);
        return receipt;
    }

    @Override
    @Transactional
    public OrderDTO refund(Long orderId, OrderRefundRequestDTO request, AppUser user) {
        OnlineOrder order = loadForUpdate(orderId);
        if (order.getStatus() != OrderStatus.CANCELLED || order.getPaidAt() == null) {
            throw new BadRequestException("Only a cancelled order that was paid can be refunded here");
        }
        if (order.getRefundedAt() != null) {
            throw new BadRequestException("This order was already refunded");
        }
        if (request.method() == OrderRefundMethod.CASH) {
            shiftService.moveCash(new CashMovementRequestDTO(CashMovementType.OUT, order.getPaidAmount(),
                    "Refund of cancelled order " + order.getCode()), user);
        }
        order.setRefundedAt(LocalDateTime.now());
        order.setRefundMethod(request.method());
        order.setRefundNote(Texts.blankToNull(request.note()));
        order.setRefundedBy(user);
        activity.record("ORDER_REFUND", "Order %s: $%s".formatted(order.getCode(), order.getPaidAmount()));
        orderRepository.saveAndFlush(order);
        return get(orderId);
    }

    private OnlineOrder loadForUpdate(Long orderId) {
        orderRepository.findByIdForUpdate(orderId).orElseThrow(() -> new ResponeNotFoundException("Order", orderId));
        return load(orderId);
    }

    private OnlineOrder load(Long orderId) {
        return orderRepository.findWithItemsById(orderId).orElseThrow(() -> new ResponeNotFoundException("Order", orderId));
    }

    private static OrderPayment payBy(OnlineOrder o) {
        return o.getPayBy() == null ? OrderPayment.COUNTER : o.getPayBy();
    }

    /** What the customer pays for the order: subtotal plus VAT at this rate. */
    public static BigDecimal totalOf(OnlineOrder order, BigDecimal taxRate) {
        BigDecimal subtotal = subtotal(order);
        BigDecimal rate = taxRate == null ? BigDecimal.ZERO : taxRate;
        BigDecimal tax = subtotal.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return Money.usd(subtotal.add(tax));
    }

    private static BigDecimal subtotal(OnlineOrder order) {
        return Money.usd(order.getItems().stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static OrderItemDTO item(OnlineOrderItem i, boolean withStock) {
        Product p = i.getProduct();
        return new OrderItemDTO(p.getId(), p.getName(), i.getQuantity(), i.getUnitPrice(),
                Money.usd(i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity()))),
                withStock ? (p.getAvailableUnit() == null ? 0 : p.getAvailableUnit()) : null, p.getImagePath(),
                p.isTracksSerial());
    }

    private static OrderDTO toDTO(OnlineOrder o, long units, BigDecimal subtotal, List<OrderItemDTO> items) {
        return new OrderDTO(o.getId(), o.getCode(), o.getStatus(), o.getCreatedAt(), o.getUpdatedAt(),
                o.getCustomer() == null ? null : o.getCustomer().getId(), o.getCustomerName(), o.getPhone(), o.getNote(),
                units, subtotal, items, o.getSale() == null ? null : o.getSale().getId(), o.getCancelReason(),
                o.getPaidAt(), o.getPaidAmount(), payBy(o),
                o.getRefundedAt(), o.getRefundMethod(), o.getRefundNote(), Texts.nameOf(o.getRefundedBy()));
    }

    private ShopOrderDTO toShopDTO(OnlineOrder o) {
        BigDecimal subtotal = subtotal(o);
        BigDecimal taxRate = settingsService.current().getTaxRate();
        String phone = o.getPhone();
        String masked = phone.length() <= 3 ? phone : "*".repeat(phone.length() - 3) + phone.substring(phone.length() - 3);
        return new ShopOrderDTO(o.getCode(), o.getStatus(), o.getCreatedAt(), o.getUpdatedAt(), o.getCustomerName(),
                masked, o.getNote(), o.getItems().stream().map(i -> item(i, false)).toList(), subtotal, taxRate,
                totalOf(o, taxRate), o.getCancelReason(), o.getPaidAt(), o.getPaidAmount(), payBy(o));
    }
}
