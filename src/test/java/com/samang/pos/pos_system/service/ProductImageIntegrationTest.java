package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.NewProductDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs on the dev profile, where Hibernate's ddl-auto=update also touches the photo column. */
@SpringBootTest
@ActiveProfiles("dev")
public class ProductImageIntegrationTest {

    @DynamicPropertySource
    static void overrideDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:product_image_it_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
    }

    @Autowired private ProductService productService;
    @Autowired private ProductImageService productImageService;

    @Test
    void upload_keepsAPhotoOfRealisticSize() {
        String suffix = String.valueOf(System.nanoTime());
        ProductListDTO product = productService.create(new NewProductDTO(null, null, "Brand" + suffix, "Phone", null,
                "Black" + suffix, new BigDecimal("100"), null, null, null, null, null), null);

        // A JPEG header followed by ~100 KB, the size of an ordinary phone photo after compression.
        byte[] photo = new byte[100 * 1024];
        photo[0] = (byte) 0xFF;
        photo[1] = (byte) 0xD8;
        photo[2] = (byte) 0xFF;
        ProductListDTO saved = productImageService.upload(product.id(),
                new MockMultipartFile("file", "phone.jpg", "image/jpeg", photo));

        assertThat(saved.imagePath()).startsWith("/products/%d/image".formatted(product.id()));
        assertThat(productImageService.get(product.id()).getData()).hasSize(photo.length);
    }
}
