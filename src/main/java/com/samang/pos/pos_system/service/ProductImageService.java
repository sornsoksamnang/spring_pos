package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.ProductImage;
import org.springframework.web.multipart.MultipartFile;

public interface ProductImageService {
    /** Largest photo accepted, in bytes. */
    long MAX_SIZE = 2 * 1024 * 1024;

    /** Saves (or replaces) the product's photo and points its imagePath at it. */
    ProductListDTO upload(Long productId, MultipartFile file);

    /** The stored photo, or 404 when the product has none. */
    ProductImage get(Long productId);

    /** Deletes the product's photo, if any, and clears its imagePath. */
    ProductListDTO remove(Long productId);
}
