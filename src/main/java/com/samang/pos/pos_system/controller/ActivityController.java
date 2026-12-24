package com.samang.pos.pos_system.controller;

import com.samang.pos.pos_system.dto.ActivityDTO;
import com.samang.pos.pos_system.dto.PageDTO;
import com.samang.pos.pos_system.repository.ActivityEntryRepository;
import com.samang.pos.pos_system.util.Pagination;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Admin only (see SecurityConfig): newest first. */
@RestController
@RequiredArgsConstructor
@RequestMapping("activity")
public class ActivityController {
    private final ActivityEntryRepository repository;

    @GetMapping
    public PageDTO list(@RequestParam(name = Pagination.PAGE_NUMBER, defaultValue = "1") int page,
                        @RequestParam(name = Pagination.PAGE_LIMIT, defaultValue = "50") int limit) {
        return new PageDTO(repository.findAllByOrderByIdDesc(Pagination.getPageable(page, Math.min(limit, 100)))
                .map(a -> new ActivityDTO(a.getId(), a.getUsername(), a.getAction(), a.getDetail(), a.getCreatedAt())));
    }
}
