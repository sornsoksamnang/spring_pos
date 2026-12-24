package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.entity.StoreSettings;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.util.Money;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Loyalty points: earned on what a customer pays, spent as a discount, and put right again by refunds. */
@Component
@RequiredArgsConstructor
public class Points {
    private final CustomerRepository repository;
    private final EntityManager entityManager;

    public Customer lock(Customer customer) {
        repository.findByIdForUpdate(customer.getId());
        entityManager.refresh(customer);
        return customer;
    }

    /** What the points take off, never more than is left to pay. */
    public BigDecimal redeem(Customer customer, int points, BigDecimal leftToPay, StoreSettings settings) {
        if (points == 0) {
            return Money.usd(BigDecimal.ZERO);
        }
        if (customer == null) {
            throw new BadRequestException("Add the customer to use their points");
        }
        if (settings.getPointsPerDollar().signum() == 0) {
            throw new BadRequestException("Points are turned off in Settings");
        }
        if (points > customer.getPoints()) {
            throw new BadRequestException("%s has %d points".formatted(customer.getName(), customer.getPoints()));
        }
        BigDecimal value = settings.getPointValue().multiply(BigDecimal.valueOf(points)).setScale(2, RoundingMode.DOWN);
        if (value.compareTo(leftToPay) > 0) {
            throw new BadRequestException("%d points are worth $%s, more than the $%s to pay".formatted(points, value, leftToPay));
        }
        return value;
    }

    public static int earned(BigDecimal total, StoreSettings settings) {
        return total.multiply(settings.getPointsPerDollar()).setScale(0, RoundingMode.DOWN).intValue();
    }

    /** A refund's part of the points on a sale; the last refund takes whatever is left. */
    public static int share(Integer all, int earlier, BigDecimal amount, BigDecimal total, boolean last) {
        int points = all == null ? 0 : all;
        if (last) {
            return points - earlier;
        }
        return total.signum() == 0 ? 0 : amount.multiply(BigDecimal.valueOf(points)).divide(total, 0, RoundingMode.DOWN).intValue();
    }
}
