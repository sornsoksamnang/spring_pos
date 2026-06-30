package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ModelDTO;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.mapper.ModelMapper;
import com.samang.pos.pos_system.service.ModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@RequestMapping("/models")
public class ModelController {
    private final ModelService modelService;
    private final ModelMapper modelMapper;

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<?> createModel(@RequestBody ModelDTO modelDTO){
        Model model = modelService.save(modelMapper.toModel(modelDTO));
        return ResponseEntity.ok(model);
    }
}
