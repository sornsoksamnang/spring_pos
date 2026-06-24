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

    @Mapping(target = "vs", source = "version")
    BrandDTO toBrandDTO(Brand brand);

    @Mapping(target = "version", source = "vs")
    Brand toBrand(BrandDTO dto);

    @Mapping(target = "version", source = "vs")
    void updateBrandFromDTO(BrandDTO dto, @MappingTarget Brand brand);
}
