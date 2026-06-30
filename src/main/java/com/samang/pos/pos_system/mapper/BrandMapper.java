package com.samang.pos.pos_system.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.factory.Mappers;

import com.samang.pos.pos_system.dto.BrandDTO;
import com.samang.pos.pos_system.entity.Brand;

@Mapper(componentModel = "spring")
public interface BrandMapper {
    BrandMapper INSTANCE = Mappers.getMapper(BrandMapper.class);

    BrandDTO toBrandDTO(Brand brand);

    @Mapping(target = "version", ignore = true)
    Brand toBrand(BrandDTO dto);

    @Mapping(target = "version", ignore = true)
    void updateBrandFromDTO(BrandDTO dto, @MappingTarget Brand brand);
}
