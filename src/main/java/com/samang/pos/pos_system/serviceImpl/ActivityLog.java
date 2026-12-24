package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.ActivityEntry;
import com.samang.pos.pos_system.repository.ActivityEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;


/** Writes down who did something that matters. Part of the caller's transaction: if that fails, so does the entry. */
@Component
@RequiredArgsConstructor
public class ActivityLog {
    private final ActivityEntryRepository repository;

    public void record(String action, String detail) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        recordFor(auth == null ? null : auth.getName(), action, detail);
    }

    public void recordFor(String username, String action, String detail) {
        ActivityEntry entry = new ActivityEntry();
        entry.setUsername(username);
        entry.setAction(action);
        entry.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        repository.save(entry);
    }
}
