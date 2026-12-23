package com.samang.pos.pos_system.serviceImpl;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service
public class ModelServiceImpl implements ModelService {
    private final ModelRepository modelRepository;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    @Override
    @Transactional
    public Model create(Long brandId, String name) {
        Brand brand = brandRepository.findById(brandId)
                .orElseThrow(() -> new ResponeNotFoundException("Brand", brandId));
        String clean = clean(name);
        modelRepository.findFirstByBrandIdAndNameIgnoreCase(brandId, clean).ifPresent(existing -> {
            throw new BadRequestException("%s already has a model called %s".formatted(brand.getName(), existing.getName()));
        });
        Model model = new Model();
        model.setBrand(brand);
        model.setName(clean);
        return modelRepository.save(model);
    }

    @Override
    @Transactional
    public Model rename(Long modelId, String name) {
        Model model = getModelById(modelId);
        String clean = clean(name);
        modelRepository.findFirstByBrandIdAndNameIgnoreCase(model.getBrand().getId(), clean)
                .filter(other -> !other.getId().equals(modelId))
                .ifPresent(other -> {
                    throw new BadRequestException("%s already has a model called %s"
                            .formatted(model.getBrand().getName(), other.getName()));
                });
        List<Product> products = productRepository.findByModelId(modelId);
        for (Product product : products) {
            // Only products still carrying the automatic "model colour" name follow the model; typed names stay.
            String autoName = "%s %s".formatted(model.getName(), product.getColor().getName());
            if (!autoName.equalsIgnoreCase(product.getName())) {
                continue;
            }
            String productName = "%s %s".formatted(clean, product.getColor().getName());
            if (!productName.equalsIgnoreCase(product.getName()) && productRepository.existsByNameIgnoreCase(productName)) {
                throw new BadRequestException("Can't rename: a product called %s already exists".formatted(productName));
            }
            product.setName(productName);
        }
        model.setName(clean);
        productRepository.saveAll(products);
        return modelRepository.save(model);
    }

    private static String clean(String name) {
        String squeezed = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (squeezed.isEmpty()) {
            throw new BadRequestException("Model name is required");
        }
        return squeezed;
    }

    @Override
    public Model save(Model model){
        return modelRepository.save(model);
    }

    @Override
    public List<Model> getByBrand(Long brandId){
        return modelRepository.findByBrandId(brandId);
    }

    @Override
    public Model getModelById(Long id){
        return modelRepository.findById(id)
                .orElseThrow(() -> new ResponeNotFoundException("Model", id));
    }
}
