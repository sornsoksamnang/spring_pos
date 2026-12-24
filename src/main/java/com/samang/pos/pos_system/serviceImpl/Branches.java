package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BranchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/** Which branch someone works in. People without one work in the main branch. */
@Component
@RequiredArgsConstructor
public class Branches {
    private final BranchRepository repository;

    @Transactional
    public Branch main() {
        return repository.findFirstByMainTrue().orElseGet(() -> {
            Branch branch = new Branch();
            branch.setName("Main shop");
            branch.setMain(true);
            return repository.save(branch);
        });
    }

    @Transactional
    public Branch of(AppUser user) {
        return user == null || user.getBranch() == null ? main() : user.getBranch();
    }

    @Transactional
    public Branch open(Long branchId) {
        Branch branch = repository.findById(branchId).orElseThrow(() -> new ResponeNotFoundException("Branch", branchId));
        if (!branch.isActive()) {
            throw new BadRequestException("%s is closed".formatted(branch.getName()));
        }
        return branch;
    }
}
