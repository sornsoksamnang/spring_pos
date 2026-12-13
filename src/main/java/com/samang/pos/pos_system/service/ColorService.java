package com.samang.pos.pos_system.service;

import java.util.List;

import com.samang.pos.pos_system.entity.Color;

public interface ColorService {
    Color createColor (Color color);
    Color getColorById(Long id);

    List<Color> getAll();

}
