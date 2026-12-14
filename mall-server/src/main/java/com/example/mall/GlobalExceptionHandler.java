package com.example.mall;

import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.ErrorResponse;
import org.springframework.http.ResponseEntity;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(Exception.class)
    ResponseEntity<Result<Void>> handle(Exception ex) {
        int code = ex instanceof ErrorResponse e ? e.getStatusCode().value() : 500;
        if (code >= 500) LoggerFactory.getLogger(getClass()).error("请求失败", ex);
        String message = switch (code) {
            case 404 -> "资源不存在";
            case 400 -> "请求参数有误";
            default -> "请求失败，请稍后再试";
        };
        return ResponseEntity.status(code).body(new Result<>(code, message, null));
    }
}
