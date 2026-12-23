package com.samang.pos.pos_system.controller;

import com.jayway.jsonpath.JsonPath;
import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Shopper accounts on the public shop, through the real security filters. */
@SpringBootTest
@ActiveProfiles("dev")
public class ShopAccountSecurityTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:shop_account_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private WebApplicationContext context;
    @Autowired private ProductService productService;
    @Autowired private AppUserRepository userRepository;
    private MockMvc mvc;
    private ProductListDTO product;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = String.valueOf(System.nanoTime());
        product = productService.create(new NewProductDTO(null, null, "Brand" + suffix, "Phone", null, "Black" + suffix,
                new BigDecimal("100"), 20, null, null, null, null), userRepository.findByUsernameIgnoreCase("admin").orElseThrow());
    }

    private static String uniquePhone() {
        return "09" + String.valueOf(System.nanoTime()).substring(5, 12);
    }

    private String register(String name, String phone, String password) throws Exception {
        String body = mvc.perform(post("/shop/account/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"phone\":\"%s\",\"password\":\"%s\"}".formatted(name, phone, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.account.name").value(name))
                .andExpect(jsonPath("$.account.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private String order(String token, String phone) throws Exception {
        var req = post("/shop/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Dara\",\"phone\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":1}]}"
                        .formatted(phone, product.id()));
        if (token != null) req = req.header("Authorization", token);
        String body = mvc.perform(req).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.code");
    }

    @Test
    void register_thenSignIn_andSeeOwnDetails() throws Exception {
        String phone = uniquePhone();
        String token = register("Dara", phone.substring(0, 3) + " " + phone.substring(3), "secret-pass");

        mvc.perform(get("/shop/account/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dara"))
                .andExpect(jsonPath("$.phone").value(phone));

        mvc.perform(post("/shop/account/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\",\"password\":\"secret-pass\"}".formatted(phone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void register_rejectsTakenPhone_shortPassword_andWrongPasswordLogin() throws Exception {
        String phone = uniquePhone();
        register("Dara", phone, "secret-pass");

        mvc.perform(post("/shop/account/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other\",\"phone\":\"%s\",\"password\":\"another-pass\"}".formatted(phone)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already has an account")));
        mvc.perform(post("/shop/account/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Short\",\"phone\":\"%s\",\"password\":\"abc\"}".formatted(uniquePhone())))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/shop/account/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\",\"password\":\"wrong-pass\"}".formatted(phone)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Wrong phone number or password"));
    }

    @Test
    void myOrders_listsOnlyOrdersPlacedWhileSignedIn() throws Exception {
        String phone = uniquePhone();
        String token = register("Dara", phone, "secret-pass");
        String mine = order(token, phone);
        String anonymous = order(null, phone); // same phone, no sign-in: not shown

        mvc.perform(get("/shop/account/orders").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value(mine))
                .andExpect(jsonPath("$[0].items[0].imagePath").hasJsonPath());
        org.assertj.core.api.Assertions.assertThat(anonymous).isNotEqualTo(mine);
    }

    @Test
    void shopperToken_cannotReachStaffData() throws Exception {
        String token = register("Dara", uniquePhone(), "secret-pass");

        for (String path : new String[]{"/products", "/sales", "/customers", "/orders", "/auth/me", "/reports/summary"}) {
            mvc.perform(get(path).header("Authorization", token)).andExpect(status().isForbidden());
        }
        mvc.perform(post("/sales").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productSold\":[{\"productId\":%d,\"numberOfUnit\":1}],\"paymentMethod\":\"CASH\",\"amountPaid\":100}"
                                .formatted(product.id())))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffToken_isNotAShopperAccount() throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin12345\"}"))
                .andReturn().getResponse().getContentAsString();
        String staff = "Bearer " + JsonPath.read(body, "$.token");

        mvc.perform(get("/shop/account/me").header("Authorization", staff)).andExpect(status().isForbidden());
        mvc.perform(get("/shop/account/orders")).andExpect(status().isUnauthorized());
        // Staff still reach their own screens.
        mvc.perform(get("/products").header("Authorization", staff)).andExpect(status().isOk());
    }

    @Test
    void settings_renameAndChangePassword() throws Exception {
        String phone = uniquePhone();
        String token = register("Dara", phone, "secret-pass");

        mvc.perform(put("/shop/account/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  Dara   Sok \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dara Sok"));

        mvc.perform(put("/shop/account/me/password").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"brand-new-pass\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Your current password is wrong"));
        mvc.perform(put("/shop/account/me/password").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"secret-pass\",\"newPassword\":\"brand-new-pass\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/shop/account/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\",\"password\":\"secret-pass\"}".formatted(phone)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/shop/account/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\",\"password\":\"brand-new-pass\"}".formatted(phone)))
                .andExpect(status().isOk());
        // Settings need a shopper token.
        mvc.perform(put("/shop/account/me").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\"}"))
                .andExpect(status().isUnauthorized());
    }
}
