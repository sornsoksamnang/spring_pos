package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.CustomerDTO;
import com.samang.pos.pos_system.dto.CustomerRequestDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerService {
    /** By name or phone, A to Z. */
    Page<CustomerDTO> search(String query, Pageable pageable);

    CustomerDTO get(Long customerId);

    CustomerDTO create(CustomerRequestDTO dto);

    CustomerDTO update(Long customerId, CustomerRequestDTO dto);
}
