package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.ProductListDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Promotion;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Adds what depends on today and on who is asking to a product: the promotion price and the units in their branch. */
@Component
@RequiredArgsConstructor
public class ProductViews {
    private final Promotions promotions;
    private final StockKeeper stock;
    private final Branches branches;

    @Transactional
    public Page<ProductListDTO> forStaff(Page<ProductListDTO> page, AppUser user) {
        Map<Long, Integer> units = stock.units(page.getContent(), branches.of(user));
        List<Promotion> running = promotions.running();
        return page.map(p -> priced(p, running).inBranch(units.getOrDefault(p.id(), 0)));
    }

    @Transactional
    public ProductListDTO forStaff(ProductListDTO product, AppUser user) {
        return forStaff(new PageImpl<>(List.of(product)), user).getContent().get(0);
    }

    public Page<ProductListDTO> forShop(Page<ProductListDTO> page) {
        List<Promotion> running = promotions.running();
        return page.map(p -> priced(p, running));
    }

    public List<ProductListDTO> forShop(List<ProductListDTO> products) {
        List<Promotion> running = promotions.running();
        return products.stream().map(p -> priced(p, running)).toList();
    }

    private static ProductListDTO priced(ProductListDTO p, List<Promotion> running) {
        if (p.salePrice() == null) {
            return p;
        }
        return Promotions.best(running, p.id(), p.brandId())
                .map(promo -> p.promoted(Promotions.price(p.salePrice(), promo), promo.getName())).orElse(p);
    }
}
