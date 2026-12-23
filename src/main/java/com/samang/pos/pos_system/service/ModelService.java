package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.entity.Model;

import java.util.List;

public interface ModelService {
    Model save(Model model);

    /** Adds a model to a brand; refuses a name the brand already has, whatever the case. */
    Model create(Long brandId, String name);

    /** Renames the model and every product made from it ("Galaxy S25 Black" follows "Galaxy S25"). */
    Model rename(Long modelId, String name);
    List<Model> getByBrand(Long brandIb);
    Model getModelById(Long id);
}
