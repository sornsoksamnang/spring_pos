package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Loads products and locks their rows until the transaction ends, so two sales can't oversell the same stock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :ids order by p.id")
    List<Product> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);

    @Query("select p from Product p where p.active = true and coalesce(p.availableUnit, 0) <= :threshold order by coalesce(p.availableUnit, 0), p.name")
    List<Product> findLowStock(@Param("threshold") int threshold);

    @Override
    @EntityGraph(attributePaths = {"model", "model.brand", "color"})
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"model", "model.brand", "color"})
    Optional<Product> findByBarcode(String barcode);

    @EntityGraph(attributePaths = {"model", "model.brand", "color"})
    List<Product> findAllByOrderByNameAsc();

    /** Rows of [brandId, brandName] for brands with at least one product that has a price. */
    @Query("select distinct b.id, b.name from Product p join p.model m join m.brand b where p.active = true and p.salePrice is not null order by b.name")
    List<Object[]> brandsOnSale();

    /** Rows of [colorId, colorName] for colours with at least one product that has a price. */
    @Query("select distinct c.id, c.name from Product p join p.color c where p.active = true and p.salePrice is not null order by c.name")
    List<Object[]> colorsOnSale();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByModelIdAndColorId(Long modelId, Long colorId);

    List<Product> findByModelId(Long modelId);
}
