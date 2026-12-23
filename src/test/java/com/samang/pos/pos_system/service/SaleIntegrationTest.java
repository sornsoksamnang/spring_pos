package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("dev")
public class SaleIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:sale_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private SaleService saleService;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SaleRepository saleRepository;
    @Autowired private AppUserRepository userRepository;

    private AppUser cashier;

    @BeforeEach
    void createCashier() {
        cashier = newUser(Role.CASHIER);
    }

    private AppUser newUser(Role role) {
        AppUser user = new AppUser();
        user.setUsername("user" + System.nanoTime());
        user.setPasswordHash("{noop}x");
        user.setFullName("Test " + role);
        user.setRole(role);
        return userRepository.save(user);
    }

    private Product createProduct(Integer stock, String price) {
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

    private static ProductSoldDTO line(Long productId, Integer units) {
        ProductSoldDTO dto = new ProductSoldDTO();
        dto.setProductId(productId);
        dto.setNumberOfUnit(units);
        return dto;
    }

    /** A card sale, so tests that aren't about payment don't need an amount paid. */
    private static SaleDTO sale(ProductSoldDTO... lines) {
        SaleDTO dto = new SaleDTO();
        dto.setProductSold(List.of(lines));
        dto.setPaymentMethod(PaymentMethod.CARD);
        return dto;
    }

    private SaleResponseDTO sell(SaleDTO dto) {
        return saleService.sell(dto, cashier);
    }

    private int stockOf(Product p) {
        return productRepository.findById(p.getId()).orElseThrow().getAvailableUnit();
    }

    @Test
    public void sell_savesSale_reducesStock_andReturnsReceipt() {
        Product phone = createProduct(10, "199.99");
        Product case_ = createProduct(5, "10.00");

        SaleResponseDTO receipt = sell(sale(line(phone.getId(), 2), line(case_.getId(), 3)));

        assertThat(receipt.getSaleId()).isNotNull();
        assertThat(receipt.getSaleDate()).isNotNull();
        assertThat(receipt.getItems()).hasSize(2);
        assertThat(receipt.getItems().get(0).getUnitPrice()).isEqualByComparingTo("199.99");
        assertThat(receipt.getItems().get(0).getAmount()).isEqualByComparingTo("399.98");
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("429.98");

        assertThat(stockOf(phone)).isEqualTo(8);
        assertThat(stockOf(case_)).isEqualTo(2);
        assertThat(saleRepository.findById(receipt.getSaleId())).isPresent();
    }

    @Test
    public void sell_byAdmin_keepsGivenSaleDate() {
        Product p = createProduct(1, "5.00");
        LocalDateTime date = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setSaleDate(date);

        assertThat(saleService.sell(dto, newUser(Role.ADMIN)).getSaleDate()).isEqualTo(date);
    }

    @Test
    public void sell_byCashier_withSaleDate_isRejected_andChangesNothing() {
        Product p = createProduct(1, "5.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setSaleDate(LocalDateTime.now().minusDays(1));

        assertThatThrownBy(() -> sell(dto))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only an admin");
        assertThat(stockOf(p)).isEqualTo(1);
    }

    @Test
    public void sell_withFutureSaleDate_isRejected() {
        Product p = createProduct(1, "5.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setSaleDate(LocalDateTime.now().plusDays(1));

        assertThatThrownBy(() -> saleService.sell(dto, newUser(Role.ADMIN)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("future");
        assertThat(stockOf(p)).isEqualTo(1);
    }

    @Test
    public void sell_sameProductTwice_isCombinedForStockCheck() {
        Product p = createProduct(3, "1.00");

        assertThatThrownBy(() -> sell(sale(line(p.getId(), 2), line(p.getId(), 2))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not enough in stock");
        assertThat(stockOf(p)).isEqualTo(3);
    }

    @Test
    public void sell_notEnoughStock_changesNothing() {
        Product ok = createProduct(10, "1.00");
        Product low = createProduct(1, "1.00");
        long salesBefore = saleRepository.count();

        assertThatThrownBy(() -> sell(sale(line(ok.getId(), 1), line(low.getId(), 2))))
                .isInstanceOf(ApiException.class);

        assertThat(stockOf(ok)).isEqualTo(10);
        assertThat(stockOf(low)).isEqualTo(1);
        assertThat(saleRepository.count()).isEqualTo(salesBefore);
    }

    @Test
    public void sell_productWithoutPrice_isRejected() {
        Product p = createProduct(10, null);

        assertThatThrownBy(() -> sell(sale(line(p.getId(), 1))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no sale price");
    }

    @Test
    public void sell_zeroUnits_isRejected() {
        Product p = createProduct(10, "1.00");

        assertThatThrownBy(() -> sell(sale(line(p.getId(), 0))))
                .isInstanceOf(ApiException.class);
    }

    @Test
    public void sell_unknownProduct_throwsNotFound() {
        assertThatThrownBy(() -> sell(sale(line(999_999L, 1))))
                .isInstanceOf(ResponeNotFoundException.class);
    }

    @Test
    public void getById_returnsSameReceipt() {
        Product p = createProduct(4, "2.50");
        SaleResponseDTO created = sell(sale(line(p.getId(), 2)));

        SaleResponseDTO found = saleService.getById(created.getSaleId(), cashier);

        assertThat(found.getTotalAmount()).isEqualByComparingTo("5.00");
        assertThat(found.getItems()).hasSize(1);
        assertThat(found.getItems().get(0).getProductName()).isEqualTo(p.getName());
    }

    @Test
    public void getById_unknown_throwsNotFound() {
        assertThatThrownBy(() -> saleService.getById(999_999L, cashier))
                .isInstanceOf(ResponeNotFoundException.class);
    }

    @Test
    public void sell_recordsCashierAndCardPayment() {
        Product p = createProduct(5, "20.00");

        SaleResponseDTO receipt = sell(sale(line(p.getId(), 2)));

        assertThat(receipt.getCashierName()).isEqualTo("Test CASHIER");
        assertThat(receipt.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(receipt.getSubtotal()).isEqualByComparingTo("40.00");
        assertThat(receipt.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(receipt.getAmountPaid()).isEqualByComparingTo("40.00");
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("0");
    }

    @Test
    public void sell_cash_givesChange() {
        Product p = createProduct(5, "7.50");
        SaleDTO dto = sale(line(p.getId(), 2));
        dto.setPaymentMethod(PaymentMethod.CASH);
        dto.setAmountPaid(new BigDecimal("20"));

        SaleResponseDTO receipt = sell(dto);

        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("15.00");
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("5.00");
    }

    @Test
    public void sell_cashNotEnough_isRejected_andStockUnchanged() {
        Product p = createProduct(5, "7.50");
        SaleDTO dto = sale(line(p.getId(), 2));
        dto.setPaymentMethod(PaymentMethod.CASH);
        dto.setAmountPaid(new BigDecimal("10"));

        assertThatThrownBy(() -> sell(dto)).hasMessageContaining("less than the total");
        assertThat(stockOf(p)).isEqualTo(5);
    }

    @Test
    public void sell_cashWithoutAmountPaid_isRejected() {
        Product p = createProduct(5, "1.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setPaymentMethod(PaymentMethod.CASH);

        assertThatThrownBy(() -> sell(dto)).hasMessageContaining("Amount paid is required");
    }

    @Test
    public void sell_discountAmount_reducesTotal() {
        Product p = createProduct(5, "100.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setDiscountAmount(new BigDecimal("15"));

        SaleResponseDTO receipt = sell(dto);

        assertThat(receipt.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(receipt.getDiscountAmount()).isEqualByComparingTo("15.00");
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("85.00");
    }

    @Test
    public void sell_discountPercent_isRoundedToCents() {
        Product p = createProduct(5, "33.33");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setDiscountPercent(new BigDecimal("10"));

        SaleResponseDTO receipt = sell(dto);

        assertThat(receipt.getDiscountAmount()).isEqualByComparingTo("3.33");
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("30.00");
    }

    @Test
    public void sell_discountBiggerThanSubtotal_isRejected() {
        Product p = createProduct(5, "10.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setDiscountAmount(new BigDecimal("11"));

        assertThatThrownBy(() -> sell(dto)).isInstanceOf(ApiException.class);
        assertThat(stockOf(p)).isEqualTo(5);
    }

    @Test
    public void sell_bothDiscountKinds_isRejected() {
        Product p = createProduct(5, "10.00");
        SaleDTO dto = sale(line(p.getId(), 1));
        dto.setDiscountAmount(new BigDecimal("1"));
        dto.setDiscountPercent(new BigDecimal("1"));

        assertThatThrownBy(() -> sell(dto)).hasMessageContaining("not both");
    }

    @Test
    public void getById_otherCashiersSale_isHidden_butAdminSeesIt() {
        Product p = createProduct(5, "1.00");
        SaleResponseDTO created = sell(sale(line(p.getId(), 1)));

        AppUser otherCashier = newUser(Role.CASHIER);
        assertThatThrownBy(() -> saleService.getById(created.getSaleId(), otherCashier))
                .isInstanceOf(ResponeNotFoundException.class);

        AppUser admin = newUser(Role.ADMIN);
        assertThat(saleService.getById(created.getSaleId(), admin).getSaleId()).isEqualTo(created.getSaleId());
    }
}
