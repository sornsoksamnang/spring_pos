package com.samang.pos.pos_system.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;



@ControllerAdvice
public class GlobalException {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<?> handleApiException(ApiException e){
        ErrorRespone errorRespone = new ErrorRespone(e.getStatus(), e.getMessage());
        return ResponseEntity.
        status(e.getStatus())
        .body(errorRespone);

    }
}
