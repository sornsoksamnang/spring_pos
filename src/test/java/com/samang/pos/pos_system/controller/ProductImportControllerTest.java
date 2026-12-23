package com.samang.pos.pos_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("dev")
public class ProductImportControllerTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:import_ctrl_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired
    private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    public void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        // Received stock is recorded against the signed-in user: act as the dev admin the app creates on start.
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("admin", null, "ROLE_ADMIN"));
    }

    @AfterEach
    public void signOut() {
        SecurityContextHolder.clearContext();
    }
    @Autowired
    private BrandRepository brandRepository;
    @Autowired
    private ModelRepository modelRepository;
    @Autowired
    private ColorRepository colorRepository;
    @Autowired
    private ProductRepository productRepository;

    @Test
    public void importProducts_returnsSavedHistoryInResponseBody() throws Exception {
        Brand brand = new Brand();
        brand.setName("Apple");
        brand = brandRepository.save(brand);

        Model model = new Model();
        model.setName("iPhone15");
        model.setBrand(brand);
        model = modelRepository.save(model);

        Color color = new Color();
        color.setName("Black");
        color = colorRepository.save(color);

        Product product = new Product();
        product.setModel(model);
        product.setColor(color);
        product.setName("iPhone15 Black");
        product = productRepository.save(product);

        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(product.getId());
        dto.setImportUnit(10);
        dto.setImportPrice(new BigDecimal("999.99"));

        MvcResult result = mockMvc.perform(post("/products/importProducts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.importUnit").value(10))
                .andExpect(jsonPath("$.pricePerUnit").value(999.99))
                .andExpect(jsonPath("$.dateImport").exists())
                .andExpect(jsonPath("$.product.id").value(product.getId()))
                .andExpect(jsonPath("$.product.availableUnit").value(10))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        System.out.println("RAW RESPONSE BODY: " + body);
        assertThat(body).isNotBlank();
        assertThat(body).isNotEqualTo("{}");
    }
}
