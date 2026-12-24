package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Branch;
import com.samang.pos.pos_system.entity.Product;
import com.samang.pos.pos_system.entity.Sale;
import com.samang.pos.pos_system.entity.SerialStatus;
import com.samang.pos.pos_system.entity.SerialUnit;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.SerialUnitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * IMEI and serial numbers of products that track them. A product may have units without a known number (stock from
 * before tracking was turned on, or received in a hurry); their number is then given when they are sold.
 */
@Component
@RequiredArgsConstructor
public class SerialKeeper {
    private final SerialUnitRepository repository;
    private final StockKeeper stock;

    public static List<String> clean(Collection<String> typed) {
        if (typed == null) {
            return List.of();
        }
        List<String> numbers = typed.stream().filter(Objects::nonNull).map(SerialKeeper::clean).filter(s -> !s.isEmpty()).toList();
        for (String number : numbers) {
            if (number.length() > 64) {
                throw new BadRequestException("%s is too long for an IMEI or serial number".formatted(number));
            }
        }
        if (new HashSet<>(numbers).size() != numbers.size()) {
            throw new BadRequestException("The same IMEI is in the list twice");
        }
        return numbers;
    }

    public static String clean(String number) {
        return number.replaceAll("[\\s,]", "").toUpperCase();
    }

    public static String join(List<String> numbers) {
        if (numbers.isEmpty()) {
            return null;
        }
        String joined = String.join(",", numbers);
        if (joined.length() > 4000) {
            throw new BadRequestException("Too many IMEI numbers on one line; split it over two sales");
        }
        return joined;
    }

    public static List<String> split(String joined) {
        return joined == null || joined.isEmpty() ? List.of() : List.of(joined.split(","));
    }

    /** Units on the shelf in this branch whose number isn't known yet. */
    public int unknown(Product product, Branch branch) {
        return stock.units(product, branch)
                - (int) repository.countByProductIdAndStatusAndBranchId(product.getId(), SerialStatus.IN_STOCK, branch.getId());
    }

    /** Checks the numbers for a line, before stock is taken. Returns them cleaned. */
    public List<String> forSale(Product product, int units, Collection<String> typed, Branch branch) {
        List<String> numbers = clean(typed);
        if (!product.isTracksSerial()) {
            return List.of();
        }
        if (numbers.size() != units) {
            throw new BadRequestException("%s needs an IMEI for each unit: %d given for %d".formatted(product.getName(), numbers.size(), units));
        }
        int unregistered = 0;
        for (String number : numbers) {
            SerialUnit unit = repository.findBySerialNumber(number).orElse(null);
            if (unit == null) {
                unregistered++;
            } else {
                requireOnShelf(unit, product, branch);
            }
        }
        if (unregistered > unknown(product, branch)) {
            throw new BadRequestException("That IMEI isn't in stock for %s. Check it, or add it in Inventory first".formatted(product.getName()));
        }
        return numbers;
    }

    private static void requireOnShelf(SerialUnit unit, Product product, Branch branch) {
        if (!unit.getProduct().getId().equals(product.getId())) {
            throw new BadRequestException("IMEI %s belongs to %s".formatted(unit.getSerialNumber(), unit.getProduct().getName()));
        }
        if (unit.getStatus() != SerialStatus.IN_STOCK) {
            throw new BadRequestException("IMEI %s is not in stock".formatted(unit.getSerialNumber()));
        }
        if (unit.getBranch() != null && !unit.getBranch().getId().equals(branch.getId())) {
            throw new BadRequestException("IMEI %s is at %s".formatted(unit.getSerialNumber(), unit.getBranch().getName()));
        }
    }

    public void sold(Product product, List<String> numbers, Sale sale, Branch branch, LocalDate warrantyUntil) {
        for (String number : numbers) {
            SerialUnit unit = repository.findBySerialNumber(number).orElseGet(() -> create(product, number));
            unit.setStatus(SerialStatus.SOLD);
            unit.setBranch(branch);
            unit.setSale(sale);
            unit.setWarrantyUntil(warrantyUntil);
            repository.save(unit);
        }
    }

    /** Puts returned phones back on the shelf. All numbers are known when every remaining unit comes back. */
    public List<String> returned(Product product, int units, Collection<String> typed, Sale sale, Branch branch) {
        List<SerialUnit> onSale = repository.findBySaleIdAndProductIdAndStatus(sale.getId(), product.getId(), SerialStatus.SOLD);
        if (onSale.isEmpty()) {
            return List.of();
        }
        List<String> numbers = clean(typed);
        if (numbers.isEmpty() && onSale.size() == units) {
            numbers = onSale.stream().map(SerialUnit::getSerialNumber).toList();
        }
        if (numbers.size() != units) {
            throw new BadRequestException("Choose the IMEI of each %s that came back".formatted(product.getName()));
        }
        Map<String, SerialUnit> byNumber = onSale.stream().collect(Collectors.toMap(SerialUnit::getSerialNumber, u -> u));
        for (String number : numbers) {
            SerialUnit unit = byNumber.get(number);
            if (unit == null) {
                throw new BadRequestException("IMEI %s wasn't sold on this sale".formatted(number));
            }
            putOnShelf(unit, branch);
        }
        return numbers;
    }

    /** Numbers of units just added to stock, or of units already there whose number wasn't known. */
    public void add(Product product, Collection<String> typed, Branch branch) {
        List<String> numbers = clean(typed);
        if (numbers.isEmpty()) {
            return;
        }
        if (!product.isTracksSerial()) {
            throw new BadRequestException("Turn on IMEI tracking for %s first".formatted(product.getName()));
        }
        int room = unknown(product, branch);
        if (numbers.size() > room) {
            throw new BadRequestException("%d numbers for %d units of %s without one".formatted(numbers.size(), room, product.getName()));
        }
        for (String number : numbers) {
            SerialUnit unit = repository.findBySerialNumber(number).orElseGet(() -> create(product, number));
            if (!unit.getProduct().getId().equals(product.getId())) {
                throw new BadRequestException("IMEI %s belongs to %s".formatted(number, unit.getProduct().getName()));
            }
            if (unit.getId() != null && unit.getStatus() == SerialStatus.IN_STOCK) {
                throw new BadRequestException("IMEI %s is already in stock".formatted(number));
            }
            putOnShelf(unit, branch);
        }
    }

    /** After stock was taken away by hand or moved: these are the ones that left. */
    public void takenAway(Product product, Collection<String> typed, Branch from, Branch to) {
        if (!product.isTracksSerial()) {
            return;
        }
        for (String number : clean(typed)) {
            SerialUnit unit = repository.findBySerialNumber(number)
                    .orElseThrow(() -> new BadRequestException("IMEI %s isn't in stock".formatted(number)));
            requireOnShelf(unit, product, from);
            if (to == null) {
                unit.setStatus(SerialStatus.REMOVED);
            } else {
                unit.setBranch(to);
            }
            repository.saveAndFlush(unit);
        }
        if (unknown(product, from) < 0) {
            throw new BadRequestException("Give the IMEI of each %s that leaves".formatted(product.getName()));
        }
    }

    private static SerialUnit create(Product product, String number) {
        SerialUnit unit = new SerialUnit();
        unit.setProduct(product);
        unit.setSerialNumber(number);
        return unit;
    }

    private void putOnShelf(SerialUnit unit, Branch branch) {
        unit.setStatus(SerialStatus.IN_STOCK);
        unit.setBranch(branch);
        unit.setSale(null);
        unit.setWarrantyUntil(null);
        repository.saveAndFlush(unit);
    }
}
