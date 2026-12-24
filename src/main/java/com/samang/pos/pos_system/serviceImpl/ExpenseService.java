package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.CashMovementRequestDTO;
import com.samang.pos.pos_system.dto.ExpenseDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.CashMovementType;
import com.samang.pos.pos_system.entity.Expense;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ExpenseRepository;
import com.samang.pos.pos_system.service.ShiftService;
import com.samang.pos.pos_system.util.DateRange;
import com.samang.pos.pos_system.util.Money;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ExpenseService {
    private final ExpenseRepository repository;
    private final ShiftService shiftService;
    private final Branches branches;
    private final ActivityLog activity;

    public List<ExpenseDTO> list(DateRange range) {
        return repository.findBySpentOnBetweenOrderBySpentOnDescIdDesc(range.from(), range.to()).stream().map(ExpenseService::toDTO).toList();
    }

    public ExpenseDTO add(ExpenseDTO dto, AppUser user) {
        Expense e = new Expense();
        e.setSpentOn(dto.spentOn());
        e.setCategory(dto.category().trim());
        e.setAmount(Money.usd(dto.amount()));
        e.setNote(Texts.blankToNull(dto.note()));
        e.setFromDrawer(Boolean.TRUE.equals(dto.fromDrawer()));
        e.setBranch(branches.of(user));
        e.setUser(user);
        if (e.isFromDrawer()) {
            shiftService.moveCash(new CashMovementRequestDTO(CashMovementType.OUT, e.getAmount(), "Expense: " + e.getCategory()), user);
        }
        activity.record("EXPENSE_ADDED", "%s: $%s".formatted(e.getCategory(), e.getAmount()));
        return toDTO(repository.save(e));
    }

    public void delete(Long id) {
        Expense e = repository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Expense", id));
        if (e.isFromDrawer()) {
            throw new BadRequestException("This was paid from the drawer, so it can't be deleted. Put the cash back in instead");
        }
        activity.record("EXPENSE_DELETED", "%s: $%s".formatted(e.getCategory(), e.getAmount()));
        repository.delete(e);
    }

    private static ExpenseDTO toDTO(Expense e) {
        return new ExpenseDTO(e.getId(), e.getSpentOn(), e.getCategory(), e.getAmount(), e.getNote(), e.isFromDrawer(),
                e.getBranch() == null ? null : e.getBranch().getName(), Texts.nameOf(e.getUser()));
    }
}
