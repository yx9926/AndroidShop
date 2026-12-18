package com.example.mall.exception;

import com.example.mall.common.Result;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.server.ResponseStatusException;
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
        if (ex instanceof org.springframework.dao.OptimisticLockingFailureException)
            return ResponseEntity.status(409).body(new Result<>(409, "数据已变化，请刷新后重试", null));
        String reason = ex instanceof ResponseStatusException e ? e.getReason() : null;
        if (code >= 500 && reason == null) LoggerFactory.getLogger(getClass()).error("请求失败", ex);
        String message = switch (code) {
            case 401 -> reason != null ? reason : "管理密钥无效";
            case 502, 503 -> reason != null ? reason : "服务暂不可用";
            case 413 -> "封面不能超过 3 MB";
            case 404 -> "资源不存在";
            case 400, 409 -> reason != null ? reason : "请求参数有误";
            default -> "请求失败，请稍后再试";
        };
        return ResponseEntity.status(code).body(new Result<>(code, message, null));
    }
}
