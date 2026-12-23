package com.samang.pos.pos_system.service;

import com.jayway.jsonpath.JsonPath;
import com.samang.pos.pos_system.dto.KhqrDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderDTO;
import com.samang.pos.pos_system.dto.shop.ShopOrderRequestDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.KhqrStatus;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.OrderPayment;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.OnlineOrderRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.serviceImpl.BakongClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Like CEC-Electronic: with the account set but the Bakong token expired, the shop still shows KHQR (the QR is
 * made locally), nothing asks Bakong, staff are told why they can't verify, and the register keeps its plain QR.
 */
@SpringBootTest
@ActiveProfiles("dev")
class KhqrExpiredTokenTest {

    private static String expiredJwt() {
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        long exp = Instant.now().minusSeconds(86_400).getEpochSecond();
        return b64.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + b64.encodeToString(("{\"iat\":1,\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8)) + ".sig";
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:khqr_expired_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        registry.add("pos.bakong.account-id", () -> "samnang_pos@aclb");
        registry.add("pos.bakong.access-token", KhqrExpiredTokenTest::expiredJwt);
        registry.add("pos.bakong.watch-initial-delay", () -> "PT1H");
    }

    @MockitoBean private BakongClient bakong;
    @Autowired private KhqrService khqrService;
    @Autowired private OrderService orderService;
    @Autowired private OnlineOrderRepository orderRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private WebApplicationContext context;

    private Product product() {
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
        product.setAvailableUnit(10);
        product.setSalePrice(new BigDecimal("25.00"));
        return productRepository.save(product);
    }

    @Test
    void theShopStillShowsTheQr_butNothingAsksBakong_andStaffAreToldWhy() throws Exception {
        String phone = "0" + (10_000_000 + System.nanoTime() % 89_999_999);
        ShopOrderDTO placed = orderService.place(new ShopOrderRequestDTO("Dara", phone, null,
                List.of(new ShopOrderRequestDTO.Line(product().getId(), 1)), OrderPayment.KHQR));

        KhqrDTO qr = khqrService.forOrder(placed.code());
        assertThat(qr.qr()).startsWith("000201");
        assertThat(khqrService.orderPayment(placed.code()).orElseThrow().status()).isEqualTo(KhqrStatus.PENDING);
        assertThat(khqrService.checkPendingOrderPayments(5)).isZero();
        Long orderId = orderRepository.findByCode(placed.code()).orElseThrow().getId();
        assertThatThrownBy(() -> khqrService.verifyOrderPayment(orderId)).hasMessageContaining("token has expired");
        verify(bakong, never()).checkByMd5(anyString(), anyBoolean());
        verify(bakong, never()).checkByMd5(anyString());

        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/shop/info")).andExpect(status().isOk()).andExpect(jsonPath("$.khqr").value(true));
        String login = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin12345\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.read(login, "$.token");
        mvc.perform(get("/payments/khqr").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(post("/payments/khqr").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":5}"))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(post("/orders/{id}/verify-payment", orderId).header("Authorization", token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("expired")));
    }
}
