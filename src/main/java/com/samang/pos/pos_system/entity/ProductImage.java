package com.samang.pos.pos_system.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** A product's uploaded photo, kept in the database so it survives restarts and redeploys. */
@Getter
@Setter
@Entity
@Table(name = "product_images")
public class ProductImage {
    /** Same as the product's id: a product has at most one photo. */
    @Id
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    // Without a length, Hibernate's ddl-auto=update (dev profile) shrinks this column to 255 bytes,
    // which rejects every real photo. Uploads are capped at 2 MB (ProductImageService.MAX_SIZE).
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "data", nullable = false, length = 4 * 1024 * 1024)
    private byte[] data;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
