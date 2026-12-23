package com.samang.pos.pos_system.serviceImpl;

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

    @Override
    @Transactional
    public ShiftDTO open(OpenShiftDTO dto, AppUser cashier) {
        shiftRepository.findFirstByCashierIdAndClosedAtIsNull(cashier.getId()).ifPresent(open -> {
            throw new BadRequestException("You already have a shift open since %s"
                    .formatted(open.getOpenedAt().format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))));
        });
        Shift shift = new Shift();
        shift.setCashier(cashier);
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

    private ShiftDTO close(Shift shift, CloseShiftDTO dto) {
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
        shift.setNote(SettingsServiceImpl.blankToNull(dto.note()));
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

    private record Totals(long sales, BigDecimal salesTotal, BigDecimal cashSales, BigDecimal cashRefunds, BigDecimal expected) {
    }

    private Totals totals(Shift shift) {
        Object[] row = saleRepository.shiftTotals(shift.getId()).get(0);
        BigDecimal cashSales = Money.usd(new BigDecimal(row[2].toString()));
        BigDecimal cashRefunds = Money.usd(refundRepository.cashRefundedInShift(shift.getId()));
        return new Totals(((Number) row[0]).longValue(), Money.usd(new BigDecimal(row[1].toString())), cashSales, cashRefunds,
                shift.getOpeningCash().add(cashSales).subtract(cashRefunds));
    }

    private ShiftDTO toDTO(Shift s) {
        Totals t = totals(s);
        BigDecimal expected = s.isOpen() ? t.expected() : s.getExpectedCash();
        BigDecimal difference = s.isOpen() ? null : s.getCountedCash().subtract(expected);
        return new ShiftDTO(s.getId(), s.getCashier().getId(), SaleServiceImpl.displayName(s.getCashier()),
                s.getOpenedAt(), s.getClosedAt(), s.getOpeningCash(), t.sales(), t.salesTotal(), t.cashSales(),
                t.cashRefunds(), expected, s.getCountedUsd(), s.getCountedKhr(), s.getCountedCash(), difference,
                s.getExchangeRate(), s.getNote());
    }
}
