package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.OrderPayment;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.shop.CompleteOrderDTO;
import com.samang.pos.pos_system.dto.shop.OrderStatusDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.OrderStatus;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.support.Overlap;
import org.springframework.transaction.PlatformTransactionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("dev")
public class OnlineOrderIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:orders_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private OrderService orderService;
    @Autowired private ProductService productService;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private AppUser cashier;

    @BeforeEach
    void setUp() {
        AppUser user = new AppUser();
        user.setUsername("cashier" + System.nanoTime());
        user.setPasswordHash("{noop}x");
        user.setRole(Role.CASHIER);
        cashier = userRepository.save(user);
    }

    private Product product(int stock, String price) {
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
        product.setAvailableUnit(stock);
        product.setSalePrice(price == null ? null : new BigDecimal(price));
        return productRepository.save(product);
    }

    private static String phone() {
        return "0" + (10_000_000 + System.nanoTime() % 89_999_999);
    }

    private ShopOrderDTO order(String phone, Product p, int quantity) {
        return orderService.place(new ShopOrderRequestDTO("Dara", phone, "Blue case please",
                List.of(new ShopOrderRequestDTO.Line(p.getId(), quantity))));
    }

    private Long idOf(ShopOrderDTO placed) {
        return orderService.list(Set.of(), PageRequest.of(0, 50)).getContent().stream()
                .filter(o -> o.code().equals(placed.code())).findFirst().orElseThrow().id();
    }

    @Test
    void place_savesTheOrder_createsTheCustomer_andHidesThePhone() {
        String phone = phone();
        Product p = product(5, "100.00");

        ShopOrderDTO placed = order(phone.substring(0, 3) + " " + phone.substring(3), p, 2);

        assertThat(placed.code()).hasSize(8).matches("[A-Z2-9]+");
        assertThat(placed.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(placed.subtotal()).isEqualByComparingTo("200.00");
        assertThat(placed.phone()).endsWith(phone.substring(phone.length() - 3)).startsWith("***");
        assertThat(customerRepository.findByPhone(phone)).isPresent();
        assertThat(orderService.track(placed.code().toLowerCase()).code()).isEqualTo(placed.code());
        // Ordering doesn't take stock: only the sale at collection does.
        assertThat(productRepository.findById(p.getId()).orElseThrow().getAvailableUnit()).isEqualTo(5);
    }

    @Test
    void place_checksStockPriceAndPhone() {
        Product few = product(1, "50.00");
        Product unpriced = product(5, null);

        assertThatThrownBy(() -> order(phone(), few, 2)).hasMessageContaining("Only 1 of");
        assertThatThrownBy(() -> order(phone(), unpriced, 1)).hasMessageContaining("no longer for sale");
        assertThatThrownBy(() -> order("12ab", few, 1)).hasMessageContaining("phone number");
    }

    @Test
    void place_refusesKhqrWhenItIsNotSetUp() {
        Product p = product(5, "10.00");

        assertThatThrownBy(() -> orderService.place(new ShopOrderRequestDTO("Dara", phone(), null,
                List.of(new ShopOrderRequestDTO.Line(p.getId(), 1)), OrderPayment.KHQR)))
                .hasMessageContaining("KHQR isn't available");
    }

    @Test
    void place_limitsOpenOrdersPerPhone() {
        String phone = phone();
        Product p = product(20, "10.00");
        order(phone, p, 1);
        order(phone, p, 1);
        order(phone, p, 1);

        assertThatThrownBy(() -> order(phone, p, 1))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already have 3 orders waiting");
    }

    @Test
    void status_movesForwardOnly_andCancellingNeedsAReason() {
        Long id = idOf(order(phone(), product(5, "10.00"), 1));

        assertThatThrownBy(() -> orderService.setStatus(id, new OrderStatusDTO(OrderStatus.READY, null)))
                .hasMessageContaining("can't become ready");
        assertThat(orderService.setStatus(id, new OrderStatusDTO(OrderStatus.CONFIRMED, null)).status())
                .isEqualTo(OrderStatus.CONFIRMED);
        assertThatThrownBy(() -> orderService.setStatus(id, new OrderStatusDTO(OrderStatus.CANCELLED, " ")))
                .hasMessageContaining("Say why");

        orderService.setStatus(id, new OrderStatusDTO(OrderStatus.CANCELLED, "Customer changed their mind"));
        String code = orderService.get(id).code();
        assertThat(orderService.track(code).cancelReason()).isEqualTo("Customer changed their mind");
    }

    @Test
    void complete_ringsUpASaleForTheCustomer_onlyOnce() {
        Product p = product(5, "100.00");
        Long id = idOf(order(phone(), p, 2));
        orderService.setStatus(id, new OrderStatusDTO(OrderStatus.CONFIRMED, null));
        orderService.setStatus(id, new OrderStatusDTO(OrderStatus.READY, null));

        SaleResponseDTO receipt = orderService.complete(id,
                new CompleteOrderDTO(PaymentMethod.CASH, new BigDecimal("200"), null, null, null), cashier);

        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("200.00");
        assertThat(receipt.getCustomerName()).isEqualTo("Dara");
        assertThat(productRepository.findById(p.getId()).orElseThrow().getAvailableUnit()).isEqualTo(3);
        assertThat(orderService.get(id).status()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(orderService.get(id).saleId()).isEqualTo(receipt.getSaleId());
        assertThatThrownBy(() -> orderService.complete(id,
                new CompleteOrderDTO(PaymentMethod.CARD, null, null, null, null), cashier))
                .hasMessageContaining("already completed");
    }

    @Test
    void shopSearch_leavesOutProductsWithoutAPrice() {
        Product priced = product(1, "10.00");
        Product unpriced = product(1, null);

        var found = productService.searchForShop((String) null, PageRequest.of(0, 500)).getContent();

        assertThat(found).extracting(x -> x.id()).contains(priced.getId()).doesNotContain(unpriced.getId());
    }

    @Test
    void ringingUpAnOrderTwiceAtTheSameMoment_sellsItOnce() {
        Product p = product(5, "100.00");
        Long id = idOf(order(phone(), p, 1));
        CompleteOrderDTO payment = new CompleteOrderDTO(PaymentMethod.CARD, null, null, null, null);

        Throwable second = Overlap.run(transactionManager, () -> orderService.complete(id, payment, cashier));

        assertThat(second).isInstanceOf(BadRequestException.class).hasMessageContaining("already completed");
        assertThat(productRepository.findById(p.getId()).orElseThrow().getAvailableUnit()).isEqualTo(4);
    }
}
