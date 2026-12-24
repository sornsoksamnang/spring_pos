package com.samang.pos.pos_system.serviceImpl;

import com.samang.pos.pos_system.dto.CustomerDTO;
import com.samang.pos.pos_system.dto.CustomerRequestDTO;
import com.samang.pos.pos_system.entity.Customer;
import com.samang.pos.pos_system.exception.BadRequestException;
import com.samang.pos.pos_system.exception.ResponeNotFoundException;
import com.samang.pos.pos_system.repository.CustomerRepository;
import com.samang.pos.pos_system.repository.SaleRepository;
import com.samang.pos.pos_system.service.CustomerService;
import com.samang.pos.pos_system.util.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {
    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;

    private record Stats(long visits, BigDecimal spent, LocalDateTime lastVisit) {
        static final Stats NONE = new Stats(0, Money.usd(BigDecimal.ZERO), null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerDTO> search(String query, Pageable pageable) {
        Specification<Customer> spec = (root, q, cb) -> {
            if (query == null || query.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + query.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            return cb.or(cb.like(cb.lower(root.get("name")), like, '\\'), cb.like(root.get("phone"), like, '\\'));
        };
        Page<Customer> page = customerRepository.findAll(spec,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("name").and(Sort.by("id"))));
        Map<Long, Stats> stats = stats(page.map(Customer::getId).getContent());
        return page.map(c -> toDTO(c, stats.getOrDefault(c.getId(), Stats.NONE)));
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerDTO get(Long customerId) {
        Customer customer = find(customerId);
        return toDTO(customer, stats(List.of(customerId)).getOrDefault(customerId, Stats.NONE));
    }

    @Override
    @Transactional
    public CustomerDTO create(CustomerRequestDTO dto) {
        Customer customer = new Customer();
        apply(customer, dto);
        return toDTO(customerRepository.save(customer), Stats.NONE);
    }

    @Override
    @Transactional
    public CustomerDTO update(Long customerId, CustomerRequestDTO dto) {
        Customer customer = find(customerId);
        apply(customer, dto);
        customerRepository.save(customer);
        return get(customerId);
    }

    private Customer find(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new ResponeNotFoundException("Customer", id));
    }

    private void apply(Customer customer, CustomerRequestDTO dto) {
        String phone = dto.phone() == null ? "" : dto.phone().replaceAll("[\\s-]", "");
        if (phone.isEmpty()) {
            phone = null;
        } else {
            customerRepository.findByPhone(phone)
                    .filter(other -> !other.getId().equals(customer.getId()))
                    .ifPresent(other -> {
                        throw new BadRequestException("%s already has the phone number %s".formatted(other.getName(), dto.phone().trim()));
                    });
        }
        customer.setName(dto.name().trim());
        customer.setPhone(phone);
    }

    private Map<Long, Stats> stats(List<Long> ids) {
        Map<Long, Stats> stats = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : saleRepository.customerStats(ids)) {
                stats.put((Long) row[0], new Stats(((Number) row[1]).longValue(),
                        Money.usd(new BigDecimal(row[2].toString())), (LocalDateTime) row[3]));
            }
        }
        return stats;
    }

    private static CustomerDTO toDTO(Customer c, Stats s) {
        return new CustomerDTO(c.getId(), c.getName(), c.getPhone(), c.getCreatedAt(), s.visits(), s.spent(), s.lastVisit(), c.getPoints());
    }
}
