package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.CloseShiftDTO;
import com.samang.pos.pos_system.dto.CustomerDTO;
import com.samang.pos.pos_system.dto.CustomerRequestDTO;
import com.samang.pos.pos_system.dto.OpenShiftDTO;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.ShiftDTO;
import com.samang.pos.pos_system.dto.StockAdjustmentDTO;
import com.samang.pos.pos_system.dto.StockMovementDTO;
import com.samang.pos.pos_system.dto.StoreSettingsDTO;
import com.samang.pos.pos_system.dto.report.SalesSummaryReportDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.SaleStatus;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.util.DateRange;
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
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tax, riel, refunds and voids, shifts, stock history, barcodes, customers and exports. */
@SpringBootTest
@ActiveProfiles("dev")
public class StoreOperationsIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:store_ops_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private SaleService saleService;
    @Autowired private RefundService refundService;
    @Autowired private ShiftService shiftService;
    @Autowired private SettingsService settingsService;
    @Autowired private ProductService productService;
    @Autowired private CustomerService customerService;
    @Autowired private ReportService reportService;
    @Autowired private ExportService exportService;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private AppUserRepository userRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private AppUser cashier;
    private AppUser admin;

    @BeforeEach
    void setUp() {
        settings("0", "4000");
        cashier = newUser(Role.CASHIER);
        admin = newUser(Role.ADMIN);
    }

    private void settings(String taxRate, String exchangeRate) {
        settingsService.update(new StoreSettingsDTO("Test Shop", null, null, null,
                new BigDecimal(taxRate), new BigDecimal(exchangeRate), null));
    }

    private AppUser newUser(Role role) {
        AppUser user = new AppUser();
        user.setUsername("user" + System.nanoTime());
        user.setPasswordHash("{noop}x");
        user.setFullName("Test " + role);
        user.setRole(role);
        return userRepository.save(user);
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
        product.setSalePrice(new BigDecimal(price));
        return productRepository.save(product);
    }

    private static ProductSoldDTO line(Product p, int units) {
        ProductSoldDTO dto = new ProductSoldDTO();
        dto.setProductId(p.getId());
        dto.setNumberOfUnit(units);
        return dto;
    }

    private static SaleDTO card(ProductSoldDTO... lines) {
        SaleDTO dto = new SaleDTO();
        dto.setProductSold(List.of(lines));
        dto.setPaymentMethod(PaymentMethod.CARD);
        return dto;
    }

    private static SaleDTO cash(String usd, String khr, ProductSoldDTO... lines) {
        SaleDTO dto = card(lines);
        dto.setPaymentMethod(PaymentMethod.CASH);
        dto.setAmountPaid(usd == null ? null : new BigDecimal(usd));
        dto.setAmountPaidKhr(khr == null ? null : new BigDecimal(khr));
        return dto;
    }

    private SaleResponseDTO refund(Long saleId, ProductSoldDTO... lines) {
        return refundService.refund(saleId, new RefundRequestDTO(List.of(lines), "Changed mind"), admin);
    }

    private int stockOf(Product p) {
        return productRepository.findById(p.getId()).orElseThrow().getAvailableUnit();
    }

    private SalesSummaryReportDTO today() {
        return reportService.summary(DateRange.of(null, null));
    }

    // --- tax and riel ---

    @Test
    void tax_isAddedAfterTheDiscount() {
        settings("10", "4000");
        SaleDTO dto = card(line(product(5, "50.00"), 2));
        dto.setDiscountAmount(new BigDecimal("10"));

        SaleResponseDTO receipt = saleService.sell(dto, cashier);

        assertThat(receipt.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(receipt.getTaxRate()).isEqualByComparingTo("10");
        assertThat(receipt.getTaxAmount()).isEqualByComparingTo("9.00");
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("99.00");
    }

    @Test
    void cash_inDollarsAndRiel_givesChangeInBoth() {
        SaleResponseDTO receipt = saleService.sell(cash("5", "22000", line(product(5, "10.00"), 1)), cashier);

        assertThat(receipt.getTotalKhr()).isEqualByComparingTo("40000");
        assertThat(receipt.getAmountPaidKhr()).isEqualByComparingTo("22000");
        assertThat(receipt.getAmountPaid()).isEqualByComparingTo("10.50");
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("0.50");
        assertThat(receipt.getChangeKhr()).isEqualByComparingTo("2000");
    }

    @Test
    void cash_inRiel_isComparedToTheNearest100() {
        // $10.01 is 40,040 riel, which rounds to 40,000: the smallest note is 100.
        SaleResponseDTO receipt = saleService.sell(cash(null, "40000", line(product(5, "10.01"), 1)), cashier);
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("0.00");

        assertThatThrownBy(() -> saleService.sell(cash(null, "39000", line(product(5, "10.00"), 1)), cashier))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("less than the total");
    }

    // --- refunds and voids ---

    @Test
    void refund_givesBackTheDiscountedShare_andRestocks() {
        Product p = product(5, "50.00");
        SaleDTO dto = card(line(p, 3));
        dto.setDiscountAmount(new BigDecimal("15"));
        Long saleId = saleService.sell(dto, cashier).getSaleId();

        SaleResponseDTO afterOne = refund(saleId, line(p, 1));
        assertThat(afterOne.getStatus()).isEqualTo(SaleStatus.PARTLY_REFUNDED);
        assertThat(afterOne.getRefundedAmount()).isEqualByComparingTo("45.00");
        assertThat(afterOne.getRefunds()).hasSize(1);
        assertThat(stockOf(p)).isEqualTo(3);

        SaleResponseDTO afterAll = refund(saleId, line(p, 2));
        assertThat(afterAll.getStatus()).isEqualTo(SaleStatus.REFUNDED);
        assertThat(afterAll.getRefundedAmount()).isEqualByComparingTo("135.00");
        assertThat(stockOf(p)).isEqualTo(5);

        assertThatThrownBy(() -> refund(saleId, line(p, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been refunded");
    }

    @Test
    void refund_moreThanIsLeft_isRejected_andChangesNothing() {
        Product p = product(5, "10.00");
        Product other = product(5, "10.00");
        Long saleId = saleService.sell(card(line(p, 2)), cashier).getSaleId();

        assertThatThrownBy(() -> refund(saleId, line(p, 3)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only 2 of");
        assertThatThrownBy(() -> refund(saleId, line(other, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("is not on sale");
        assertThat(stockOf(p)).isEqualTo(3);
    }

    @Test
    void refunds_comeOffTheReport() {
        Product p = product(5, "50.00");
        SalesSummaryReportDTO before = today();
        Long saleId = saleService.sell(card(line(p, 2)), cashier).getSaleId();
        refund(saleId, line(p, 1));
        SalesSummaryReportDTO after = today();

        assertThat(after.numberOfSales() - before.numberOfSales()).isEqualTo(1);
        assertThat(after.numberOfRefunds() - before.numberOfRefunds()).isEqualTo(1);
        assertThat(after.refunds().subtract(before.refunds())).isEqualByComparingTo("50.00");
        assertThat(after.revenue().subtract(before.revenue())).isEqualByComparingTo("50.00");
        assertThat(after.unitsSold() - before.unitsSold()).isEqualTo(1);
    }

    @Test
    void void_restocks_andTheSaleDropsOutOfTheReport() {
        Product p = product(5, "20.00");
        SalesSummaryReportDTO before = today();
        Long saleId = saleService.sell(card(line(p, 2)), cashier).getSaleId();

        SaleResponseDTO voided = refundService.voidSale(saleId, "Rang up twice", admin);

        assertThat(voided.getStatus()).isEqualTo(SaleStatus.VOIDED);
        assertThat(stockOf(p)).isEqualTo(5);
        SalesSummaryReportDTO after = today();
        assertThat(after.numberOfSales()).isEqualTo(before.numberOfSales());
        assertThat(after.revenue()).isEqualByComparingTo(before.revenue());
        assertThat(after.refunds()).isEqualByComparingTo(before.refunds());

        assertThatThrownBy(() -> refundService.voidSale(saleId, "again", admin)).hasMessageContaining("already voided");
        assertThatThrownBy(() -> refund(saleId, line(p, 1))).hasMessageContaining("voided");
    }

    @Test
    void void_afterARefund_isRejected() {
        Product p = product(5, "20.00");
        Long saleId = saleService.sell(card(line(p, 2)), cashier).getSaleId();
        refund(saleId, line(p, 1));

        assertThatThrownBy(() -> refundService.voidSale(saleId, "mistake", admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("refund the rest");
    }

    // --- shifts ---

    @Test
    void shift_expectsOpeningCashPlusCashSalesMinusCashRefunds() {
        Product p = product(10, "10.00");
        shiftService.open(new OpenShiftDTO(new BigDecimal("20")), cashier);
        assertThatThrownBy(() -> shiftService.open(new OpenShiftDTO(BigDecimal.ZERO), cashier))
                .hasMessageContaining("already have a shift open");

        Long cashSale = saleService.sell(cash("20", null, line(p, 2)), cashier).getSaleId();
        saleService.sell(card(line(p, 1)), cashier);
        refundService.refund(cashSale, new RefundRequestDTO(List.of(line(p, 1)), "Faulty"), cashier);

        ShiftDTO open = shiftService.current(cashier).orElseThrow();
        assertThat(open.numberOfSales()).isEqualTo(2);
        assertThat(open.cashSales()).isEqualByComparingTo("20.00");
        assertThat(open.cashRefunds()).isEqualByComparingTo("10.00");
        assertThat(open.expectedCash()).isEqualByComparingTo("30.00");

        // $25 and 20,000 riel at 4,000 = $30.
        ShiftDTO closed = shiftService.close(new CloseShiftDTO(new BigDecimal("25"), new BigDecimal("20000"), null), cashier);
        assertThat(closed.countedCash()).isEqualByComparingTo("30.00");
        assertThat(closed.difference()).isEqualByComparingTo("0.00");
        assertThat(shiftService.current(cashier)).isEmpty();
    }

    @Test
    void shift_shortCount_showsTheDifference() {
        shiftService.open(new OpenShiftDTO(new BigDecimal("50")), cashier);
        ShiftDTO closed = shiftService.close(new CloseShiftDTO(new BigDecimal("48"), null, "Two dollars missing"), cashier);
        assertThat(closed.difference()).isEqualByComparingTo("-2.00");
        assertThat(closed.note()).isEqualTo("Two dollars missing");
    }

    // --- stock history and barcodes ---

    @Test
    void stockHistory_recordsEveryChange_withTheBalance() {
        Product p = product(0, "10.00");
        ProductImportDTO receive = new ProductImportDTO();
        receive.setProductId(p.getId());
        receive.setImportUnit(5);
        receive.setImportPrice(new BigDecimal("6"));
        productService.importProduct(receive, admin);
        Long saleId = saleService.sell(card(line(p, 2)), cashier).getSaleId();
        refund(saleId, line(p, 1));
        productService.adjustStock(p.getId(), new StockAdjustmentDTO(-1, "Screen cracked"), admin);

        List<StockMovementDTO> history = productService.movements(p.getId(), PageRequest.of(0, 10)).getContent();

        assertThat(history).extracting(StockMovementDTO::type).containsExactly(
                MovementType.ADJUSTED, MovementType.REFUNDED, MovementType.SOLD, MovementType.RECEIVED);
        assertThat(history).extracting(StockMovementDTO::quantity).containsExactly(-1, 1, -2, 5);
        assertThat(history).extracting(StockMovementDTO::balanceAfter).containsExactly(3, 4, 3, 5);
        assertThat(history.get(0).note()).isEqualTo("Screen cracked");
        assertThat(history.get(2).referenceId()).isEqualTo(saleId);
        assertThat(stockOf(p)).isEqualTo(3);
    }

    @Test
    void adjust_belowZero_isRejected() {
        Product p = product(1, "10.00");
        assertThatThrownBy(() -> productService.adjustStock(p.getId(), new StockAdjustmentDTO(-2, "Lost"), admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only 1");
        assertThat(stockOf(p)).isEqualTo(1);
    }

    @Test
    void barcode_findsTheProduct_andMustBeUnique() {
        Product p = product(1, "10.00");
        Product other = product(1, "10.00");
        String code = "885" + System.nanoTime();

        productService.setBarcode(p.getId(), " " + code + " ");

        assertThat(productService.findByBarcode(code).id()).isEqualTo(p.getId());
        assertThat(productService.search(code, false, PageRequest.of(0, 5)).getContent())
                .extracting(x -> x.id()).containsExactly(p.getId());
        assertThatThrownBy(() -> productService.setBarcode(other.getId(), code))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already on");
    }

    // --- customers ---

    @Test
    void customer_phoneIsUnique_andTheirSalesAddUp() {
        String phone = "0" + (System.nanoTime() % 100_000_000);
        CustomerDTO dara = customerService.create(new CustomerRequestDTO("Dara", phone.substring(0, 3) + " " + phone.substring(3)));
        assertThat(dara.phone()).isEqualTo(phone);
        assertThatThrownBy(() -> customerService.create(new CustomerRequestDTO("Someone else", phone)))
                .hasMessageContaining("Dara already has");

        Product p = product(5, "30.00");
        SaleDTO dto = card(line(p, 2));
        dto.setCustomerId(dara.id());
        SaleResponseDTO receipt = saleService.sell(dto, cashier);
        refund(receipt.getSaleId(), line(p, 1));

        assertThat(receipt.getCustomerName()).isEqualTo("Dara");
        CustomerDTO after = customerService.get(dara.id());
        assertThat(after.visits()).isEqualTo(1);
        assertThat(after.totalSpent()).isEqualByComparingTo("30.00");
        assertThat(saleService.listForCustomer(dara.id(), admin, PageRequest.of(0, 5)).getTotalElements()).isEqualTo(1);
    }

    // --- exports ---

    @Test
    void productsCsv_isExcelFriendly() {
        Product p = product(3, "12.50");
        productService.setBarcode(p.getId(), "=SUM" + System.nanoTime());

        String csv = new String(exportService.products(), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("﻿Product,Name,Brand");
        assertThat(csv).contains(p.getName() + ",").contains(",3,12.50");
        assertThat(csv).contains(",'=SUM");
    }

    @Test
    void twoRefundsAtTheSameMoment_onlyOneGivesTheMoneyBack() {
        Product p = product(5, "100.00");
        Long saleId = saleService.sell(card(line(p, 1)), cashier).getSaleId();
        RefundRequestDTO request = new RefundRequestDTO(List.of(line(p, 1)), "Changed mind");

        Throwable second = Overlap.run(transactionManager, () -> refundService.refund(saleId, request, admin));

        assertThat(second).isInstanceOf(BadRequestException.class).hasMessageContaining("already been refunded");
        assertThat(saleService.getById(saleId, admin).getRefunds()).hasSize(1);
        assertThat(productRepository.findById(p.getId()).orElseThrow().getAvailableUnit()).isEqualTo(5);
    }
}
