package com.samang.pos.pos_system.mapper;

import com.samang.pos.pos_system.dto.ModelDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.service.BrandService;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(componentModel = "spring", uses = BrandService.class)
public interface  ModelMapper {
    ModelMapper INSTANCE = Mappers.getMapper(ModelMapper.class);

    @Mapping(target = "brand", source = "brandId")
    Model toModel(ModelDTO modelDTO);

    @Mapping(target = "brandId", source = "brand.id")
    ModelDTO toModel(Model model);
}
