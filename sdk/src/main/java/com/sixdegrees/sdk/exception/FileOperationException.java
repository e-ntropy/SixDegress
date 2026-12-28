package com.sixdegrees.sdk.exception;

import com.sixdegrees.sdk.enums.ResultCode;
import lombok.Getter;

@Getter
public class FileOperationException extends RuntimeException {
    private final ResultCode resultCode;

    public FileOperationException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    public static FileOperationException conflict(String message) {
        return new FileOperationException(ResultCode.CONFLICT, message);
    }
}
