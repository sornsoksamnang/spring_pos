package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleSummaryDTO;
import com.samang.pos.pos_system.dto.report.DailySalesDTO;
import com.samang.pos.pos_system.dto.report.SalesSummaryReportDTO;
import com.samang.pos.pos_system.dto.report.TopProductDTO;
import com.samang.pos.pos_system.entity.*;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.*;
import com.samang.pos.pos_system.util.DateRange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Each test uses its own pair of past days, so tests don't see each other's sales.
 * Product A: imported 10 @ 50 and 10 @ 70 (average cost 60), sells at 100.
 * Product B: never imported with a price (cost unknown), sells at 10.
 * Day 1: cashier1 sells 2 x A by card (total 200).
 * Day 2: cashier2 sells 1 x A + 2 x B, discount 10, cash 150 (subtotal 120, total 110).
 */
@SpringBootTest
@ActiveProfiles("dev")
public class ReportIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:report_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private SaleService saleService;
    @Autowired private ReportService reportService;
    @Autowired private ProductService productService;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private AppUserRepository userRepository;
    @Autowired private SaleRepository saleRepository;

    private static int nextYear = 2001;

    private LocalDate day1;
    private LocalDate day2;
    private Product a;
    private Product b;
    private AppUser cashier1;
    private AppUser cashier2;
    private AppUser admin;

    @BeforeEach
    void setUp() {
        day1 = LocalDate.of(nextYear++, 3, 1);
        day2 = day1.plusDays(1);

        a = product("100.00", null);
        importStock(a, 10, "50");
        importStock(a, 10, "70");
        b = product("10.00", 5);

        cashier1 = user(Role.CASHIER);
        cashier2 = user(Role.CASHIER);
        admin = user(Role.ADMIN);

        SaleDTO s1 = sale(line(a, 2));
        s1.setPaymentMethod(PaymentMethod.CARD);
        sellOn(day1, s1, cashier1);

        SaleDTO s2 = sale(line(a, 1), line(b, 2));
        s2.setDiscountAmount(new BigDecimal("10"));
        s2.setPaymentMethod(PaymentMethod.CASH);
        s2.setAmountPaid(new BigDecimal("150"));
        sellOn(day2, s2, cashier2);
    }

    @Test
    void summary_oneDay() {
        SalesSummaryReportDTO r = reportService.summary(DateRange.of(day2, day2));

        assertThat(r.numberOfSales()).isEqualTo(1);
        assertThat(r.unitsSold()).isEqualTo(3);
        assertThat(r.subtotal()).isEqualByComparingTo("120");
        assertThat(r.discounts()).isEqualByComparingTo("10");
        assertThat(r.revenue()).isEqualByComparingTo("110");
        assertThat(r.costOfGoods()).isEqualByComparingTo("60");
        assertThat(r.grossProfit()).isEqualByComparingTo("50");
        assertThat(r.unitsWithoutCost()).isEqualTo(2);
        assertThat(r.revenueByPaymentMethod()).containsOnlyKeys(PaymentMethod.CASH);
        assertThat(r.revenueByPaymentMethod().get(PaymentMethod.CASH)).isEqualByComparingTo("110");
    }

    @Test
    void summary_twoDays() {
        SalesSummaryReportDTO r = reportService.summary(DateRange.of(day1, day2));

        assertThat(r.numberOfSales()).isEqualTo(2);
        assertThat(r.unitsSold()).isEqualTo(5);
        assertThat(r.revenue()).isEqualByComparingTo("310");
        assertThat(r.averageSale()).isEqualByComparingTo("155");
        assertThat(r.costOfGoods()).isEqualByComparingTo("180");
        assertThat(r.grossProfit()).isEqualByComparingTo("130");
        assertThat(r.revenueByPaymentMethod().get(PaymentMethod.CARD)).isEqualByComparingTo("200");
    }

    @Test
    void summary_dayWithNoSales_isAllZero() {
        SalesSummaryReportDTO r = reportService.summary(DateRange.of(day1.minusDays(10), day1.minusDays(10)));

        assertThat(r.numberOfSales()).isZero();
        assertThat(r.revenue()).isEqualByComparingTo("0");
        assertThat(r.averageSale()).isEqualByComparingTo("0");
    }

    @Test
    void daily_hasOneRowPerDay_includingEmptyDays() {
        List<DailySalesDTO> days = reportService.daily(DateRange.of(day1.minusDays(1), day2));

        assertThat(days).extracting(DailySalesDTO::date).containsExactly(day1.minusDays(1), day1, day2);
        assertThat(days.get(0).numberOfSales()).isZero();
        assertThat(days.get(1).revenue()).isEqualByComparingTo("200");
        assertThat(days.get(2).revenue()).isEqualByComparingTo("110");
    }

    @Test
    void topProducts_ordersByUnitsSold() {
        List<TopProductDTO> top = reportService.topProducts(DateRange.of(day1, day2), 10);

        assertThat(top).extracting(TopProductDTO::productId).containsExactly(a.getId(), b.getId());
        assertThat(top.get(0).unitsSold()).isEqualTo(3);
        assertThat(top.get(0).salesAmount()).isEqualByComparingTo("300");
        assertThat(reportService.topProducts(DateRange.of(day1, day2), 1)).hasSize(1);
    }

    @Test
    void topProducts_andLowStock_carryTheProductPhoto() {
        a.setImagePath("/products/%d/image?v=1".formatted(a.getId()));
        productRepository.save(a);

        assertThat(reportService.topProducts(DateRange.of(day1, day2), 10).get(0).imagePath())
                .isEqualTo("/products/%d/image?v=1".formatted(a.getId()));
        reportService.lowStock(1_000_000).stream().filter(l -> l.productId().equals(a.getId())).findFirst()
                .ifPresentOrElse(l -> assertThat(l.imagePath()).isEqualTo(a.getImagePath()),
                        () -> { throw new AssertionError("product a missing from low stock"); });
    }

    @Test
    void lowStock_listsProductsAtOrBelowThreshold() {
        // a: 20 - 3 = 17 left, b: 5 - 2 = 3 left
        var low = reportService.lowStock(5).stream().map(l -> l.productId()).toList();

        assertThat(low).contains(b.getId()).doesNotContain(a.getId());
    }

    @Test
    void list_cashierSeesOnlyOwnSales() {
        Page<SaleSummaryDTO> page = saleService.list(DateRange.of(day1, day2), null, cashier1, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).itemCount()).isEqualTo(2);

        // a cashier can't widen the filter to someone else
        Page<SaleSummaryDTO> tried = saleService.list(DateRange.of(day1, day2), cashier2.getId(), cashier1, PageRequest.of(0, 10));
        assertThat(tried.getTotalElements()).isEqualTo(1);
        assertThat(tried.getContent().get(0).cashierName()).isEqualTo(cashier1.getFullName());
    }

    @Test
    void list_adminSeesAll_newestFirst_andCanFilter() {
        Page<SaleSummaryDTO> all = saleService.list(DateRange.of(day1, day2), null, admin, PageRequest.of(0, 10));
        assertThat(all.getTotalElements()).isEqualTo(2);
        assertThat(all.getContent().get(0).saleDate().toLocalDate()).isEqualTo(day2);
        assertThat(all.getContent().get(0).itemCount()).isEqualTo(3);

        Page<SaleSummaryDTO> filtered = saleService.list(DateRange.of(day1, day2), cashier2.getId(), admin, PageRequest.of(0, 10));
        assertThat(filtered.getTotalElements()).isEqualTo(1);
    }

    @Test
    void dateRange_backwards_isRejected() {
        assertThatThrownBy(() -> DateRange.of(day2, day1)).isInstanceOf(BadRequestException.class);
    }

    // --- helpers

    private Product product(String price, Integer stock) {
        Brand brand = new Brand();
        brand.setName("B" + System.nanoTime());
        brand = brandRepository.save(brand);
        Model model = new Model();
        model.setName("M" + System.nanoTime());
        model.setBrand(brand);
        model = modelRepository.save(model);
        Color color = new Color();
        color.setName("C" + System.nanoTime());
        color = colorRepository.save(color);
        Product p = new Product();
        p.setModel(model);
        p.setColor(color);
        p.setName(model.getName() + " " + color.getName());
        p.setSalePrice(new BigDecimal(price));
        p.setAvailableUnit(stock);
        return productRepository.save(p);
    }

    private void importStock(Product p, int units, String price) {
        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(p.getId());
        dto.setImportUnit(units);
        dto.setImportPrice(new BigDecimal(price));
        productService.importProduct(dto);
    }

    private AppUser user(Role role) {
        AppUser u = new AppUser();
        u.setUsername("u" + System.nanoTime());
        u.setPasswordHash("{noop}x");
        u.setFullName("Name " + System.nanoTime());
        u.setRole(role);
        return userRepository.save(u);
    }

    private static ProductSoldDTO line(Product p, int units) {
        ProductSoldDTO dto = new ProductSoldDTO();
        dto.setProductId(p.getId());
        dto.setNumberOfUnit(units);
        return dto;
    }

    private static SaleDTO sale(ProductSoldDTO... lines) {
        SaleDTO dto = new SaleDTO();
        dto.setProductSold(List.of(lines));
        return dto;
    }

    /**
     * Rings the sale up as the cashier, then moves it to 10:00 on the given day. Only admins may pass
     * a sale date to the service, but the reports need sales by particular cashiers on particular days.
     */
    private void sellOn(LocalDate day, SaleDTO dto, AppUser cashier) {
        Long saleId = saleService.sell(dto, cashier).getSaleId();
        var sale = saleRepository.findById(saleId).orElseThrow();
        sale.setSaleDate(day.atTime(10, 0));
        saleRepository.save(sale);
    }
}
