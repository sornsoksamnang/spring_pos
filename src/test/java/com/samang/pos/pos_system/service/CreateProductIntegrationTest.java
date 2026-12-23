package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.repository.AppUserRepository;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("dev")
public class CreateProductIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:create_product_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private ProductService productService;
    @Autowired private ProductRepository productRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private ColorRepository colorRepository;
    @Autowired private AppUserRepository userRepository;

    private AppUser admin;

    @BeforeEach
    void setUp() {
        AppUser user = new AppUser();
        user.setUsername("admin" + System.nanoTime());
        user.setPasswordHash("{noop}x");
        user.setRole(Role.ADMIN);
        admin = userRepository.save(user);
    }

    private static NewProductDTO byNames(String brand, String model, String color, String price, Integer stock,
                                         String cost, String barcode) {
        return new NewProductDTO(null, null, brand, model, null, color, price == null ? null : new BigDecimal(price),
                stock, cost == null ? null : new BigDecimal(cost), barcode, null, null);
    }

    @Test
    void create_makesBrandModelColour_setsPrice_andRecordsOpeningStock() {
        String suffix = String.valueOf(System.nanoTime());
        ProductListDTO created = productService.create(
                byNames("Xiaomi" + suffix, "Redmi Note 14", "Midnight Black", "189.00", 6, "150.00", "69" + suffix), admin);

        assertThat(created.name()).isEqualTo("Redmi Note 14 Midnight Black");
        assertThat(created.brandName()).isEqualTo("Xiaomi" + suffix);
        assertThat(created.salePrice()).isEqualByComparingTo("189.00");
        assertThat(created.barcode()).isEqualTo("69" + suffix);
        assertThat(productRepository.findById(created.id()).orElseThrow().getAvailableUnit()).isEqualTo(6);
        assertThat(productService.movements(created.id(), PageRequest.of(0, 10)).getContent())
                .singleElement()
                .satisfies(m -> assertThat(m.quantity()).isEqualTo(6));
    }

    @Test
    void create_reusesExistingNames_ignoringCase() {
        String suffix = String.valueOf(System.nanoTime());
        ProductListDTO first = productService.create(byNames("Oppo" + suffix, "Reno 12", "Silver" + suffix, null, null, null, null), admin);
        long brands = brandRepository.count();
        long colors = colorRepository.count();

        ProductListDTO second = productService.create(
                byNames("OPPO" + suffix, "reno 12", "Gold" + suffix, "299", null, null, null), admin);

        assertThat(brandRepository.count()).isEqualTo(brands);
        assertThat(colorRepository.count()).isEqualTo(colors + 1);
        assertThat(second.modelName()).isEqualTo(first.modelName());
        assertThat(second.name()).isEqualTo("Reno 12 Gold" + suffix);
    }

    @Test
    void create_rejectsDuplicatesAndMissingParts() {
        String suffix = String.valueOf(System.nanoTime());
        productService.create(byNames("Vivo" + suffix, "V40", "Blue" + suffix, null, null, null, null), admin);

        assertThatThrownBy(() -> productService.create(byNames("vivo" + suffix, "v40", "blue" + suffix, null, null, null, null), admin))
                .hasMessageContaining("already in your products");
        assertThatThrownBy(() -> productService.create(byNames(null, "V40", "Red", null, null, null, null), admin))
                .hasMessageContaining("brand");
        assertThatThrownBy(() -> productService.create(byNames("Vivo", "V41", null, null, null, null, null), admin))
                .hasMessageContaining("colour");
        assertThatThrownBy(() -> productService.create(byNames("Vivo", "V42", "Red", null, null, "10", null), admin))
                .hasMessageContaining("opening stock");
    }

    @Test
    void create_usesTheGivenName_whenOneIsTyped() {
        String suffix = String.valueOf(System.nanoTime());
        ProductListDTO created = productService.create(new NewProductDTO(null, null, "Apple" + suffix, "iPhone 16",
                null, "Pink" + suffix, new BigDecimal("899"), null, null, null, null, "  iPhone 16   128GB Pink  "), admin);

        assertThat(created.name()).isEqualTo("iPhone 16 128GB Pink");
        assertThat(created.modelName()).isEqualTo("iPhone 16");

        assertThatThrownBy(() -> productService.create(new NewProductDTO(null, null, "Apple" + suffix, "iPhone 16 Pro",
                null, "Gold" + suffix, null, null, null, null, null, "iphone 16 128gb pink"), admin))
                .hasMessageContaining("already in your products");
    }
}
