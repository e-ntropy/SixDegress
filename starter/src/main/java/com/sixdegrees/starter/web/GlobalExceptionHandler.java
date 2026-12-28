package com.sixdegrees.starter.web;

import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.ForbiddenException;
import com.sixdegrees.sdk.exception.UserAlreadyExistsException;
import com.sixdegrees.sdk.result.Result;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Map<String, String>> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return Result.error(ResultCode.BAD_REQUEST, "请求参数校验失败", errors);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Map<String, Object>> handleBadRequest(IllegalArgumentException exception) {
        return Result.error(
                ResultCode.BAD_REQUEST,
                exception.getMessage(),
                Collections.<String, Object>emptyMap()
        );
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Map<String, Object>> handleUserConflict(UserAlreadyExistsException exception) {
        return Result.error(
                ResultCode.CONFLICT,
                exception.getMessage(),
                Collections.<String, Object>emptyMap()
        );
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Map<String, Object>> handleAuthentication(AuthenticationException exception) {
        return Result.error(
                ResultCode.UNAUTHORIZED,
                "用户ID或密码错误",
                Collections.<String, Object>emptyMap()
        );
    }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Map<String, Object>> handleForbidden(ForbiddenException exception) {
        return Result.error(
                ResultCode.FORBIDDEN,
                exception.getMessage(),
                Collections.<String, Object>emptyMap()
        );
    }

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public Result<Map<String, Object>> handleUnsupportedType() {
        return Result.error(ResultCode.UNSUPPORTED_MEDIA_TYPE, Collections.emptyMap());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Map<String, Object>> handleMaxUploadSize(MaxUploadSizeExceededException exception,
                                                        javax.servlet.http.HttpServletRequest request) {
        return Result.error(
                ResultCode.BAD_REQUEST,
                request.getRequestURI().endsWith("/api/file/uploadFile")
                        ? "文件大小不能超过 200MB，无法上传" : "上传文件大小超出限制",
                Collections.<String, Object>emptyMap()
        );
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Map<String, Object>> handleMissingRequestParameter(Exception exception) {
        return Result.error(
                ResultCode.BAD_REQUEST,
                "缺少必要的请求参数",
                Collections.<String, Object>emptyMap()
        );
    }
}
