package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.ColorRepository;
import com.samang.pos.pos_system.service.ColorService;
import com.samang.pos.pos_system.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ColorServiceImpl implements ColorService {

    private final ColorRepository colorRepository;

    @Override
    public Color createColor(Color color) {
        if (color.getName() == null || color.getName().isBlank()) {
            throw new BadRequestException("Color name can not be blank");
        }
        color.setId(null);
        color.setName(color.getName().trim());
        return colorRepository.save(color);
    }

    @Override
    public List<Color> getAll() {
        return colorRepository.findAll(Sort.by("name"));
    }

    @Override
    public Color getColorById(Long id) {
        return colorRepository.findById(id)
                .orElseThrow(() -> new ResponeNotFoundException("Color", id));
    }
}
