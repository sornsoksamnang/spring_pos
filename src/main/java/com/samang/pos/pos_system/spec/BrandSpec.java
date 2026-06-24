package com.samang.pos.pos_system.spec;

import com.samang.pos.pos_system.entity.Brand;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.Data;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

@Data
public class BrandSpec implements Specification<Brand> {

    private final BrandFilter brandFilter;
    @Override
    public Predicate toPredicate(Root<Brand> brand, CriteriaQuery<?> query, CriteriaBuilder cb) {
        List<Predicate> predicates = new ArrayList<>();

        if (brandFilter.getName() != null) {
            predicates.add(cb.like(cb.lower(brand.get("name")), "%" + brandFilter.getName().toLowerCase() + "%"));
        }

        if (brandFilter.getId() != null) {
            predicates.add(cb.equal(brand.get("id"), brandFilter.getId()));
        }

        return cb.and(predicates.toArray(Predicate[]::new));
    }
}

