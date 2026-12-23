package com.samang.pos.pos_system.exception;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;



@ControllerAdvice
public class GlobalException {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<?> handleApiException(ApiException e){
        ErrorRespone errorRespone = new ErrorRespone(e.getStatus(), e.getMessage());
        return ResponseEntity.
        status(e.getStatus())
        .body(errorRespone);

    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationException(MethodArgumentNotValidException e){
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("Validation failed");
        ErrorRespone errorRespone = new ErrorRespone(HttpStatus.BAD_REQUEST, message);
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(errorRespone);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> handleTooLarge(MaxUploadSizeExceededException e){
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(new ErrorRespone(HttpStatus.CONTENT_TOO_LARGE, "The picture must be 2 MB or smaller"));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<?> handleMissingPart(MissingServletRequestPartException e){
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorRespone(HttpStatus.BAD_REQUEST, "Choose a picture to upload"));
    }

    /** Broken JSON, or a value that isn't one of the choices (an unknown payment method, letters in a price). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorRespone> handleUnreadable(HttpMessageNotReadableException e){
        return ResponseEntity.badRequest()
                .body(new ErrorRespone(HttpStatus.BAD_REQUEST, "The request couldn't be read. Check the values and try again."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorRespone> handleWrongType(MethodArgumentTypeMismatchException e){
        return ResponseEntity.badRequest()
                .body(new ErrorRespone(HttpStatus.BAD_REQUEST, "[%s] is not a valid %s".formatted(e.getValue(), e.getName())));
    }
}
