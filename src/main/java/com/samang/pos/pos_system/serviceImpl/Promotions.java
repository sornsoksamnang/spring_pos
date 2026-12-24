package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Promotion;
import com.samang.pos.pos_system.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Works out today's promotion price. When several promotions fit a product, the biggest one counts. */
@Component
@RequiredArgsConstructor
public class Promotions {
    private final PromotionRepository repository;

    public List<Promotion> running() {
        return repository.runningOn(LocalDate.now());
    }

    public List<Promotion> running(LocalDate day) {
        return repository.runningOn(day);
    }

    public static Optional<Promotion> best(List<Promotion> running, Long productId, Long brandId) {
        return running.stream()
                .filter(p -> p.getProduct() == null || p.getProduct().getId().equals(productId))
                .filter(p -> p.getBrand() == null || p.getBrand().getId().equals(brandId))
                .max(Comparator.comparing(Promotion::getPercent));
    }

    public static Optional<Promotion> best(List<Promotion> running, Product product) {
        Model model = product.getModel();
        return best(running, product.getId(), model == null || model.getBrand() == null ? null : model.getBrand().getId());
    }

    public static BigDecimal price(BigDecimal price, Promotion promotion) {
        BigDecimal keep = BigDecimal.valueOf(100).subtract(promotion.getPercent());
        return price.multiply(keep).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** What one unit costs today. */
    public BigDecimal priceToday(Product product) {
        return best(running(), product).map(p -> price(product.getSalePrice(), p)).orElse(product.getSalePrice());
    }
}
