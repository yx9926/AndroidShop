package com.example.mall.exception;

import com.example.mall.common.Result;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(Exception.class)
    ResponseEntity<Result<Void>> handle(Exception ex) {
        int code = ex instanceof ErrorResponse e ? e.getStatusCode().value() : 500;
        if (ex instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || ex instanceof org.springframework.web.method.annotation.MethodArgumentTypeMismatchException) {
            code = 400;
        }
        if (code >= 500) LoggerFactory.getLogger(getClass()).error("请求失败", ex);
        String message = switch (code) {
            case 401 -> ex instanceof org.springframework.web.server.ResponseStatusException e
                    && e.getReason() != null ? e.getReason() : "管理密钥无效";
            case 503 -> "尚未设置 MALL_ADMIN_KEY，请配置后重启服务";
            case 413 -> "封面不能超过 3 MB";
            case 404 -> "资源不存在";
            case 400, 409 -> ex instanceof org.springframework.web.server.ResponseStatusException e ? e.getReason() : "请求参数有误";
            default -> "请求失败，请稍后再试";
        };
        return ResponseEntity.status(code).body(new Result<>(code, message, null));
    }
}
