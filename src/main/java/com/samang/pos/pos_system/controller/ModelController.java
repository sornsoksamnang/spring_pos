package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ModelDTO;
import com.samang.pos.pos_system.dto.ModelRequestDTO;
import com.samang.pos.pos_system.entity.Model;
import com.samang.pos.pos_system.service.ModelService;
import jakarta.validation.groups.Default;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Models of a brand, such as "Galaxy S25" under Samsung. Admin only (see SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/models")
public class ModelController {
    private final ModelService modelService;

    @PostMapping
    public ResponseEntity<ModelDTO> createModel(
            @Validated({Default.class, ModelRequestDTO.Create.class}) @RequestBody ModelRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDTO(modelService.create(request.brandId(), request.name())));
    }

    @PutMapping("{modelId}")
    public ResponseEntity<ModelDTO> renameModel(@PathVariable("modelId") Long modelId,
                                                @Validated @RequestBody ModelRequestDTO request) {
        return ResponseEntity.ok(toDTO(modelService.rename(modelId, request.name())));
    }

    private static ModelDTO toDTO(Model model) {
        ModelDTO dto = new ModelDTO();
        dto.setId(model.getId());
        dto.setBrandId(model.getBrand().getId());
        dto.setName(model.getName());
        return dto;
    }
}
