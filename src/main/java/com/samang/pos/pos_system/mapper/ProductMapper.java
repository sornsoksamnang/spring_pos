package com.samang.pos.pos_system.mapper;

import com.samang.pos.pos_system.dto.ProductDTO;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.ProductImportHistory;
import com.samang.pos.pos_system.service.ColorService;
import com.samang.pos.pos_system.service.ModelService;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = {ModelService.class, ColorService.class})
public interface ProductMapper {

    @Mapping(target = "model", source = "modelId")
    @Mapping(target = "color", source = "colorId")
    Product toProduct (ProductDTO productDTO);

    @Mapping(target = "pricePerUnit", source = "productImportDTO.importPrice")
    @Mapping(target = "product", source = "product")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "dateImport", ignore = true)
    ProductImportHistory productImportHistory (ProductImportDTO productImportDTO, Product product);
}
