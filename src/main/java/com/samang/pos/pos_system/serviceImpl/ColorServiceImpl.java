package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.service.ColorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ColorServiceImpl implements ColorService {

    private final ColorRepository colorRepository;

    @Override
    public Color createColor(Color color) {
        return null;
    }

    @Override
    public Color getColorById(Long id) {
        return colorRepository.findById(id)
                .orElseThrow(() -> new ResponeNotFoundException("Color", id));
    }
}
