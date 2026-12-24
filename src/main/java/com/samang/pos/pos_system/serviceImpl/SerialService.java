package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.dto.SerialUnitDTO;
import com.samang.pos.pos_system.dto.TrackingDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SerialStatus;
import com.samang.pos.pos_system.entity.SerialUnit;
import com.samang.pos.pos_system.exception.ApiException;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.SerialUnitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Finding phones by IMEI, for warranty claims and at the till. */
@Service
@RequiredArgsConstructor
@Transactional
public class SerialService {
    private final SerialUnitRepository repository;
    private final SerialKeeper keeper;
    private final StockKeeper stock;
    private final Branches branches;
    private final ProductRepository productRepository;
    private final ActivityLog activity;

    public SerialUnitDTO find(String number) {
        String clean = SerialKeeper.clean(number);
        return repository.findBySerialNumber(clean).map(SerialService::toDTO)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No phone has the IMEI %s".formatted(clean)));
    }

    /** Numbers on the shelf in the user's branch. */
    public List<SerialUnitDTO> inStock(Long productId, AppUser user) {
        Long branchId = branches.of(user).getId();
        return repository.findByProductIdAndStatusOrderByIdAsc(productId, SerialStatus.IN_STOCK).stream()
                .filter(u -> u.getBranch() == null || u.getBranch().getId().equals(branchId))
                .map(SerialService::toDTO).toList();
    }

    public void add(Long productId, List<String> numbers, AppUser user) {
        Product product = stock.lockOne(productId);
        keeper.add(product, numbers, branches.of(user));
    }

    public ProductListDTO setTracking(Long productId, TrackingDTO dto) {
        Product product = stock.lockOne(productId);
        product.setTracksSerial(dto.tracksSerial());
        product.setWarrantyMonths(dto.warrantyMonths() == null || dto.warrantyMonths() == 0 ? null : dto.warrantyMonths());
        activity.record("TRACKING_CHANGED", "%s: IMEI %s, warranty %s months".formatted(product.getName(), dto.tracksSerial() ? "on" : "off",
                product.getWarrantyMonths() == null ? "0" : product.getWarrantyMonths()));
        return ProductListDTO.from(productRepository.save(product));
    }

    private static SerialUnitDTO toDTO(SerialUnit u) {
        Sale sale = u.getSale();
        return new SerialUnitDTO(u.getSerialNumber(), u.getStatus(), u.getProduct().getId(), u.getProduct().getName(),
                u.getBranch() == null ? null : u.getBranch().getName(), sale == null ? null : sale.getId(), sale == null ? null : sale.getSaleDate(),
                sale == null || sale.getCustomer() == null ? null : sale.getCustomer().getName(), u.getWarrantyUntil(),
                u.getWarrantyUntil() != null && !u.getWarrantyUntil().isBefore(LocalDate.now()));
    }
}
