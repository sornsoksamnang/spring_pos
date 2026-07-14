package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;

    @Override
    public Product createProduct(Product product) {
        String name = "%s %s"
                .formatted(product.getModel().getName(), product.getColor().getName());
        product.setName(name);
        return productRepository.save(product);
    }

    @Override
    public Product getById(Long id) {
        return productRepository.findById(id).
                orElseThrow(() -> new ResponeNotFoundException("Product",id));
    }
}
