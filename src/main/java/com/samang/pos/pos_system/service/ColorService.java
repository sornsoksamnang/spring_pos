package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.Color;

public interface ColorService {
    Color createColor (Color color);
    Color getColorById(Long id);

}
