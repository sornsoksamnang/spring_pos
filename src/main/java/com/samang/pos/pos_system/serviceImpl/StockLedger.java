package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.StockMovementDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.StockMovement;
import com.samang.pos.pos_system.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Writes down every change to stock, with the balance it left, so a product's count can always be explained. */
@Component
@RequiredArgsConstructor
public class StockLedger {
    private final StockMovementRepository repository;

    /** Call after the product's availableUnit has been changed. */
    public StockMovement record(Product product, MovementType type, int quantity, AppUser user, String note, Long referenceId) {
        StockMovement movement = new StockMovement();
        movement.setProduct(product);
        movement.setType(type);
        movement.setQuantity(quantity);
        movement.setBalanceAfter(product.getAvailableUnit() == null ? 0 : product.getAvailableUnit());
        movement.setUser(user);
        movement.setNote(note);
        movement.setReferenceId(referenceId);
        return repository.save(movement);
    }

    public static StockMovementDTO toDTO(StockMovement m) {
        return new StockMovementDTO(m.getId(), m.getType(), m.getQuantity(), m.getBalanceAfter(), m.getCreatedAt(),
                SaleServiceImpl.displayName(m.getUser()), m.getNote(), m.getReferenceId());
    }
}
