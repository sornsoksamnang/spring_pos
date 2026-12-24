package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.PromotionDTO;
import com.samang.pos.pos_system.entity.Brand;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Promotion;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BrandRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PromotionService {
    private final PromotionRepository repository;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;
    private final ActivityLog activity;

    public List<PromotionDTO> list() {
        return repository.findAllByOrderByEndsOnDescIdDesc().stream().map(PromotionDTO::from).toList();
    }

    public PromotionDTO save(Long id, PromotionDTO dto) {
        if (dto.endsOn().isBefore(dto.startsOn())) {
            throw new BadRequestException("The promotion ends before it starts");
        }
        if (dto.brandId() != null && dto.productId() != null) {
            throw new BadRequestException("Choose a brand or a product, not both");
        }
        Promotion p = id == null ? new Promotion() : repository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Promotion", id));
        p.setName(dto.name().trim());
        p.setPercent(dto.percent());
        p.setBrand(dto.brandId() == null ? null : brandRepository.findById(dto.brandId())
                .orElseThrow(() -> new ResponeNotFoundException("Brand", dto.brandId())));
        p.setProduct(dto.productId() == null ? null : productRepository.findById(dto.productId())
                .orElseThrow(() -> new ResponeNotFoundException("Product", dto.productId())));
        p.setStartsOn(dto.startsOn());
        p.setEndsOn(dto.endsOn());
        p.setActive(dto.active() == null || dto.active());
        activity.record("PROMOTION_SAVED", "%s: %s%%, %s to %s%s".formatted(p.getName(), p.getPercent(), p.getStartsOn(), p.getEndsOn(), p.isActive() ? "" : ", off"));
        return PromotionDTO.from(repository.save(p));
    }
}
