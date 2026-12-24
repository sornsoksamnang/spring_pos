package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.HeldSaleDTO;
import com.samang.pos.pos_system.dto.HoldSaleDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.HeldSale;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.HeldSaleRepository;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Sales put aside at the till, shared by everyone in the branch. */
@Service
@RequiredArgsConstructor
@Transactional
public class HeldSaleService {
    private final HeldSaleRepository repository;
    private final Branches branches;

    public List<HeldSaleDTO> list(AppUser user) {
        return repository.findByBranchIdOrderByIdDesc(branches.of(user).getId()).stream().map(h -> toDTO(h, null)).toList();
    }

    public HeldSaleDTO hold(HoldSaleDTO dto, AppUser user) {
        HeldSale held = new HeldSale();
        held.setLabel(dto.label().trim());
        held.setCart(dto.cart());
        held.setItemCount(dto.itemCount());
        held.setTotal(Money.usd(dto.total()));
        held.setBranch(branches.of(user));
        held.setUser(user);
        return toDTO(repository.save(held), null);
    }

    /** Gives the sale back and removes it, so two tills can't both continue it. */
    public HeldSaleDTO resume(Long id, AppUser user) {
        HeldSale held = take(id, user);
        return toDTO(held, held.getCart());
    }

    public void discard(Long id, AppUser user) {
        take(id, user);
    }

    private HeldSale take(Long id, AppUser user) {
        HeldSale held = repository.findByIdForUpdate(id).filter(h -> h.getBranch().getId().equals(branches.of(user).getId()))
                .orElseThrow(() -> new BadRequestException("Someone already continued or removed this sale"));
        repository.delete(held);
        return held;
    }

    private static HeldSaleDTO toDTO(HeldSale h, String cart) {
        return new HeldSaleDTO(h.getId(), h.getLabel(), cart, h.getItemCount(), h.getTotal(), Texts.nameOf(h.getUser()), h.getCreatedAt());
    }
}
