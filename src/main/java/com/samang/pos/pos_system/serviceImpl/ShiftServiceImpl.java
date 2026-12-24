package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.util.Texts;
import com.samang.pos.pos_system.repository.SalePaymentRepository;
import java.util.List;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import com.samang.pos.pos_system.repository.CashMovementRepository;
import com.samang.pos.pos_system.entity.CashMovementType;
import com.samang.pos.pos_system.entity.CashMovement;
import com.samang.pos.pos_system.dto.CashMovementDTO;
import com.samang.pos.pos_system.dto.CashMovementRequestDTO;
import com.samang.pos.pos_system.dto.CloseShiftDTO;
import com.samang.pos.pos_system.dto.OpenShiftDTO;
import com.samang.pos.pos_system.dto.ShiftDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.Shift;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.RefundRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.repository.ShiftRepository;
import com.samang.pos.pos_system.service.SettingsService;
import com.samang.pos.pos_system.service.ShiftService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShiftServiceImpl implements ShiftService {
    private final ShiftRepository shiftRepository;
    private final SaleRepository saleRepository;
    private final RefundRepository refundRepository;
    private final SettingsService settingsService;
    private final CashMovementRepository cashMovementRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final Branches branches;
    private final EntityManager entityManager;

    @Override
    @Transactional
    public ShiftDTO open(OpenShiftDTO dto, AppUser cashier) {
        shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId()).ifPresent(open -> {
            throw new BadRequestException("You already have a shift open since %s"
                    .formatted(open.getOpenedAt().format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))));
        });
        Shift shift = new Shift();
        shift.setCashier(cashier);
        shift.setBranch(branches.of(cashier));
        shift.setOpenedAt(LocalDateTime.now());
        shift.setOpeningCash(Money.usd(dto.openingCash()));
        shift.setExchangeRate(settingsService.current().getExchangeRate());
        return toDTO(shiftRepository.save(shift));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShiftDTO> current(AppUser cashier) {
        return shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId()).map(this::toDTO);
    }

    @Override
    @Transactional
    public ShiftDTO close(CloseShiftDTO dto, AppUser cashier) {
        Shift shift = shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId())
                .orElseThrow(() -> new BadRequestException("You have no open shift"));
        return close(shift, dto);
    }

    @Override
    @Transactional
    public ShiftDTO closeById(Long shiftId, CloseShiftDTO dto) {
        Shift shift = shiftRepository.findWithCashierById(shiftId)
                .orElseThrow(() -> new ResponeNotFoundException("Shift", shiftId));
        if (!shift.isOpen()) {
            throw new BadRequestException("This shift is already closed");
        }
        return close(shift, dto);
    }

    private ShiftDTO close(Shift found, CloseShiftDTO dto) {
        Shift shift = lockOpen(found.getId());
        BigDecimal usd = Money.usd(dto.countedUsd());
        BigDecimal khr = dto.countedKhr() == null ? BigDecimal.ZERO : dto.countedKhr().setScale(0, java.math.RoundingMode.HALF_UP);
        BigDecimal rate = shift.getExchangeRate() != null ? shift.getExchangeRate() : settingsService.current().getExchangeRate();
        if (khr.signum() > 0 && (rate == null || rate.signum() <= 0)) {
            throw new BadRequestException("Set the riel exchange rate in Settings before counting riel");
        }
        BigDecimal counted = khr.signum() > 0 ? usd.add(Money.khrToUsd(khr, rate)) : usd;

        shift.setExpectedCash(totals(shift).expected());
        shift.setCountedUsd(usd);
        shift.setCountedKhr(khr);
        shift.setCountedCash(counted);
        shift.setExchangeRate(rate);
        shift.setNote(Texts.blankToNull(dto.note()));
        shift.setClosedAt(LocalDateTime.now());
        return toDTO(shiftRepository.save(shift));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShiftDTO> list(AppUser viewer, Pageable pageable) {
        Page<Shift> page = viewer.getRole() == Role.ADMIN
                ? shiftRepository.findAllByOrderByOpenedAtDesc(pageable)
                : shiftRepository.findByCashierIdOrderByOpenedAtDesc(viewer.getId(), pageable);
        return page.map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftDTO get(Long shiftId, AppUser viewer) {
        return shiftRepository.findWithCashierById(shiftId)
                .filter(s -> viewer.getRole() == Role.ADMIN || s.getCashier().getId().equals(viewer.getId()))
                .map(this::toDTO)
                .orElseThrow(() -> new ResponeNotFoundException("Shift", shiftId));
    }

    @Override
    @Transactional
    public ShiftDTO moveCash(CashMovementRequestDTO dto, AppUser user) {
        Shift open = shiftRepository.findFirstByCashierIdAndClosedAtIsNull(user.getId())
                .orElseThrow(() -> new BadRequestException("Open a shift before moving cash"));
        Shift shift = lockOpen(open.getId());
        BigDecimal amount = Money.usd(dto.amount());
        if (dto.type() == CashMovementType.OUT) {
            BigDecimal inDrawer = totals(shift).expected();
            if (amount.compareTo(inDrawer) > 0) {
                throw new BadRequestException("The drawer should hold $%s, so you can't take out $%s".formatted(inDrawer, amount));
            }
        }
        CashMovement movement = new CashMovement();
        movement.setShift(shift);
        movement.setUser(user);
        movement.setType(dto.type());
        movement.setAmount(amount);
        movement.setReason(dto.reason().trim());
        cashMovementRepository.saveAndFlush(movement);
        return toDTO(shift);
    }

    private Shift lockOpen(Long shiftId) {
        Shift shift = shiftRepository.findById(shiftId).orElseThrow(() -> new ResponeNotFoundException("Shift", shiftId));
        // Locks the row and reads it again: it may have been closed since it was first loaded.
        entityManager.refresh(shift, LockModeType.PESSIMISTIC_WRITE);
        if (!shift.isOpen()) {
            throw new BadRequestException("This shift is already closed");
        }
        return shift;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CashMovementDTO> cashMovements(Long shiftId, AppUser viewer) {
        get(shiftId, viewer);
        return cashMovementRepository.findByShiftIdOrderByCreatedAtAscIdAsc(shiftId).stream()
                .map(c -> new CashMovementDTO(c.getId(), c.getType(), c.getAmount(), c.getReason(),
                        Texts.nameOf(c.getUser()), c.getCreatedAt()))
                .toList();
    }

    private record Totals(long sales, BigDecimal salesTotal, BigDecimal cashSales, BigDecimal cashRefunds,
                          BigDecimal cashIn, BigDecimal cashOut, BigDecimal expected) {
    }

    private Totals totals(Shift shift) {
        Object[] row = saleRepository.shiftTotals(shift.getId()).get(0);
        BigDecimal cashSales = Money.usd(new BigDecimal(row[2].toString()).add(salePaymentRepository.cashInShift(shift.getId())));
        BigDecimal cashRefunds = Money.usd(refundRepository.cashRefundedInShift(shift.getId()));
        BigDecimal cashIn = Money.usd(cashMovementRepository.totalInShift(shift.getId(), CashMovementType.IN));
        BigDecimal cashOut = Money.usd(cashMovementRepository.totalInShift(shift.getId(), CashMovementType.OUT));
        return new Totals(((Number) row[0]).longValue(), Money.usd(new BigDecimal(row[1].toString())), cashSales, cashRefunds,
                cashIn, cashOut, shift.getOpeningCash().add(cashSales).subtract(cashRefunds).add(cashIn).subtract(cashOut));
    }

    private ShiftDTO toDTO(Shift s) {
        Totals t = totals(s);
        BigDecimal expected = s.isOpen() ? t.expected() : s.getExpectedCash();
        BigDecimal difference = s.isOpen() ? null : s.getCountedCash().subtract(expected);
        return new ShiftDTO(s.getId(), s.getCashier().getId(), Texts.nameOf(s.getCashier()),
                s.getOpenedAt(), s.getClosedAt(), s.getOpeningCash(), t.sales(), t.salesTotal(), t.cashSales(),
                t.cashRefunds(), t.cashIn(), t.cashOut(), expected, s.getCountedUsd(), s.getCountedKhr(), s.getCountedCash(), difference,
                s.getExchangeRate(), s.getNote());
    }
}
