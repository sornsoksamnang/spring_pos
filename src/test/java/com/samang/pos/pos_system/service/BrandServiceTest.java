package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.serviceImpl.BrandServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BrandServiceTest {

    @Mock
    private BrandRepository brandRepository;
    private BrandService brandService;

    @BeforeEach
    public void setUp() {
        brandService = new BrandServiceImpl(brandRepository);
    }

//    @Test
//    public void testCreateBrand() {
//        // given
//        Brand brand = new Brand();
//        brand.setName("Linux");
//
//        Brand savedBrand = new Brand();
//        savedBrand.setId(1);
//        savedBrand.setName("Linux");
//
//        when(brandRepository.save(any(Brand.class))).thenReturn(savedBrand);
//
//        // when
//        Brand result = brandService.createBrand(brand);
//
//        // then
//        assertThat(result).isNotNull();
//        assertThat(result.getId()).isEqualTo(1);
//        assertThat(result.getName()).isEqualTo("Linux");
//        verify(brandRepository).save(any(Brand.class));
//    }
    @Test
    public void testCreateBrand(){
        //given
        Brand brand = new Brand();
        brand.setName("Apple");
        //when
        brandService.createBrand(brand);
        //then
        verify(brandRepository,times(1)).save(brand);
    }

    @Test
    public void testGetBrandByIdSucceed(){ // it have 2 condistion have or don't have
        //given
        Brand brand = new Brand();
        brand.setName("Apple");
        brand.setId(1L);
        //when
        when(brandRepository.findById(1L)).thenReturn(Optional.of(brand));
        Brand brandById = brandService.getBrandById(1L);
        //then
        assertEquals(1L, brandById.getId());
        assertEquals("Apple", brandById.getName());
    }

    @Test
    public void GetBrandByIdThrow(){
        //given

        //when
        when(brandRepository.findById(2L)).thenReturn(Optional.empty());
        //brandService.getBrandById(2);
        assertThatThrownBy(() -> brandService.getBrandById(2L))
                .isInstanceOf(ResponeNotFoundException.class)
                .hasMessage("Brand with id 2 not found");

        //then

    }
}
