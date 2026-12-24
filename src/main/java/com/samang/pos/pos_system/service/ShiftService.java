package com.samang.pos.pos_system.service;

import java.util.List;
import com.samang.pos.pos_system.dto.CashMovementDTO;
import com.samang.pos.pos_system.dto.CashMovementRequestDTO;
import com.samang.pos.pos_system.dto.CloseShiftDTO;
import com.samang.pos.pos_system.dto.OpenShiftDTO;
import com.samang.pos.pos_system.dto.ShiftDTO;
import com.samang.pos.pos_system.entity.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface ShiftService {
    ShiftDTO open(OpenShiftDTO dto, AppUser cashier);

    Optional<ShiftDTO> current(AppUser cashier);

    /** Closes the user's own open shift. */
    ShiftDTO close(CloseShiftDTO dto, AppUser cashier);

    /** An admin closing a shift someone left open. */
    ShiftDTO closeById(Long shiftId, CloseShiftDTO dto);

    /** Newest first. Cashiers only see their own. */
    Page<ShiftDTO> list(AppUser viewer, Pageable pageable);

    ShiftDTO get(Long shiftId, AppUser viewer);

    /** Puts money in or takes it out of the user's own open drawer. */
    ShiftDTO moveCash(CashMovementRequestDTO dto, AppUser user);

    /** Cash put in and taken out during a shift, oldest first. Cashiers only see their own shifts. */
    List<CashMovementDTO> cashMovements(Long shiftId, AppUser viewer);
}
