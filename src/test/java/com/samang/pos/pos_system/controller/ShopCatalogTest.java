package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The public shop's filters, sorting, colours and model variants. Each test uses its own brand to stay apart. */
@SpringBootTest
@ActiveProfiles("dev")
public class ShopCatalogTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:shop_catalog_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private WebApplicationContext context;
    @Autowired private ProductService productService;
    @Autowired private AppUserRepository userRepository;
    private MockMvc mvc;
    private String brand;
    private ProductListDTO cheapBlack, dearBlack, midBlue, soldOutBlue;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = String.valueOf(System.nanoTime());
        brand = "Nova" + suffix;
        cheapBlack = create("A1", "Black" + suffix, "100", 5);
        dearBlack = create("A9", "Black" + suffix, "900", 5);
        midBlue = create("A1", "Blue" + suffix, "500", 5);
        soldOutBlue = create("A5", "Blue" + suffix, "300", 0);
        create("Hidden", "Red" + suffix, null, 5); // no price: never in the shop
    }

    private ProductListDTO create(String model, String color, String price, int stock) {
        return productService.create(new NewProductDTO(null, null, brand, model, null, color,
                price == null ? null : new BigDecimal(price), stock, null, null, null, null),
                userRepository.findByUsernameIgnoreCase("admin").orElseThrow());
    }

    @Test
    void filters_byBrandColourPriceAndStock() throws Exception {
        mvc.perform(get("/shop/products").param("brand", brand.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.list[*].id").value(containsInAnyOrder(
                        cheapBlack.id().intValue(), dearBlack.id().intValue(), midBlue.id().intValue(), soldOutBlue.id().intValue())));
        mvc.perform(get("/shop/products").param("brand", brand).param("color", midBlue.colorName()))
                .andExpect(jsonPath("$.list[*].id").value(containsInAnyOrder(midBlue.id().intValue(), soldOutBlue.id().intValue())));
        mvc.perform(get("/shop/products").param("brand", brand).param("minPrice", "200").param("maxPrice", "600"))
                .andExpect(jsonPath("$.list[*].id").value(containsInAnyOrder(midBlue.id().intValue(), soldOutBlue.id().intValue())));
        mvc.perform(get("/shop/products").param("brand", brand).param("inStock", "true"))
                .andExpect(jsonPath("$.list[*].inStock").value(everyItem(org.hamcrest.Matchers.is(true))))
                .andExpect(jsonPath("$.list[*].id").value(not(hasItem(soldOutBlue.id().intValue()))));
    }

    @Test
    void sorts_byPriceBothWays() throws Exception {
        mvc.perform(get("/shop/products").param("brand", brand).param("sort", "price_asc"))
                .andExpect(jsonPath("$.list[*].price").value(contains(100.0, 300.0, 500.0, 900.0)));
        mvc.perform(get("/shop/products").param("brand", brand).param("sort", "price_desc"))
                .andExpect(jsonPath("$.list[*].price").value(contains(900.0, 500.0, 300.0, 100.0)));
        mvc.perform(get("/shop/products").param("brand", brand).param("sort", "newest"))
                .andExpect(jsonPath("$.list[0].id").value(soldOutBlue.id().intValue()));
    }

    @Test
    void colours_listOnlyColoursOnSale() throws Exception {
        mvc.perform(get("/shop/colors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(hasItem(cheapBlack.colorName())))
                .andExpect(jsonPath("$[*].name").value(not(hasItem("Red" + brand.substring(4)))));
    }

    @Test
    void variants_areTheOtherPricedColoursOfTheSameModel() throws Exception {
        mvc.perform(get("/shop/products/{id}/variants", cheapBlack.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(containsInAnyOrder(cheapBlack.id().intValue(), midBlue.id().intValue())));
    }
}
