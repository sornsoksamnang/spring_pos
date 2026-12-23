package com.samang.pos.pos_system.service;

import com.jayway.jsonpath.JsonPath;
import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.shop.CompleteOrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderStatusDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.KhqrPayment;
import com.samang.pos.pos_system.entity.KhqrStatus;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.OrderStatus;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.KhqrPaymentRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.OnlineOrderRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.serviceImpl.BakongClient;
import com.samang.pos.pos_system.serviceImpl.BakongClient.Check;
import com.samang.pos.pos_system.serviceImpl.BakongClient.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** KHQR end to end, in the shop and at the register, with Bakong replaced by a mock. */
@SpringBootTest
@ActiveProfiles("dev")
public class KhqrIntegrationTest {
    private static final String ACCOUNT = "samnang_pos@aclb";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:khqr_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        registry.add("pos.bakong.account-id", () -> ACCOUNT);
        registry.add("pos.bakong.access-token", () -> "test-token");
        registry.add("pos.bakong.merchant-name", () -> "Samnang Phone");
        // The background check would race these tests; they call it themselves.
        registry.add("pos.bakong.watch-initial-delay", () -> "PT1H");
    }

    @MockitoBean private BakongClient bakong;
    @Autowired private KhqrService khqrService;
    @Autowired private OrderService orderService;
    @Autowired private SaleService saleService;
    @Autowired private SettingsService settingsService;
    @Autowired private KhqrPaymentRepository paymentRepository;
    @Autowired private OnlineOrderRepository orderRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private AppUserRepository userRepository;
    @Autowired private WebApplicationContext context;

    private AppUser cashier;

    @BeforeEach
    void setUp() {
        AppUser user = new AppUser();
        user.setUsername("cashier" + System.nanoTime());
        user.setPasswordHash("{noop}x");
        user.setRole(Role.CASHIER);
        cashier = userRepository.save(user);
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(new Check(Outcome.NOT_PAID, null));
    }

    private Product product(String price) {
        Brand brand = new Brand();
        brand.setName("Brand-" + System.nanoTime());
        brand = brandRepository.save(brand);
        Model model = new Model();
        model.setName("Model-" + System.nanoTime());
        model.setBrand(brand);
        model = modelRepository.save(model);
        Color color = new Color();
        color.setName("Color-" + System.nanoTime());
        color = colorRepository.save(color);
        Product product = new Product();
        product.setModel(model);
        product.setColor(color);
        product.setName(model.getName() + " " + color.getName());
        product.setAvailableUnit(10);
        product.setSalePrice(new BigDecimal(price));
        return productRepository.save(product);
    }

    private ShopOrderDTO order(Product p, int quantity) {
        String phone = "0" + (10_000_000 + System.nanoTime() % 89_999_999);
        return orderService.place(new ShopOrderRequestDTO("Dara", phone, null,
                List.of(new ShopOrderRequestDTO.Line(p.getId(), quantity))));
    }

    private Long orderId(String code) {
        return orderRepository.findByCode(code).orElseThrow().getId();
    }

    /** What Bakong reports once the customer has paid this QR. */
    private static Check paid(KhqrDTO qr, BigDecimal amount) {
        return new Check(Outcome.PAID, new BakongClient.Transaction("hash-" + qr.id(), "dara@abaa", ACCOUNT, "USD",
                amount, "", System.currentTimeMillis(), System.currentTimeMillis()));
    }

    /** Skips the wait before the next question to Bakong about one QR, as if it was last asked long ago. */
    private void allowNextCheck(Long paymentId) {
        KhqrPayment p = paymentRepository.findById(paymentId).orElseThrow();
        p.setLastCheckedAt(LocalDateTime.now().minusHours(1));
        paymentRepository.save(p);
    }

    private void expire(Long paymentId) {
        KhqrPayment p = paymentRepository.findById(paymentId).orElseThrow();
        p.setExpiresAt(LocalDateTime.now().minusMinutes(5));
        p.setLastCheckedAt(LocalDateTime.now().minusHours(1));
        paymentRepository.save(p);
    }

    /** The register's total for one unit, the way SaleServiceImpl works it out. */
    private BigDecimal registerTotal(String price) {
        BigDecimal rate = settingsService.current().getTaxRate();
        BigDecimal subtotal = new BigDecimal(price).setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = rate == null ? BigDecimal.ZERO
                : subtotal.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);
    }

    private SaleDTO qrSale(Product p, Long khqrPaymentId) {
        ProductSoldDTO line = new ProductSoldDTO();
        line.setProductId(p.getId());
        line.setNumberOfUnit(1);
        SaleDTO sale = new SaleDTO();
        sale.setProductSold(List.of(line));
        sale.setPaymentMethod(PaymentMethod.QR);
        sale.setKhqrPaymentId(khqrPaymentId);
        return sale;
    }

    @Test
    void shopOrder_paidByKhqr_isHandedOverWithoutTakingMoneyAgain() {
        Product p = product("12.50");
        ShopOrderDTO placed = order(p, 2);

        KhqrDTO qr = khqrService.forOrder(placed.code());
        assertThat(qr.status()).isEqualTo(KhqrStatus.PENDING);
        assertThat(qr.amount()).isEqualByComparingTo(placed.estimatedTotal());
        assertThat(qr.qr()).startsWith("000201010212").contains(ACCOUNT).contains(placed.code()).contains("Samnang Phone");
        assertThat(qr.billNumber()).isEqualTo(placed.code());
        assertThat(qr.secondsLeft()).isBetween(500L, 600L);
        // Asking again (a page reload) shows the same QR rather than a second one to pay.
        assertThat(khqrService.forOrder(placed.code()).id()).isEqualTo(qr.id());

        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, new BigDecimal(qr.amount().toPlainString())));
        KhqrDTO after = khqrService.orderPayment(placed.code()).orElseThrow();
        assertThat(after.status()).isEqualTo(KhqrStatus.PAID);
        assertThat(after.paidAt()).isNotNull();
        assertThat(after.secondsLeft()).isZero();

        ShopOrderDTO tracked = orderService.track(placed.code());
        assertThat(tracked.paidAt()).isNotNull();
        assertThat(tracked.paidAmount()).isEqualByComparingTo(qr.amount());
        // A paid order isn't offered a new QR.
        assertThat(khqrService.forOrder(placed.code()).id()).isEqualTo(qr.id());

        Long id = orderId(placed.code());
        orderService.setStatus(id, new OrderStatusDTO(OrderStatus.CONFIRMED, null));
        SaleResponseDTO receipt = orderService.complete(id, new CompleteOrderDTO(PaymentMethod.CASH, null, null, null, null), cashier);

        assertThat(receipt.getPaymentMethod()).isEqualTo(PaymentMethod.QR);
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo(qr.amount());
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("0");
        assertThat(paymentRepository.findById(qr.id()).orElseThrow().getSale().getId()).isEqualTo(receipt.getSaleId());
        assertThat(orderService.track(placed.code()).status()).isEqualTo(OrderStatus.COMPLETED);
    }

    @Test
    void checkout_remembersTheShopperChoseKhqr() {
        Product p = product("10.00");
        String phone = "0" + (10_000_000 + System.nanoTime() % 89_999_999);
        ShopOrderDTO placed = orderService.place(new ShopOrderRequestDTO("Dara", phone, null,
                List.of(new ShopOrderRequestDTO.Line(p.getId(), 1)), com.samang.pos.pos_system.entity.OrderPayment.KHQR));

        assertThat(placed.payBy()).isEqualTo(com.samang.pos.pos_system.entity.OrderPayment.KHQR);
        assertThat(orderService.get(orderId(placed.code())).payBy()).isEqualTo(com.samang.pos.pos_system.entity.OrderPayment.KHQR);
        assertThat(order(p, 1).payBy()).isEqualTo(com.samang.pos.pos_system.entity.OrderPayment.COUNTER);
    }

    @Test
    void aPaidOrder_cantBeDiscountedAtTheCounter() {
        ShopOrderDTO placed = order(product("40.00"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, qr.amount()));
        khqrService.orderPayment(placed.code());

        Long id = orderId(placed.code());
        assertThatThrownBy(() -> orderService.complete(id,
                new CompleteOrderDTO(PaymentMethod.CASH, null, null, new BigDecimal("5"), null), cashier))
                .hasMessageContaining("can't be discounted");
    }

    @Test
    void aNewQr_waitsOneIntervalBeforeAskingBakong() {
        ShopOrderDTO placed = order(product("9.99"), 1);
        khqrService.forOrder(placed.code());

        khqrService.orderPayment(placed.code());

        verify(bakong, times(0)).checkByMd5(anyString(), anyBoolean());
    }

    @Test
    void pollingAsksBakongAtMostOncePerInterval() {
        ShopOrderDTO placed = order(product("9.99"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        allowNextCheck(qr.id());

        for (int i = 0; i < 5; i++) {
            khqrService.orderPayment(placed.code());
        }

        verify(bakong, times(1)).checkByMd5(anyString(), anyBoolean());
    }

    @Test
    void anExpiredQr_isReplacedByANewOne() {
        ShopOrderDTO placed = order(product("15.00"), 1);
        KhqrDTO first = khqrService.forOrder(placed.code());
        expire(first.id());

        assertThat(khqrService.orderPayment(placed.code()).orElseThrow().status()).isEqualTo(KhqrStatus.EXPIRED);
        KhqrDTO second = khqrService.forOrder(placed.code());

        assertThat(second.id()).isNotEqualTo(first.id());
        assertThat(second.status()).isEqualTo(KhqrStatus.PENDING);
        assertThat(second.qr()).isNotEqualTo(first.qr());
    }

    @Test
    void whenBakongCantBeAsked_anOldQrStaysOpen_andIsStillPaidLater() {
        ShopOrderDTO placed = order(product("15.00"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        expire(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(new Check(Outcome.UNKNOWN, null));

        // "Couldn't find out" (quota, network) is not "not paid": the QR mustn't expire on it.
        assertThat(khqrService.orderPayment(placed.code()).orElseThrow().status()).isEqualTo(KhqrStatus.PENDING);

        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, qr.amount()));
        assertThat(khqrService.checkPendingOrderPayments(5)).isEqualTo(1);
        assertThat(orderService.track(placed.code()).paidAt()).isNotNull();
    }

    @Test
    void aTransactionForAnotherAmount_isNotAccepted() {
        ShopOrderDTO placed = order(product("20.00"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, new BigDecimal("0.01")));

        assertThat(khqrService.orderPayment(placed.code()).orElseThrow().status()).isEqualTo(KhqrStatus.PENDING);
        assertThat(orderService.track(placed.code()).paidAt()).isNull();
    }

    @Test
    void aCancelledOrder_cantBePaidOnline() {
        ShopOrderDTO placed = order(product("20.00"), 1);
        orderService.setStatus(orderId(placed.code()), new OrderStatusDTO(OrderStatus.CANCELLED, "Sold out"));

        assertThatThrownBy(() -> khqrService.forOrder(placed.code())).hasMessageContaining("can't be paid online");
    }

    @Test
    void register_sellsOnlyOnAConfirmedPaymentForExactlyTheTotal_once() {
        Product p = product("25.00");
        BigDecimal total = registerTotal("25.00");
        KhqrDTO qr = khqrService.forRegister(total, cashier);
        assertThat(qr.billNumber()).startsWith("POS-");

        assertThatThrownBy(() -> saleService.sell(qrSale(p, qr.id()), cashier)).hasMessageContaining("hasn't confirmed");

        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, total));
        assertThat(khqrService.registerPayment(qr.id()).status()).isEqualTo(KhqrStatus.PAID);

        SaleResponseDTO receipt = saleService.sell(qrSale(p, qr.id()), cashier);
        assertThat(receipt.getPaymentMethod()).isEqualTo(PaymentMethod.QR);
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo(total);
        assertThat(paymentRepository.findById(qr.id()).orElseThrow().getSale().getId()).isEqualTo(receipt.getSaleId());

        assertThatThrownBy(() -> saleService.sell(qrSale(p, qr.id()), cashier)).hasMessageContaining("already used for sale");
        // Nothing was taken from stock by the refused sales.
        assertThat(productRepository.findById(p.getId()).orElseThrow().getAvailableUnit()).isEqualTo(9);
    }

    @Test
    void register_refusesAPaymentForAnotherAmount_orOnACashSale() {
        Product p = product("25.00");
        KhqrDTO qr = khqrService.forRegister(new BigDecimal("1.00"), cashier);
        allowNextCheck(qr.id());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, new BigDecimal("1.00")));
        khqrService.registerPayment(qr.id());

        assertThatThrownBy(() -> saleService.sell(qrSale(p, qr.id()), cashier)).hasMessageContaining("the sale comes to");

        SaleDTO cash = qrSale(p, qr.id());
        cash.setPaymentMethod(PaymentMethod.CASH);
        cash.setAmountPaid(new BigDecimal("100"));
        assertThatThrownBy(() -> saleService.sell(cash, cashier)).hasMessageContaining("only pay for a QR sale");
    }

    @Test
    void staffVerify_asksBakongNow_pastTheDailyLimit_andMarksTheOrderPaid() {
        ShopOrderDTO placed = order(product("20.00"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        when(bakong.checkByMd5(anyString(), anyBoolean())).thenReturn(paid(qr, qr.amount()));

        // No waiting for the polling interval: staff asked.
        KhqrService.VerifyResult result = khqrService.verifyOrderPayment(orderId(placed.code()));

        assertThat(result.paid()).isTrue();
        assertThat(result.message()).contains("confirmed");
        verify(bakong).checkByMd5(anyString(), org.mockito.ArgumentMatchers.eq(false));
        assertThat(orderService.track(placed.code()).paidAt()).isNotNull();
        assertThat(khqrService.verifyOrderPayment(orderId(placed.code())).message()).contains("already paid");
    }

    @Test
    void staffVerify_saysWhenNothingIsPaid_andWaitsTenSecondsBeforeAskingAgain() {
        ShopOrderDTO placed = order(product("20.00"), 1);
        Long id = orderId(placed.code());
        assertThat(khqrService.verifyOrderPayment(id).message()).contains("hasn't opened a KHQR");

        khqrService.forOrder(placed.code());
        KhqrService.VerifyResult first = khqrService.verifyOrderPayment(id);
        KhqrService.VerifyResult second = khqrService.verifyOrderPayment(id);

        assertThat(first.paid()).isFalse();
        assertThat(first.message()).contains("no payment");
        assertThat(second.message()).contains("a moment ago");
        verify(bakong, times(1)).checkByMd5(anyString(), anyBoolean());
    }

    @Test
    void theFirstLookAfterAQrRunsOut_goesPastTheDailyLimit_otherChecksDont() {
        ShopOrderDTO placed = order(product("20.00"), 1);
        KhqrDTO qr = khqrService.forOrder(placed.code());
        allowNextCheck(qr.id());
        khqrService.orderPayment(placed.code());
        verify(bakong).checkByMd5(anyString(), org.mockito.ArgumentMatchers.eq(true));

        KhqrPayment p = paymentRepository.findById(qr.id()).orElseThrow();
        p.setExpiresAt(LocalDateTime.now().minusSeconds(5));
        p.setLastCheckedAt(LocalDateTime.now().minusMinutes(1));
        paymentRepository.save(p);
        khqrService.orderPayment(placed.code());
        verify(bakong).checkByMd5(anyString(), org.mockito.ArgumentMatchers.eq(false));
    }

    @Test
    void http_shopPaysWithoutSignIn_registerNeedsStaff() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        ShopOrderDTO placed = order(product("30.00"), 1);

        mvc.perform(get("/shop/info")).andExpect(status().isOk()).andExpect(jsonPath("$.khqr").value(true));
        // Before any QR is made there's nothing to show, which isn't an error.
        mvc.perform(get("/shop/orders/{code}/khqr", placed.code())).andExpect(status().isNoContent());
        mvc.perform(post("/shop/orders/{code}/khqr", placed.code().toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.qr").isString());
        mvc.perform(get("/shop/orders/{code}/khqr", placed.code())).andExpect(status().isOk());
        mvc.perform(get("/shop/orders/{code}/khqr", "NOPE1234")).andExpect(status().isNotFound());

        mvc.perform(post("/payments/khqr").contentType(MediaType.APPLICATION_JSON).content("{\"amount\":5}"))
                .andExpect(status().isUnauthorized());

        String login = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin12345\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.read(login, "$.token");

        mvc.perform(get("/payments/khqr").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true));
        String created = mvc.perform(post("/payments/khqr").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":5.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(5.5))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.id");
        mvc.perform(get("/payments/khqr/{id}", id).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(post("/payments/khqr").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0}"))
                .andExpect(status().isBadRequest());
    }
}
