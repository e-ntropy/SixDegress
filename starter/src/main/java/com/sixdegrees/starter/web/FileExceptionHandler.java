package com.sixdegrees.starter.web;

import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.result.Result;
import com.sixdegrees.web.controller.FileController;
import com.sixdegrees.web.controller.FileDownloadController;
import com.sixdegrees.web.controller.FilePlaybackController;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Order(0)
@RestControllerAdvice(assignableTypes = {FileController.class, FilePlaybackController.class, FileDownloadController.class})
public class FileExceptionHandler {
    @ExceptionHandler(FileOperationException.class)
    public ResponseEntity<Result<?>> file(FileOperationException e) {
        return error(e.getResultCode(), e.getMessage());
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<?>> invalid(BindException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(),
                f.isBindingFailure() ? "参数格式错误" : f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Result.error(ResultCode.BAD_REQUEST, "请求参数校验失败", fields));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<?>> path() {
        return error(ResultCode.BAD_REQUEST, "参数格式错误");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<?>> json() {
        return error(ResultCode.BAD_REQUEST, "请求体格式错误");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Result<?>> multipart(MultipartException e) {
        return error(ResultCode.BAD_REQUEST, e instanceof MaxUploadSizeExceededException
                ? "文件大小不能超过 200MB，无法上传" : "请求参数错误");
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Result<?>> concurrent() {
        return error(ResultCode.CONFLICT, "文件状态已变化，请刷新后重试");
    }

    @ExceptionHandler({DataAccessException.class, IOException.class})
    public ResponseEntity<Result<?>> failed(Exception e) {
        log.error("文件操作异常: {}", e.getClass().getSimpleName());
        return error(ResultCode.INTERNAL_ERROR, "操作失败，请稍后重试");
    }

    private ResponseEntity<Result<?>> error(ResultCode code, String message) {
        return ResponseEntity.status(code.getCode()).body(Result.error(code, message, Collections.emptyMap()));
    }
}
