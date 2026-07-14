package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.Product;

public interface ProductService {
    Product createProduct(Product product);
    Product getById(Long id);
}
