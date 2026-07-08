package com.samang.pos.pos_system.serviceImpl;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.repository.ModelRepository;
import com.samang.pos.pos_system.service.ModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@RequiredArgsConstructor
@Service
public class ModelServiceImpl implements ModelService {
    private final ModelRepository modelRepository;

    @Override
    public Model save(Model model){
        return modelRepository.save(model);
    }

    @Override
    public List<Model> getByBrand(Integer brandId){
        return modelRepository.findByBrandId(brandId);
    }
}
