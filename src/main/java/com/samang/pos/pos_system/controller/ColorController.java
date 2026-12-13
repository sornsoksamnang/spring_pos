package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.entity.Color;
import com.samang.pos.pos_system.service.ColorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("colors")
public class ColorController {
    private final ColorService colorService;

    @GetMapping
    public ResponseEntity<List<Color>> list() {
        return ResponseEntity.ok(colorService.getAll());
    }

    /** Admin only (see SecurityConfig). Body: {"name": "Black"} */
    @PostMapping
    public ResponseEntity<Color> create(@RequestBody Color color) {
        return ResponseEntity.status(HttpStatus.CREATED).body(colorService.createColor(color));
    }
}
