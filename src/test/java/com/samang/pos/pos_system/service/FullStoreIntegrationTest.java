package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.BranchDTO;
import com.samang.pos.pos_system.dto.BranchUnitsDTO;
import com.samang.pos.pos_system.dto.CustomerRequestDTO;
import com.samang.pos.pos_system.dto.ExchangeRequestDTO;
import com.samang.pos.pos_system.dto.ExpenseDTO;
import com.samang.pos.pos_system.dto.HeldSaleDTO;
import com.samang.pos.pos_system.dto.HoldSaleDTO;
import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.NewPurchaseOrderDTO;
import com.samang.pos.pos_system.dto.OpenShiftDTO;
import com.samang.pos.pos_system.dto.PaymentPartDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.PromotionDTO;
import com.samang.pos.pos_system.dto.PurchaseOrderDTO;
import com.samang.pos.pos_system.dto.ReceivePurchaseDTO;
import com.samang.pos.pos_system.dto.RefundRequestDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.dto.SaleResponseDTO;
import com.samang.pos.pos_system.dto.SerialUnitDTO;
import com.samang.pos.pos_system.dto.StockAdjustmentDTO;
import com.samang.pos.pos_system.dto.StockCountDTO;
import com.samang.pos.pos_system.dto.StockCountResultDTO;
import com.samang.pos.pos_system.dto.StoreSettingsDTO;
import com.samang.pos.pos_system.dto.SupplierDTO;
import com.samang.pos.pos_system.dto.TrackingDTO;
import com.samang.pos.pos_system.dto.TransferDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.entity.PaymentMethod;
import com.samang.pos.pos_system.entity.PurchaseStatus;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.SerialStatus;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BranchRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.PromotionRepository;
import com.samang.pos.pos_system.serviceImpl.BranchService;
import com.samang.pos.pos_system.serviceImpl.ExpenseService;
import com.samang.pos.pos_system.serviceImpl.HeldSaleService;
import com.samang.pos.pos_system.serviceImpl.ProductViews;
import com.samang.pos.pos_system.serviceImpl.PromotionService;
import com.samang.pos.pos_system.serviceImpl.PurchaseService;
import com.samang.pos.pos_system.serviceImpl.SerialService;
import com.samang.pos.pos_system.util.DateRange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** IMEI, split payments, exchanges, promotions, points, offline sales, branches, purchases and held sales. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:full_store;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
class FullStoreIntegrationTest {
    @Autowired private SaleService sales;
    @Autowired private RefundService refunds;
    @Autowired private ShiftService shifts;
    @Autowired private SettingsService settings;
    @Autowired private ProductService productService;
    @Autowired private CustomerService customers;
    @Autowired private ReportService reports;
    @Autowired private SerialService serials;
    @Autowired private BranchService branches;
    @Autowired private PromotionService promotions;
    @Autowired private PurchaseService purchases;
    @Autowired private HeldSaleService held;
    @Autowired private ExpenseService expenses;
    @Autowired private ProductViews views;
    @Autowired private AppUserRepository users;
    @Autowired private BranchRepository branchRepository;
    @Autowired private ProductRepository products;
    @Autowired private PromotionRepository promotionRepository;

    private AppUser admin;
    private AppUser cashier;

    @BeforeEach
    void setUp() {
        promotionRepository.deleteAll();
        points("0");
        admin = user(Role.ADMIN, null);
        cashier = user(Role.CASHIER, null);
    }

    private void points(String perDollar) {
        settings.update(new StoreSettingsDTO("Shop", null, null, null, BigDecimal.ZERO, new BigDecimal("4000"),
                new BigDecimal("20"), new BigDecimal(perDollar), new BigDecimal("0.10"), null));
    }

    private AppUser user(Role role, Branch branch) {
        AppUser u = new AppUser();
        u.setUsername("u" + System.nanoTime());
        u.setPasswordHash("{noop}x");
        u.setRole(role);
        u.setBranch(branch);
        return users.save(u);
    }

    private Long product(int stock, String price) {
        String n = String.valueOf(System.nanoTime());
        return productService.create(new NewProductDTO(null, null, "B" + n, "M" + n, null, "C" + n, new BigDecimal(price),
                stock, stock == 0 ? null : BigDecimal.ONE, null, null, null), admin).id();
    }

    private static ProductSoldDTO line(Long product, int units, String... serials) {
        ProductSoldDTO l = new ProductSoldDTO();
        l.setProductId(product);
        l.setNumberOfUnit(units);
        l.setSerials(List.of(serials));
        return l;
    }

    private static SaleDTO cash(String paid, ProductSoldDTO... lines) {
        SaleDTO s = new SaleDTO();
        s.setProductSold(List.of(lines));
        s.setAmountPaid(new BigDecimal(paid));
        return s;
    }

    private int total(Long product) {
        return products.findById(product).orElseThrow().getAvailableUnit();
    }

    // --- IMEI

    @Test
    void imei_isAskedFor_sold_foundWithItsWarranty_andReturned() {
        Long p = product(2, "100");
        serials.setTracking(p, new TrackingDTO(true, 12));
        serials.add(p, List.of("35 111", "35222"), admin);
        assertThatThrownBy(() -> serials.add(p, List.of("35333"), admin)).hasMessageContaining("0 units");

        assertThatThrownBy(() -> sales.sell(cash("100", line(p, 1)), cashier)).hasMessageContaining("needs an IMEI");
        assertThatThrownBy(() -> sales.sell(cash("100", line(p, 1, "99999")), cashier)).hasMessageContaining("isn't in stock");
        SaleResponseDTO receipt = sales.sell(cash("200", line(p, 2, "35111", "35222")), cashier);
        assertThat(receipt.getItems().get(0).getSerials()).containsExactly("35111", "35222");
        SerialUnitDTO found = serials.find("35111");
        assertThat(found.saleId()).isEqualTo(receipt.getSaleId());
        assertThat(found.warrantyUntil()).isEqualTo(LocalDate.now().plusMonths(12));
        assertThat(found.underWarranty()).isTrue();

        assertThatThrownBy(() -> refunds.refund(receipt.getSaleId(), new RefundRequestDTO(List.of(line(p, 1)), "x"), admin))
                .hasMessageContaining("Choose the IMEI");
        refunds.refund(receipt.getSaleId(), new RefundRequestDTO(List.of(line(p, 1, "35222")), "x"), admin);
        assertThat(serials.find("35222").status()).isEqualTo(SerialStatus.IN_STOCK);
        assertThat(serials.find("35111").status()).isEqualTo(SerialStatus.SOLD);
    }

    @Test
    void imei_ofOldStock_canBeGivenWhenSold_butNeverTwice() {
        Long p = product(2, "100");
        serials.setTracking(p, new TrackingDTO(true, null));
        sales.sell(cash("100", line(p, 1, "OLD1")), cashier);
        assertThatThrownBy(() -> sales.sell(cash("100", line(p, 1, "OLD1")), cashier)).hasMessageContaining("not in stock");
        assertThat(total(p)).isEqualTo(1);
    }

    @Test
    void imei_mustBeNamed_whenAKnownPhoneIsTakenOut() {
        Long p = product(1, "100");
        serials.setTracking(p, new TrackingDTO(true, null));
        serials.add(p, List.of("GONE1"), admin);
        assertThatThrownBy(() -> productService.adjustStock(p, new StockAdjustmentDTO(-1, "Broken"), admin)).hasMessageContaining("Give the IMEI");
        assertThat(total(p)).isEqualTo(1);
        productService.adjustStock(p, new StockAdjustmentDTO(-1, "Broken", List.of("GONE1")), admin);
        assertThat(serials.find("GONE1").status()).isEqualTo(SerialStatus.REMOVED);
    }

    // --- split payment

    @Test
    void split_countsOnlyTheCashInTheDrawer_andVoidGivesEachPartBack() {
        Long p = product(5, "100");
        shifts.open(new OpenShiftDTO(new BigDecimal("10")), admin);
        SaleDTO dto = cash("50", line(p, 1));
        dto.setOtherPayments(List.of(new PaymentPartDTO(PaymentMethod.CARD, new BigDecimal("60"), null)));
        SaleResponseDTO receipt = sales.sell(dto, admin);
        assertThat(receipt.getPaymentMethod()).isEqualTo(PaymentMethod.SPLIT);
        assertThat(receipt.getChangeAmount()).isEqualByComparingTo("10");
        assertThat(receipt.getPayments()).hasSize(2);
        assertThat(shifts.current(admin).orElseThrow().expectedCash()).isEqualByComparingTo("50");

        assertThatThrownBy(() -> refunds.refund(receipt.getSaleId(), new RefundRequestDTO(List.of(line(p, 1)), "x"), admin))
                .hasMessageContaining("Choose how");
        refunds.voidSale(receipt.getSaleId(), "Mistake", admin);
        assertThat(shifts.current(admin).orElseThrow().expectedCash()).isEqualByComparingTo("10");
    }

    @Test
    void split_partsMustLeaveSomething_andNotRepeat() {
        Long p = product(5, "100");
        for (PaymentPartDTO bad : List.of(new PaymentPartDTO(PaymentMethod.CARD, new BigDecimal("100"), null),
                new PaymentPartDTO(PaymentMethod.CASH, BigDecimal.ONE, null), new PaymentPartDTO(PaymentMethod.CREDIT, BigDecimal.ONE, null))) {
            SaleDTO dto = cash("100", line(p, 1));
            dto.setOtherPayments(List.of(bad));
            assertThatThrownBy(() -> sales.sell(dto, cashier)).isInstanceOf(RuntimeException.class);
        }
        assertThat(total(p)).isEqualTo(5);
    }

    // --- exchange

    @Test
    void exchange_takesTheDifference_orGivesItBackInCash() {
        Long cheap = product(5, "40");
        Long dear = product(5, "100");
        shifts.open(new OpenShiftDTO(BigDecimal.ZERO), admin);
        Long first = sales.sell(cash("40", line(cheap, 1)), admin).getSaleId();
        assertThat(refunds.quote(first, List.of(line(cheap, 1)), admin)).isEqualByComparingTo("40");

        SaleResponseDTO up = refunds.exchange(first, new ExchangeRequestDTO(new RefundRequestDTO(List.of(line(cheap, 1)), "Upgrade"),
                cash("60", line(dear, 1))), admin);
        assertThat(up.getTotalAmount()).isEqualByComparingTo("100");
        assertThat(up.getChangeAmount()).isEqualByComparingTo("0");
        assertThat(shifts.current(admin).orElseThrow().expectedCash()).isEqualByComparingTo("100");

        refunds.exchange(up.getSaleId(), new ExchangeRequestDTO(new RefundRequestDTO(List.of(line(dear, 1)), "Too big"),
                cash("0", line(cheap, 1))), admin);
        assertThat(shifts.current(admin).orElseThrow().expectedCash()).isEqualByComparingTo("40");
        assertThat(total(cheap)).isEqualTo(4);
        assertThat(total(dear)).isEqualTo(5);
    }

    // --- discounts, promotions, points

    @Test
    void lineDiscounts_countTowardsTheCashierLimit() {
        Long p = product(5, "100");
        ProductSoldDTO l = line(p, 1);
        l.setDiscountAmount(new BigDecimal("15"));
        SaleResponseDTO ok = sales.sell(cash("85", l), cashier);
        assertThat(ok.getTotalAmount()).isEqualByComparingTo("85");
        assertThat(ok.getItems().get(0).getUnitPrice()).isEqualByComparingTo("100");
        SaleDTO more = cash("85", l);
        more.setDiscountAmount(new BigDecimal("5.01"));
        assertThatThrownBy(() -> sales.sell(more, cashier)).hasMessageContaining("needs an admin");
    }

    @Test
    void thePromotion_appliesByItself_andNotToTheLimit() {
        Long p = product(5, "100");
        promotions.save(null, new PromotionDTO(null, "New year", new BigDecimal("50"), null, null, p, null, LocalDate.now(), LocalDate.now(), true));
        assertThat(views.forStaff(ProductListDTO.from(products.findById(p).map(x -> productService.getById(p)).orElseThrow()), cashier).promoPrice())
                .isEqualByComparingTo("50");
        SaleResponseDTO receipt = sales.sell(cash("50", line(p, 1)), cashier);
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("50");
        assertThat(receipt.getItems().get(0).getPromotionName()).isEqualTo("New year");
    }

    @Test
    void points_areEarned_spent_andPutRightByARefund() {
        points("1");
        Long p = product(10, "100");
        Long c = customers.create(new CustomerRequestDTO("Dara", null)).id();
        SaleDTO first = cash("200", line(p, 2));
        first.setCustomerId(c);
        Long firstSale = sales.sell(first, cashier).getSaleId();
        assertThat(customers.get(c).points()).isEqualTo(200);

        SaleDTO second = cash("90", line(p, 1));
        second.setCustomerId(c);
        second.setRedeemPoints(100);
        SaleResponseDTO receipt = sales.sell(second, cashier);
        assertThat(receipt.getTotalAmount()).isEqualByComparingTo("90");
        assertThat(customers.get(c).points()).isEqualTo(190);
        refunds.refund(receipt.getSaleId(), new RefundRequestDTO(List.of(line(p, 1)), "x"), admin);
        assertThat(customers.get(c).points()).isEqualTo(200);
        refunds.refund(firstSale, new RefundRequestDTO(List.of(line(p, 1)), "x"), admin);
        assertThat(customers.get(c).points()).isEqualTo(100);

        second.setRedeemPoints(101);
        assertThatThrownBy(() -> sales.sell(second, cashier)).hasMessageContaining("has 100 points");
    }

    // --- offline

    @Test
    void anOfflineSale_sentTwice_isSoldOnce_inTheShift() {
        Long p = product(5, "10");
        shifts.open(new OpenShiftDTO(BigDecimal.ZERO), cashier);
        SaleDTO dto = cash("10", line(p, 1));
        dto.setClientId("till-" + System.nanoTime());
        dto.setOffline(true);
        dto.setSaleDate(LocalDateTime.now().plusSeconds(1));
        Long id = sales.sell(dto, cashier).getSaleId();
        assertThat(sales.sell(dto, cashier).getSaleId()).isEqualTo(id);
        assertThat(total(p)).isEqualTo(4);
        assertThat(shifts.current(cashier).orElseThrow().expectedCash()).isEqualByComparingTo("10");

        SaleDTO old = cash("10", line(p, 1));
        old.setOffline(true);
        old.setSaleDate(LocalDateTime.now().minusDays(8));
        assertThatThrownBy(() -> sales.sell(old, cashier)).hasMessageContaining("Only an admin");
        SaleDTO changed = cash("10", line(p, 1));
        changed.setExpectedTotal(new BigDecimal("9"));
        assertThatThrownBy(() -> sales.sell(changed, cashier)).hasMessageContaining("Prices have changed");
    }

    // --- branches

    @Test
    void eachBranchSellsItsOwnStock_andTransfersMoveIt() {
        Long p = product(10, "10");
        Long mainId = branches.list().get(0).id();
        Long otherId = branches.save(null, new BranchDTO(null, "Branch " + System.nanoTime(), null, null, false, true)).id();
        AppUser there = user(Role.CASHIER, branchRepository.findById(otherId).orElseThrow());
        assertThatThrownBy(() -> sales.sell(cash("10", line(p, 1)), there)).hasMessageContaining("available 0");

        branches.transfer(new TransferDTO(mainId, otherId, List.of(line(p, 3)), null), admin);
        assertThat(total(p)).isEqualTo(10);
        sales.sell(cash("20", line(p, 2)), there);
        assertThat(branches.unitsOf(p)).filteredOn(b -> b.branchId().equals(otherId)).extracting(BranchUnitsDTO::units).containsExactly(1);
        assertThat(branches.unitsOf(p)).filteredOn(b -> b.branchId().equals(mainId)).extracting(BranchUnitsDTO::units).containsExactly(7);
        assertThatThrownBy(() -> sales.sell(cash("80", line(p, 8)), cashier)).hasMessageContaining("available 7");
        assertThatThrownBy(() -> branches.transfer(new TransferDTO(otherId, mainId, List.of(line(p, 2)), null), admin)).hasMessageContaining("only 1");
        assertThatThrownBy(() -> branches.save(otherId, new BranchDTO(null, "Closing", null, null, false, false))).hasMessageContaining("Move the stock");
    }

    @Test
    void aStockCount_correctsOnlyWhatDiffers() {
        Long a = product(5, "10");
        Long b = product(5, "10");
        var result = branches.count(new StockCountDTO(List.of(new StockCountDTO.Line(a, 5, null), new StockCountDTO.Line(b, 3, null)), null), admin);
        assertThat(result).extracting(StockCountResultDTO::difference).containsExactly(0, -2);
        assertThat(total(b)).isEqualTo(3);
    }

    // --- purchases, held sales, expenses

    @Test
    void aPurchaseOrder_isReceivedInParts() {
        Long p = product(0, "100");
        Long supplier = purchases.saveSupplier(null, new SupplierDTO(null, "S" + System.nanoTime(), null, null, null)).id();
        PurchaseOrderDTO order = purchases.create(new NewPurchaseOrderDTO(supplier, null,
                List.of(new NewPurchaseOrderDTO.Line(p, 5, new BigDecimal("60")))), admin);
        Long item = order.items().get(0).id();
        assertThat(purchases.receive(order.id(), new ReceivePurchaseDTO(List.of(new ReceivePurchaseDTO.Line(item, 2, null))), admin).status())
                .isEqualTo(PurchaseStatus.PARTLY_RECEIVED);
        assertThatThrownBy(() -> purchases.receive(order.id(), new ReceivePurchaseDTO(List.of(new ReceivePurchaseDTO.Line(item, 4, null))), admin))
                .hasMessageContaining("Only 3");
        assertThat(purchases.receive(order.id(), new ReceivePurchaseDTO(List.of(new ReceivePurchaseDTO.Line(item, 3, null))), admin).status())
                .isEqualTo(PurchaseStatus.RECEIVED);
        assertThat(total(p)).isEqualTo(5);
    }

    @Test
    void aHeldSale_canBeContinuedOnce() {
        Long id = held.hold(new HoldSaleDTO("Dara", "{\"lines\":[]}", 1, BigDecimal.TEN), cashier).id();
        assertThat(held.list(admin)).extracting(HeldSaleDTO::id).contains(id);
        assertThat(held.resume(id, admin).cart()).contains("lines");
        assertThatThrownBy(() -> held.resume(id, cashier)).hasMessageContaining("already continued");
    }

    @Test
    void anExpense_fromTheDrawer_lowersCashAndNetProfit() {
        shifts.open(new OpenShiftDTO(new BigDecimal("100")), admin);
        BigDecimal before = reports.summary(DateRange.of(null, null)).expenses();
        expenses.add(new ExpenseDTO(null, LocalDate.now(), "Water", new BigDecimal("30"), null, true, null, null), admin);
        assertThat(shifts.current(admin).orElseThrow().expectedCash()).isEqualByComparingTo("70");
        var report = reports.summary(DateRange.of(null, null));
        assertThat(report.expenses().subtract(before)).isEqualByComparingTo("30");
        assertThat(report.netProfit()).isEqualByComparingTo(report.grossProfit().subtract(report.expenses()));
    }
}
