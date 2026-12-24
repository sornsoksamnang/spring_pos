package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.serviceImpl.ProductViews;
import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.dto.shop.ShopFilter;
import com.samang.pos.pos_system.dto.shop.ShopInfoDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.dto.shop.ShopProductDTO;
import com.samang.pos.pos_system.entity.StoreSettings;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.KhqrService;
import com.samang.pos.pos_system.service.OrderService;
import com.samang.pos.pos_system.service.ProductService;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.util.Pagination;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** The public shop: no sign-in (see SecurityConfig). Shows only what a shopper should see. */
@RestController
@RequiredArgsConstructor
@RequestMapping("shop")
public class ShopController {
    private final ProductService productService;
    private final SettingsService settingsService;
    private final OrderService orderService;
    private final ProductRepository productRepository;
    private final KhqrService khqrService;
    private final ProductViews views;

    @GetMapping("info")
    public ResponseEntity<ShopInfoDTO> info() {
        StoreSettings s = settingsService.current();
        return ResponseEntity.ok(new ShopInfoDTO(s.getStoreName(), s.getAddress(), s.getPhone(), s.getTaxRate(), s.getExchangeRate(),
                khqrService.enabled()));
    }

    @GetMapping("brands")
    public ResponseEntity<List<Map<String, Object>>> brands() {
        return ResponseEntity.ok(productRepository.brandsOnSale().stream()
                .map(row -> Map.of("id", row[0], "name", row[1]))
                .toList());
    }

    @GetMapping("colors")
    public ResponseEntity<List<Map<String, Object>>> colors() {
        return ResponseEntity.ok(productRepository.colorsOnSale().stream()
                .map(row -> Map.of("id", row[0], "name", row[1]))
                .toList());
    }

    /** All filters are optional; see {@link ShopFilter}. */
    @GetMapping("products")
    public ResponseEntity<PageDTO> products(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "brand", required = false) String brand,
            @RequestParam(name = "color", required = false) String color,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "inStock", defaultValue = "false") boolean inStock,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
            @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "24") int limit) {
        ShopFilter filter = new ShopFilter(q, brand, color, minPrice, maxPrice, inStock, sort);
        return ResponseEntity.ok(new PageDTO(views.forShop(productService
                .searchForShop(filter, Pagination.getPageable(page, Math.min(limit, 48))))
                .map(ShopProductDTO::from)));
    }

    @GetMapping("products/{productId}/variants")
    public ResponseEntity<List<ShopProductDTO>> variants(@PathVariable("productId") Long productId) {
        return ResponseEntity.ok(views.forShop(productService.shopVariants(productId)).stream().map(ShopProductDTO::from).toList());
    }

    @GetMapping("products/{productId}")
    public ResponseEntity<ShopProductDTO> product(@PathVariable("productId") Long productId) {
        ProductListDTO product = ProductListDTO.from(productService.getById(productId));
        if (product.salePrice() == null || !product.active()) {
            throw new ResponeNotFoundException("Product", productId);
        }
        return ResponseEntity.ok(ShopProductDTO.from(views.forShop(List.of(product)).get(0)));
    }

    @PostMapping("orders")
    public ResponseEntity<ShopOrderDTO> placeOrder(@Valid @RequestBody ShopOrderRequestDTO request, Authentication auth) {
        // A signed-in shopper's order also goes on their account; everyone else orders as a guest.
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.place(request, ShopAccountController.shopperId(auth)));
    }

    @GetMapping("orders/{code}")
    public ResponseEntity<ShopOrderDTO> track(@PathVariable("code") String code) {
        return ResponseEntity.ok(orderService.track(code));
    }

    /** Pay in advance: the KHQR for the order's total, the same one again while it can still be paid. */
    @PostMapping("orders/{code}/khqr")
    public ResponseEntity<KhqrDTO> payByKhqr(@PathVariable("code") String code) {
        return ResponseEntity.ok(khqrService.forOrder(code));
    }

    /**
     * Poll this every few seconds while the QR is on screen; Bakong itself is asked at most once per
     * pos.bakong.check-every. 204 when no QR has been made for the order yet.
     */
    @GetMapping("orders/{code}/khqr")
    public ResponseEntity<KhqrDTO> khqrStatus(@PathVariable("code") String code) {
        return khqrService.orderPayment(code).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
