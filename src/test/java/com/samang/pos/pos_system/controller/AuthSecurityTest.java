package com.samang.pos.pos_system.controller;

import com.jayway.jsonpath.JsonPath;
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

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Goes through the real security filters. The dev profile creates admin / admin12345. */
@SpringBootTest
@ActiveProfiles("dev")
public class AuthSecurityTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:auth_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired
    private WebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private String createCashier(String adminToken, String username) throws Exception {
        mvc.perform(post("/users").header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"cashier-pass\",\"fullName\":\"Cash Ier\",\"role\":\"CASHIER\"}"
                                .formatted(username)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CASHIER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        return login(username, "cashier-pass");
    }

    @Test
    void login_withRightPassword_returnsTokenAndUser() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void login_withWrongPassword_is401() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void login_unknownUser_is401() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobody\",\"password\":\"whatever1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please log in"));
        mvc.perform(post("/sales").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void badToken_is401() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_returnsSignedInUser() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", login("admin", "admin12345")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));
    }

    @Test
    void cashier_canSellButNotManage() throws Exception {
        String cashier = createCashier(login("admin", "admin12345"), "cashier_a");

        // allowed: reaches validation (400), not blocked (403)
        mvc.perform(post("/sales").header("Authorization", cashier).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        // admin-only
        mvc.perform(get("/users").header("Authorization", cashier)).andExpect(status().isForbidden());
        mvc.perform(post("/products/importProducts").header("Authorization", cashier)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/brands").header("Authorization", cashier)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to do this"));
    }

    @Test
    void disabledUser_cannotLogIn() throws Exception {
        String admin = login("admin", "admin12345");
        createCashier(admin, "cashier_b");
        String id = JsonPath.read(mvc.perform(get("/users").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$[?(@.username=='cashier_b')].id").toString()
                .replaceAll("[\\[\\]]", "");

        mvc.perform(put("/users/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"cashier_b\",\"password\":\"cashier-pass\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void lastAdmin_cannotBeDisabled() throws Exception {
        String admin = login("admin", "admin12345");
        String id = JsonPath.read(mvc.perform(get("/auth/me").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$.id").toString();

        mvc.perform(put("/users/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateUsername_is409() throws Exception {
        String admin = login("admin", "admin12345");
        createCashier(admin, "cashier_c");
        mvc.perform(post("/users").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"CASHIER_C\",\"password\":\"another-pass\",\"role\":\"CASHIER\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void changeOwnPassword_requiresCurrentPassword() throws Exception {
        String cashier = createCashier(login("admin", "admin12345"), "cashier_d");

        mvc.perform(put("/auth/me/password").header("Authorization", cashier).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"new-password-1\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/auth/me/password").header("Authorization", cashier).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"cashier-pass\",\"newPassword\":\"new-password-1\"}"))
                .andExpect(status().isNoContent());
        login("cashier_d", "new-password-1");
    }

    @Test
    void unreadableRequest_is400_withAMessageStaffCanRead() throws Exception {
        String admin = login("admin", "admin12345");

        mvc.perform(post("/sales").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"SHELLS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request couldn't be read. Check the values and try again."));
        mvc.perform(get("/sales/abc").header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("[abc] is not a valid saleId"));
    }
}
