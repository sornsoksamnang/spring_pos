package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductImportHistoryRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("dev")
public class ProductImportIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:import_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired
    private ProductService productService;
    @Autowired
    private BrandRepository brandRepository;
    @Autowired
    private ModelRepository modelRepository;
    @Autowired
    private ColorRepository colorRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private ProductImportHistoryRepository productImportHistoryRepository;

    private Product createProduct() {
        Brand brand = new Brand();
        brand.setName("TestBrand-" + System.nanoTime());
        brand = brandRepository.save(brand);

        Model model = new Model();
        model.setName("TestModel-" + System.nanoTime());
        model.setBrand(brand);
        model = modelRepository.save(model);

        Color color = new Color();
        color.setName("TestColor-" + System.nanoTime());
        color = colorRepository.save(color);

        Product product = new Product();
        product.setModel(model);
        product.setColor(color);
        product.setName(model.getName() + " " + color.getName());
        return productRepository.save(product);
    }

    @Test
    public void importProduct_incrementsAvailableUnitFromNull_andSavesHistory() {
        Product product = createProduct();
        assertThat(product.getAvailableUnit()).isNull();

        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(product.getId());
        dto.setImportUnit(10);
        dto.setImportPrice(new BigDecimal("2.50"));

        productService.importProduct(dto);

        Product reloaded = productRepository.findById(product.getId()).orElseThrow();
        assertThat(reloaded.getAvailableUnit()).isEqualTo(10);

        var historyForProduct = productImportHistoryRepository.findAll().stream()
                .filter(h -> h.getProduct().getId().equals(product.getId()))
                .toList();
        assertThat(historyForProduct).hasSize(1);
        assertThat(historyForProduct.get(0).getPricePerUnit()).isEqualByComparingTo("2.50");
        assertThat(historyForProduct.get(0).getImportUnit()).isEqualTo(10);
    }

    @Test
    public void importProduct_accumulatesOnTopOfExistingStock() {
        Product product = createProduct();
        product.setAvailableUnit(5);
        productRepository.save(product);

        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(product.getId());
        dto.setImportUnit(3);
        dto.setImportPrice(new BigDecimal("1.00"));

        productService.importProduct(dto);

        Product reloaded = productRepository.findById(product.getId()).orElseThrow();
        assertThat(reloaded.getAvailableUnit()).isEqualTo(8);
    }

    @Test
    public void importProduct_missingProductId_throwsBadRequest() {
        ProductImportDTO dto = new ProductImportDTO();
        dto.setImportUnit(5);
        dto.setImportPrice(new BigDecimal("1.00"));

        assertThatThrownBy(() -> productService.importProduct(dto))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    public void importProduct_missingImportUnit_throwsBadRequest() {
        Product product = createProduct();

        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(product.getId());
        dto.setImportPrice(new BigDecimal("1.00"));

        assertThatThrownBy(() -> productService.importProduct(dto))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    public void importProduct_unknownProductId_throwsNotFound() {
        ProductImportDTO dto = new ProductImportDTO();
        dto.setProductId(999_999L);
        dto.setImportUnit(5);
        dto.setImportPrice(new BigDecimal("1.00"));

        assertThatThrownBy(() -> productService.importProduct(dto))
                .isInstanceOf(ResponeNotFoundException.class);
    }
}
