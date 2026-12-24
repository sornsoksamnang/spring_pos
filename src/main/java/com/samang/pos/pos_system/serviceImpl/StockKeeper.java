package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.entity.BranchStock;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.StockMovement;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BranchStockRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The only place stock numbers change. Product.availableUnit is the total over all branches; branches other than
 * the main one have a BranchStock row, and the main branch holds the rest.
 * Lock the products first: that lock also guards their branch rows.
 */
@Component
@RequiredArgsConstructor
public class StockKeeper {
    private final ProductRepository productRepository;
    private final BranchStockRepository branchStockRepository;
    private final StockLedger ledger;
    private final EntityManager entityManager;

    /** Locks the products until the transaction ends and reads them again, so the stock is never an old number. */
    public Map<Long, Product> lock(Collection<Long> ids) {
        Map<Long, Product> locked = new LinkedHashMap<>();
        for (Product product : productRepository.findAllByIdForUpdate(ids)) {
            entityManager.refresh(product);
            locked.put(product.getId(), product);
        }
        return locked;
    }

    public Product lockOne(Long id) {
        Product product = lock(List.of(id)).get(id);
        if (product == null) {
            throw new ResponeNotFoundException("Product", id);
        }
        return product;
    }

    public int units(Product product, Branch branch) {
        int total = product.getAvailableUnit() == null ? 0 : product.getAvailableUnit();
        if (branch.isMain()) {
            return total - (int) branchStockRepository.unitsOutsideMain(product.getId());
        }
        return branchStockRepository.findByBranchIdAndProductId(branch.getId(), product.getId()).map(BranchStock::getUnits).orElse(0);
    }

    /** Units in the branch for many products at once, for lists. */
    public Map<Long, Integer> units(Collection<ProductListDTO> products, Branch branch) {
        Map<Long, Integer> units = new HashMap<>();
        if (products.isEmpty()) {
            return units;
        }
        List<Long> ids = products.stream().map(ProductListDTO::id).toList();
        if (branch.isMain()) {
            products.forEach(p -> units.put(p.id(), p.availableUnit()));
            branchStockRepository.unitsOutsideMain(ids).forEach(r -> units.merge((Long) r[0], -((Number) r[1]).intValue(), Integer::sum));
        } else {
            ids.forEach(id -> units.put(id, 0));
            branchStockRepository.unitsInBranch(branch.getId(), ids).forEach(r -> units.put((Long) r[0], (Integer) r[1]));
        }
        return units;
    }

    /** Adds (or takes away) units in a branch and writes it in the stock history. */
    public StockMovement change(Product product, Branch branch, int delta, MovementType type, AppUser user, String note, Long reference) {
        int here = units(product, branch);
        if (here + delta < 0) {
            throw new BadRequestException("Only %d of %s in stock, so you can't take away %d".formatted(here, product.getName(), -delta));
        }
        product.setAvailableUnit((product.getAvailableUnit() == null ? 0 : product.getAvailableUnit()) + delta);
        if (!branch.isMain()) {
            addToRow(product, branch, delta);
        }
        return ledger.record(product, branch, type, delta, here + delta, user, note, reference);
    }

    /** Moves units between branches: the total stays the same. */
    public void transfer(Product product, Branch from, Branch to, int units, AppUser user, String note) {
        int here = units(product, from);
        int there = units(product, to);
        if (units > here) {
            throw new BadRequestException("%s has only %d of %s".formatted(from.getName(), here, product.getName()));
        }
        if (!from.isMain()) addToRow(product, from, -units);
        if (!to.isMain()) addToRow(product, to, units);
        ledger.record(product, from, MovementType.TRANSFERRED, -units, here - units, user, "To " + to.getName() + note, null);
        ledger.record(product, to, MovementType.TRANSFERRED, units, there + units, user, "From " + from.getName() + note, null);
    }

    private void addToRow(Product product, Branch branch, int delta) {
        BranchStock row = branchStockRepository.findByBranchIdAndProductId(branch.getId(), product.getId()).orElseGet(() -> {
            BranchStock created = new BranchStock();
            created.setBranch(branch);
            created.setProduct(product);
            created.setUnits(0);
            return created;
        });
        row.setUnits(row.getUnits() + delta);
        branchStockRepository.saveAndFlush(row);
    }
}
