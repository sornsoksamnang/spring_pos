package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.StoreSettingsDTO;
import com.samang.pos.pos_system.entity.StoreSettings;
import com.samang.pos.pos_system.repository.StoreSettingsRepository;
import com.samang.pos.pos_system.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class SettingsServiceImpl implements SettingsService {
    private static final BigDecimal DEFAULT_EXCHANGE_RATE = BigDecimal.valueOf(4100);

    private final StoreSettingsRepository repository;

    @Override
    @Transactional
    public StoreSettings current() {
        return repository.findById(StoreSettings.ID).orElseGet(() -> {
            StoreSettings defaults = new StoreSettings();
            defaults.setStoreName("My Store");
            defaults.setTaxRate(BigDecimal.ZERO);
            defaults.setExchangeRate(DEFAULT_EXCHANGE_RATE);
            return repository.save(defaults);
        });
    }

    @Override
    @Transactional
    public StoreSettings update(StoreSettingsDTO dto) {
        StoreSettings settings = current();
        settings.setStoreName(dto.storeName().trim());
        settings.setAddress(blankToNull(dto.address()));
        settings.setPhone(blankToNull(dto.phone()));
        settings.setReceiptFooter(blankToNull(dto.receiptFooter()));
        settings.setTaxRate(dto.taxRate().setScale(2, RoundingMode.HALF_UP));
        settings.setExchangeRate(dto.exchangeRate().setScale(2, RoundingMode.HALF_UP));
        return repository.saveAndFlush(settings);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
