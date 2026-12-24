package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.NewPurchaseOrderDTO;
import com.samang.pos.pos_system.dto.ProductImportDTO;
import com.samang.pos.pos_system.dto.PurchaseOrderDTO;
import com.samang.pos.pos_system.dto.ReceivePurchaseDTO;
import com.samang.pos.pos_system.dto.SupplierDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.PurchaseOrder;
import com.samang.pos.pos_system.entity.PurchaseOrderItem;
import com.samang.pos.pos_system.entity.PurchaseStatus;
import com.samang.pos.pos_system.entity.Supplier;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.PurchaseOrderRepository;
import com.samang.pos.pos_system.repository.SupplierRepository;
import com.samang.pos.pos_system.service.ProductService;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Suppliers, and ordering and receiving stock from them. */
@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseService {
    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public List<SupplierDTO> suppliers() {
        return supplierRepository.findAllByOrderByNameAsc().stream().map(SupplierDTO::from).toList();
    }

    public SupplierDTO saveSupplier(Long id, SupplierDTO dto) {
        Supplier supplier = id == null ? new Supplier() : findSupplier(id);
        String name = dto.name().trim();
        supplierRepository.findFirstByNameIgnoreCase(name).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new BadRequestException("%s is already a supplier".formatted(other.getName()));
        });
        supplier.setName(name);
        supplier.setPhone(Texts.blankToNull(dto.phone()));
        supplier.setNote(Texts.blankToNull(dto.note()));
        supplier.setActive(dto.active() == null || dto.active());
        return SupplierDTO.from(supplierRepository.save(supplier));
    }

    public Page<PurchaseOrderDTO> list(Pageable pageable) {
        return orderRepository.findAllByOrderByIdDesc(pageable).map(o -> toDTO(o, false));
    }

    public PurchaseOrderDTO get(Long id) {
        return toDTO(orderRepository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Purchase order", id)), true);
    }

    public PurchaseOrderDTO create(NewPurchaseOrderDTO dto, AppUser user) {
        Supplier supplier = findSupplier(dto.supplierId());
        if (!supplier.isActive()) {
            throw new BadRequestException("%s is no longer used".formatted(supplier.getName()));
        }
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplier(supplier);
        order.setStatus(PurchaseStatus.ORDERED);
        order.setNote(Texts.blankToNull(dto.note()));
        order.setCreatedBy(user);
        Set<Long> seen = new HashSet<>();
        for (NewPurchaseOrderDTO.Line line : dto.lines()) {
            if (!seen.add(line.productId())) {
                throw new BadRequestException("The same product is on the order twice");
            }
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrder(order);
            item.setProduct(productRepository.findById(line.productId()).orElseThrow(() -> new ResponeNotFoundException("Product", line.productId())));
            item.setQuantity(line.quantity());
            item.setUnitCost(line.unitCost());
            order.getItems().add(item);
        }
        return toDTO(orderRepository.save(order), true);
    }

    public PurchaseOrderDTO receive(Long id, ReceivePurchaseDTO dto, AppUser user) {
        PurchaseOrder order = open(id);
        for (ReceivePurchaseDTO.Line line : dto.lines()) {
            PurchaseOrderItem item = order.getItems().stream().filter(i -> i.getId().equals(line.itemId())).findFirst()
                    .orElseThrow(() -> new BadRequestException("That product isn't on this order"));
            int left = item.getQuantity() - item.getReceived();
            if (line.quantity() > left) {
                throw new BadRequestException("Only %d of %s left to receive".formatted(left, item.getProduct().getName()));
            }
            ProductImportDTO delivery = new ProductImportDTO();
            delivery.setProductId(item.getProduct().getId());
            delivery.setImportUnit(line.quantity());
            delivery.setImportPrice(item.getUnitCost());
            delivery.setSerials(line.serials());
            delivery.setSupplierId(order.getSupplier().getId());
            delivery.setPurchaseOrderId(order.getId());
            productService.importProduct(delivery, user);
            item.setReceived(item.getReceived() + line.quantity());
        }
        boolean all = order.getItems().stream().allMatch(i -> i.getReceived().equals(i.getQuantity()));
        order.setStatus(all ? PurchaseStatus.RECEIVED : PurchaseStatus.PARTLY_RECEIVED);
        return toDTO(orderRepository.save(order), true);
    }

    /** Stops waiting for the rest; what already arrived stays in stock. */
    public PurchaseOrderDTO cancel(Long id) {
        PurchaseOrder order = open(id);
        order.setStatus(PurchaseStatus.CANCELLED);
        return toDTO(orderRepository.save(order), true);
    }

    private PurchaseOrder open(Long id) {
        PurchaseOrder order = orderRepository.findByIdForUpdate(id).orElseThrow(() -> new ResponeNotFoundException("Purchase order", id));
        if (order.getStatus() == PurchaseStatus.RECEIVED || order.getStatus() == PurchaseStatus.CANCELLED) {
            throw new BadRequestException("This order is already %s".formatted(order.getStatus().name().toLowerCase()));
        }
        return order;
    }

    private Supplier findSupplier(Long id) {
        return supplierRepository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Supplier", id));
    }

    private static PurchaseOrderDTO toDTO(PurchaseOrder o, boolean withItems) {
        BigDecimal total = o.getItems().stream().map(i -> i.getUnitCost().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PurchaseOrderDTO(o.getId(), o.getSupplier().getId(), o.getSupplier().getName(), o.getStatus(), o.getNote(),
                Texts.nameOf(o.getCreatedBy()), o.getCreatedAt(), Money.usd(total),
                !withItems ? List.of() : o.getItems().stream().map(i -> new PurchaseOrderDTO.Item(i.getId(), i.getProduct().getId(),
                        i.getProduct().getName(), i.getProduct().isTracksSerial(), i.getQuantity(), i.getReceived(), i.getUnitCost())).toList());
    }
}
