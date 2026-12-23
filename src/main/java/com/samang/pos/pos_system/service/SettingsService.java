package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.StoreSettingsDTO;
import com.samang.pos.pos_system.entity.StoreSettings;

public interface SettingsService {
    /** The shop's settings, created with defaults the first time. */
    StoreSettings current();

    StoreSettings update(StoreSettingsDTO dto);
}
