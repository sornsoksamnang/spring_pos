package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.mapper.ProductMapper;
import com.samang.pos.pos_system.repository.ProductImportHistoryRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@RequiredArgsConstructor
@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductImportHistoryRepository productImportHistoryRepository;
    private final ProductMapper productMapper;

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

    @Override
    public ProductImportHistory importProduct(ProductImportDTO productImportDTO) {
        if (productImportDTO.getProductId() == null) {
            throw new BadRequestException("Product id can not be null");
        }
        if (productImportDTO.getImportUnit() == null) {
            throw new BadRequestException("Import unit can not be null");
        }
        //save product
        //get and reuse product
        Product product = getById(productImportDTO.getProductId());
        Integer availableUnit = (product.getAvailableUnit() != null ? product.getAvailableUnit() : 0)
                + productImportDTO.getImportUnit();
        product.setAvailableUnit(availableUnit);
        productRepository.save(product);
        //save product history
        ProductImportHistory productImportHistory = productMapper.productImportHistory(productImportDTO, product);
        return productImportHistoryRepository.save(productImportHistory);
    }

    @Override
    public void setSalePrice(Long productId, BigDecimal price) {
        Product product = getById(productId);
        product.setSalePrice(price);
        productRepository.save(product);
    }

    @Override
    public void validateStock(Long productId, Integer numberOfUnit) {

    }
}
