package com.samang.pos.pos_system.repository;

import com.samang.pos.pos_system.entity.ActivityEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityEntryRepository extends JpaRepository<ActivityEntry, Long> {
    Page<ActivityEntry> findAllByOrderByIdDesc(Pageable pageable);
}
