package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.StoreSettingsDTO;
import com.samang.pos.pos_system.service.SettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Everyone signed in can read the settings (the till needs them); only admins change them. */
@RestController
@RequiredArgsConstructor
@RequestMapping("settings")
public class SettingsController {
    private final SettingsService settingsService;

    @GetMapping
    public ResponseEntity<StoreSettingsDTO> get() {
        return ResponseEntity.ok(StoreSettingsDTO.from(settingsService.current()));
    }

    @PutMapping
    public ResponseEntity<StoreSettingsDTO> update(@Valid @RequestBody StoreSettingsDTO dto) {
        return ResponseEntity.ok(StoreSettingsDTO.from(settingsService.update(dto)));
    }
}
