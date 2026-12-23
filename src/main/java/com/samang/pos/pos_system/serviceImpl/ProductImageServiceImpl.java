package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImage;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductImageRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ProductImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class ProductImageServiceImpl implements ProductImageService {
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;

    @Override
    @Transactional
    public ProductListDTO upload(Long productId, MultipartFile file) {
        Product product = findProduct(productId);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a picture to upload");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BadRequestException("The picture must be 2 MB or smaller");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("The picture could not be read. Try again.");
        }
        // Trust the file's first bytes, not its name or the browser's claimed type.
        String contentType = detectType(data);
        if (contentType == null) {
            throw new BadRequestException("Use a JPEG, PNG, WebP or GIF picture");
        }

        ProductImage image = productImageRepository.findById(productId).orElseGet(ProductImage::new);
        image.setProductId(productId);
        image.setContentType(contentType);
        image.setData(data);
        LocalDateTime now = LocalDateTime.now();
        image.setUpdatedAt(now);
        productImageRepository.save(image);

        // ?v= changes on every upload, so browsers fetch the new picture instead of a cached one.
        product.setImagePath("/products/%d/image?v=%d".formatted(productId, now.toInstant(ZoneOffset.UTC).toEpochMilli()));
        return ProductListDTO.from(productRepository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductImage get(Long productId) {
        return productImageRepository.findById(productId)
                .orElseThrow(() -> new ResponeNotFoundException("Product image", productId));
    }

    @Override
    @Transactional
    public ProductListDTO remove(Long productId) {
        Product product = findProduct(productId);
        if (productImageRepository.existsById(productId)) {
            productImageRepository.deleteById(productId);
        }
        product.setImagePath(null);
        return ProductListDTO.from(productRepository.save(product));
    }

    private Product findProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResponeNotFoundException("Product", productId));
    }

    /** Reads the file signature; returns null for anything that isn't a supported picture. */
    static String detectType(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "image/gif";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
