package com.samang.pos.pos_system.exception;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;

import lombok.Data;

@Data
@RequiredArgsConstructor
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String message;
}
