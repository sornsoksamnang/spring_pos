package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.OnlineOrder;
import com.samang.pos.pos_system.entity.OrderStatus;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.OnlineOrderRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Discount limit, sign-in limit, discontinued products, drawer cash and refunds of cancelled orders, over HTTP. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:store_controls;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
class StoreControlsTest {
    @Autowired private WebApplicationContext context;
    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private BrandRepository brands;
    @Autowired private ModelRepository models;
    @Autowired private ColorRepository colors;
    @Autowired private ProductRepository products;
    @Autowired private OnlineOrderRepository orders;
    private MockMvc mvc;
    private String cashierName;
    private String cashier;
    private String admin;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        cashierName = "c" + System.nanoTime();
        AppUser user = new AppUser();
        user.setUsername(cashierName);
        user.setPasswordHash(encoder.encode("cashier-pass"));
        user.setRole(Role.CASHIER);
        users.save(user);
        cashier = login(cashierName, "cashier-pass");
        admin = login("admin", "admin12345");
    }

    private String login(String name, String password) throws Exception {
        String body = send(null, "/auth/login", creds(name, password)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private static String creds(String name, String password) {
        return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(name, password);
    }

    private ResultActions send(String token, String path, String json) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(token == null ? request : request.header("Authorization", token));
    }

    private Long product() {
        String n = String.valueOf(System.nanoTime());
        Brand brand = new Brand();
        brand.setName("B" + n);
        Model model = new Model();
        model.setName("M" + n);
        model.setBrand(brands.save(brand));
        Color color = new Color();
        color.setName("C" + n);
        Product p = new Product();
        p.setModel(models.save(model));
        p.setColor(colors.save(color));
        p.setName("P" + n);
        p.setAvailableUnit(10);
        p.setSalePrice(new BigDecimal("100"));
        return products.save(p).getId();
    }

    private static String sale(Long product, String extra) {
        return "{\"productSold\":[{\"productId\":%d,\"numberOfUnit\":1}],\"amountPaid\":100%s}".formatted(product, extra);
    }

    @Test
    void aCashiersBigDiscount_needsAnAdmin() throws Exception {
        Long p = product();
        send(cashier, "/sales", sale(p, ",\"discountPercent\":20")).andExpect(status().isCreated());
        String big = ",\"discountAmount\":20.01";
        send(cashier, "/sales", sale(p, big)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("needs an admin")));
        send(cashier, "/sales", sale(p, big + ",\"discountApproval\":" + creds("admin", "nope"))).andExpect(status().isForbidden());
        send(cashier, "/sales", sale(p, big + ",\"discountApproval\":" + creds(cashierName, "cashier-pass"))).andExpect(status().isForbidden());
        send(cashier, "/sales", sale(p, big + ",\"discountApproval\":" + creds("admin", "admin12345")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.discountApprovedBy").isNotEmpty());
        send(admin, "/sales", sale(p, ",\"discountPercent\":90")).andExpect(status().isCreated());
    }

    @Test
    void theSixthWrongPassword_isTooMany_evenIfRight() throws Exception {
        for (int i = 0; i < 5; i++) send(null, "/auth/login", creds(cashierName, "wrong")).andExpect(status().isUnauthorized());
        send(null, "/auth/login", creds(cashierName, "cashier-pass")).andExpect(status().isTooManyRequests());
    }

    @Test
    void aDiscontinuedProduct_isHiddenAndNotSold() throws Exception {
        Long p = product();
        String name = products.findById(p).orElseThrow().getName();
        String off = "{\"active\":false}";
        mvc.perform(put("/products/" + p + "/active").header("Authorization", cashier).contentType(MediaType.APPLICATION_JSON).content(off))
                .andExpect(status().isForbidden());
        mvc.perform(put("/products/" + p + "/active").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(off))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        send(cashier, "/sales", sale(p, "")).andExpect(status().isBadRequest());
        mvc.perform(get("/shop/products/" + p)).andExpect(status().isNotFound());
        mvc.perform(get("/products").param("q", name).header("Authorization", cashier)).andExpect(jsonPath("$.list.length()").value(0));
        mvc.perform(get("/products").param("q", name).param("discontinued", "true").header("Authorization", admin))
                .andExpect(jsonPath("$.list.length()").value(1));
    }

    @Test
    void aCashier_movesDrawerCash_andClosesTheirOwnShift() throws Exception {
        send(cashier, "/shifts/current/cash", "{\"type\":\"IN\",\"amount\":5,\"reason\":\"x\"}").andExpect(status().isBadRequest());
        String shift = send(cashier, "/shifts", "{\"openingCash\":50}").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(shift, "$.id");
        send(cashier, "/shifts/current/cash", "{\"type\":\"IN\",\"amount\":10,\"reason\":\"Change\"}").andExpect(status().isOk());
        send(cashier, "/shifts/current/cash", "{\"type\":\"OUT\",\"amount\":60.01,\"reason\":\"Too much\"}").andExpect(status().isBadRequest());
        send(cashier, "/shifts/current/cash", "{\"type\":\"OUT\",\"amount\":25.50,\"reason\":\"Water\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.expectedCash").value(34.5));
        mvc.perform(get("/shifts/" + id + "/cash").header("Authorization", cashier)).andExpect(jsonPath("$.length()").value(2));
        send(cashier, "/shifts/" + id + "/close", "{\"countedUsd\":34.5}").andExpect(status().isForbidden());
        send(cashier, "/shifts/current/close", "{\"countedUsd\":34.5}").andExpect(status().isOk())
                .andExpect(jsonPath("$.difference").value(0.0));
    }

    @Test
    void aCancelledPaidOrder_isRefundedOnce_byAnAdmin() throws Exception {
        OnlineOrder o = new OnlineOrder();
        o.setCode("R" + System.nanoTime() % 10_000_000);
        o.setCustomerName("Dara");
        o.setPhone("012345678");
        o.setPaidAt(LocalDateTime.now());
        o.setPaidAmount(new BigDecimal("30"));
        o = orders.save(o);
        String url = "/orders/" + o.getId() + "/refund";
        String transfer = "{\"method\":\"TRANSFER\",\"note\":\"ABA 991\"}";
        send(admin, url, transfer).andExpect(status().isBadRequest());
        o.setStatus(OrderStatus.CANCELLED);
        orders.save(o);
        send(cashier, url, transfer).andExpect(status().isForbidden());
        send(admin, url, transfer).andExpect(status().isOk()).andExpect(jsonPath("$.refundedAt").isNotEmpty())
                .andExpect(jsonPath("$.refundNote").value("ABA 991"));
        send(admin, url, transfer).andExpect(status().isBadRequest());
    }
}
