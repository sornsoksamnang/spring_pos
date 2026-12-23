package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("dev")
public class ModelIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:model_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private ModelService modelService;
    @Autowired private ProductService productService;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ProductRepository productRepository;

    private Brand brand;

    @BeforeEach
    void setUp() {
        Brand b = new Brand();
        b.setName("Honor" + System.nanoTime() % 100000);
        brand = brandRepository.save(b);
    }

    @Test
    void create_tidiesTheName_andRefusesADuplicateInTheSameBrand() {
        Model model = modelService.create(brand.getId(), "  Magic   7  Pro ");

        assertThat(model.getName()).isEqualTo("Magic 7 Pro");
        assertThat(model.getBrand().getId()).isEqualTo(brand.getId());
        assertThatThrownBy(() -> modelService.create(brand.getId(), "magic 7 pro"))
                .hasMessageContaining("already has a model called Magic 7 Pro");
        assertThatThrownBy(() -> modelService.create(brand.getId(), "   ")).hasMessageContaining("required");
        assertThatThrownBy(() -> modelService.create(999_999L, "X")).hasMessageContaining("Brand");
    }

    @Test
    void rename_renamesItsProductsToo() {
        Model model = modelService.create(brand.getId(), "X9c");
        ProductListDTO product = productService.create(new NewProductDTO(model.getId(), null, null, null, null,
                "Titanium Black" + System.nanoTime(), null, null, null, null, null, null), null);

        modelService.rename(model.getId(), "X9c Smart");

        assertThat(productRepository.findById(product.id()).orElseThrow().getName()).startsWith("X9c Smart Titanium Black");
        Model other = modelService.create(brand.getId(), "X8");
        assertThatThrownBy(() -> modelService.rename(other.getId(), "x9c smart"))
                .hasMessageContaining("already has a model called X9c Smart");
    }

    @Test
    void rename_keepsProductNamesThatWereTypedByHand() {
        Model model = modelService.create(brand.getId(), "Y7");
        ProductListDTO product = productService.create(new NewProductDTO(model.getId(), null, null, null, null,
                "Ocean" + System.nanoTime(), null, null, null, null, null, "Special Edition " + System.nanoTime()), null);

        modelService.rename(model.getId(), "Y7 Pro");

        assertThat(productRepository.findById(product.id()).orElseThrow().getName()).startsWith("Special Edition");
    }
}
