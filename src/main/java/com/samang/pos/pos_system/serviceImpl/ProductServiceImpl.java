package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.ProductListDTO;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.ArrayList;
import java.util.List;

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
    @Transactional(readOnly = true)
    public Page<ProductListDTO> search(String query, boolean inStockOnly, Pageable pageable) {
        Specification<Product> spec = (root, q, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                var model = root.join("model", JoinType.LEFT);
                var brand = model.join("brand", JoinType.LEFT);
                var color = root.join("color", JoinType.LEFT);
                for (String word : query.trim().toLowerCase().split("\\s+")) {
                    String like = "%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                    where.add(cb.or(
                            cb.like(cb.lower(root.get("name")), like, '\\'),
                            cb.like(cb.lower(brand.get("name")), like, '\\'),
                            cb.like(cb.lower(model.get("name")), like, '\\'),
                            cb.like(cb.lower(color.get("name")), like, '\\')));
                }
            }
            if (inStockOnly) {
                where.add(cb.greaterThan(root.get("availableUnit"), 0));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("name"));
        return productRepository.findAll(spec, sorted).map(ProductListDTO::from);
    }
}
