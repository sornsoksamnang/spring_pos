package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.SaleDTO;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.service.ProductService;
import com.samang.pos.pos_system.service.SaleService;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.repository.SaleDetailRepository;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SaleServiceImpl implements SaleService {
    private final ProductService productService;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final SaleDetailRepository saleDetailRepository;

    @Override
    public void sell(SaleDTO saleDTO) {
        //validate
        validate(saleDTO);
        //save

    }
    public void saleSave(SaleDTO saleDTO){
        Sale sale = new Sale();
        sale.setSaleDate(saleDTO.getSaleDate());
        saleRepository.save(sale);

    }

    private void validate(SaleDTO saleDTO){
        saleDTO.getProductSold().forEach(ps ->{
            Product product = productService.getById(ps.getProductId());
            if (product.getAvailableUnit()<ps.getNumberOfUnit()){
                throw new ApiException(HttpStatus.BAD_REQUEST, "Product [%s] not enough in stock".formatted(product.getName()));
            }
        });
    }


    // private void validate2(SaleDTO saleDTO){
    //     List<Long> productIds = saleDTO.getProductSold().stream()
    //                     .map(ProductSoldDTO::getProductId)
    //                             .toList();

    //     //validate product
    //     productIds.forEach((productService::getById));
    //     List<Product> products = productRepository.findAllById(productIds);
    //     Map<Long, Product> productMap = products.stream()
    //             .collect(Collectors.toMap(Product::getId, Function.identity()));
    //     //validate stock
    //     saleDTO.getProductSold()
    //             .forEach(ps ->{
    //                 Product product = productMap.get(ps.getProductId());
    //                 if (product.getAvailableUnit()<ps.getNumberOfUnit()){
    //                     throw new ApiException(HttpStatus.BAD_REQUEST, "Product [%s] not enough in stock".formatted(product.getName()));
    //                 }
    //             });

    // }
}
