package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Brand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@DataJpaTest
public class BrandRepositoryTest {

    @Autowired
    private BrandRepository brandRepository;

    @Test
    public void testFindByNameLike() {
        //given
        Brand brand = new Brand();
        brand.setName("Apple");
        brandRepository.save(brand);

        //when
        List<Brand> brands = brandRepository.findByNameLike("%A%");

        //then
        assertFalse(brands.isEmpty());
        assertEquals(1, brands.size());
        assertEquals("Apple", brands.get(0).getName());
    }

    @Test
    public void testFindByNameContaining() {
        //given
        Brand brand1 = new Brand();
        brand1.setName("Apple");
        Brand brand2 = new Brand();
        brand2.setName("Sppsung");
        brandRepository.save(brand1);
        brandRepository.save(brand2);

        //when
        List<Brand> brands = brandRepository.findByNameContaining("pp");

        //then
        assertEquals(2, brands.size());
        assertEquals("Apple", brands.get(0).getName());
        assertEquals("Sppsung",brands.get(1).getName());
    }
}
