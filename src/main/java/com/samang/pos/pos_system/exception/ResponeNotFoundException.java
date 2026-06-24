package com.samang.pos.pos_system.exception;
import org.springframework.http.HttpStatus;

public class ResponeNotFoundException extends ApiException {
    public ResponeNotFoundException(String responeName, Integer id) {
        super(HttpStatus.NOT_FOUND, String.format("%s with id %d not found", responeName, id));
    }
    
}
