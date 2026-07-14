package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.Model;

import java.util.List;

public interface ModelService {
    Model save(Model model);
    List<Model> getByBrand(Long brandIb);
    Model getModelById(Long id);
}
