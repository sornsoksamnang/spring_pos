package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.util.Texts;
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
    private final ActivityLog activity;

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
        settings.setAddress(Texts.blankToNull(dto.address()));
        settings.setPhone(Texts.blankToNull(dto.phone()));
        settings.setReceiptFooter(Texts.blankToNull(dto.receiptFooter()));
        settings.setTaxRate(dto.taxRate().setScale(2, RoundingMode.HALF_UP));
        settings.setExchangeRate(dto.exchangeRate().setScale(2, RoundingMode.HALF_UP));
        if (dto.maxCashierDiscount() != null) {
            settings.setMaxCashierDiscount(dto.maxCashierDiscount().setScale(2, RoundingMode.HALF_UP));
        }
        if (dto.pointsPerDollar() != null) {
            settings.setPointsPerDollar(dto.pointsPerDollar().setScale(2, RoundingMode.HALF_UP));
        }
        if (dto.pointValue() != null) {
            settings.setPointValue(dto.pointValue().setScale(4, RoundingMode.HALF_UP));
        }
        activity.record("SETTINGS_CHANGED", "VAT %s%%, rate %s, cashier discount %s%%, points per dollar %s".formatted(settings.getTaxRate(),
                settings.getExchangeRate(), settings.getMaxCashierDiscount(), settings.getPointsPerDollar()));
        return repository.saveAndFlush(settings);
    }
}
