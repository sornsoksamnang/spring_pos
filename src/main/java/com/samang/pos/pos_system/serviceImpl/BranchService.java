package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.BranchDTO;
import com.samang.pos.pos_system.dto.BranchUnitsDTO;
import com.samang.pos.pos_system.dto.ProductSoldDTO;
import com.samang.pos.pos_system.dto.StockCountDTO;
import com.samang.pos.pos_system.dto.StockCountResultDTO;
import com.samang.pos.pos_system.dto.TransferDTO;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.entity.MovementType;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.BranchRepository;
import com.samang.pos.pos_system.repository.BranchStockRepository;
import com.samang.pos.pos_system.repository.ProductRepository;
import com.samang.pos.pos_system.util.Texts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Branches, moving stock between them, and counting it. */
@Service
@RequiredArgsConstructor
@Transactional
public class BranchService {
    private final BranchRepository repository;
    private final BranchStockRepository stockRepository;
    private final Branches branches;
    private final StockKeeper stock;
    private final SerialKeeper serials;
    private final ProductRepository productRepository;
    private final ActivityLog activity;

    public List<BranchDTO> list() {
        branches.main();
        return repository.findAllByOrderByMainDescNameAsc().stream().map(BranchDTO::from).toList();
    }

    public BranchDTO save(Long id, BranchDTO dto) {
        Branch branch = id == null ? new Branch() : repository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Branch", id));
        String name = dto.name().trim();
        if (!name.equalsIgnoreCase(branch.getName()) && repository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("There is already a branch called %s".formatted(name));
        }
        boolean active = dto.active() == null || dto.active();
        if (!active && branch.isMain()) {
            throw new BadRequestException("The main branch can't be closed");
        }
        if (!active && id != null && stockRepository.findAll().stream().anyMatch(s -> s.getBranch().getId().equals(id) && s.getUnits() > 0)) {
            throw new BadRequestException("Move the stock out of %s before closing it".formatted(name));
        }
        branch.setName(name);
        branch.setAddress(Texts.blankToNull(dto.address()));
        branch.setPhone(Texts.blankToNull(dto.phone()));
        branch.setActive(active);
        return BranchDTO.from(repository.save(branch));
    }

    public List<BranchUnitsDTO> unitsOf(Long productId) {
        Product product = productRepository.findById(productId).orElseThrow(() -> new ResponeNotFoundException("Product", productId));
        branches.main();
        return repository.findAllByOrderByMainDescNameAsc().stream()
                .map(b -> new BranchUnitsDTO(b.getId(), b.getName(), stock.units(product, b))).toList();
    }

    public void transfer(TransferDTO dto, AppUser user) {
        if (dto.fromBranchId().equals(dto.toBranchId())) {
            throw new BadRequestException("Choose two different branches");
        }
        Branch from = branches.open(dto.fromBranchId());
        Branch to = branches.open(dto.toBranchId());
        String note = Texts.blankToNull(dto.note());
        Map<Long, Product> products = stock.lock(dto.lines().stream().map(ProductSoldDTO::getProductId).collect(Collectors.toSet()));
        for (ProductSoldDTO line : dto.lines()) {
            Product product = products.get(line.getProductId());
            if (product == null) {
                throw new ResponeNotFoundException("Product", line.getProductId());
            }
            List<String> numbers = SerialKeeper.clean(line.getSerials());
            if (numbers.size() > line.getNumberOfUnit()) {
                throw new BadRequestException("More IMEI numbers than units of %s".formatted(product.getName()));
            }
            stock.transfer(product, from, to, line.getNumberOfUnit(), user, note == null ? "" : ". " + note);
            serials.takenAway(product, numbers, from, to);
            activity.record("STOCK_MOVED", "%d x %s from %s to %s".formatted(line.getNumberOfUnit(), product.getName(), from.getName(), to.getName()));
        }
    }

    public List<StockCountResultDTO> count(StockCountDTO dto, AppUser user) {
        Branch branch = branches.of(user);
        String note = Texts.blankToNull(dto.note());
        Map<Long, Product> products = stock.lock(dto.lines().stream().map(StockCountDTO.Line::productId).collect(Collectors.toSet()));
        if (products.size() != dto.lines().size()) {
            throw new BadRequestException("Each product can be counted once, and must exist");
        }
        List<StockCountResultDTO> results = new ArrayList<>();
        for (StockCountDTO.Line line : dto.lines()) {
            Product product = products.get(line.productId());
            int expected = stock.units(product, branch);
            int difference = line.counted() - expected;
            if (difference != 0) {
                stock.change(product, branch, difference, MovementType.ADJUSTED, user, "Stock count" + (note == null ? "" : ": " + note), null);
                if (difference > 0) {
                    serials.add(product, line.serials(), branch);
                } else {
                    serials.takenAway(product, line.serials(), branch, null);
                }
            }
            results.add(new StockCountResultDTO(product.getId(), product.getName(), expected, line.counted(), difference));
        }
        activity.record("STOCK_COUNT", "%d products, %d different".formatted(results.size(), results.stream().filter(r -> r.difference() != 0).count()));
        return results;
    }
}
