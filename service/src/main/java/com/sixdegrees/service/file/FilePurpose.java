package com.sixdegrees.service.file;

import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FilePurpose {
    PLAY("file-play", "播放"),
    DOWNLOAD("file-download", "下载");

    private final String claim;
    private final String action;

    public FileOperationException invalid() {
        return new FileOperationException(ResultCode.UNAUTHORIZED, action + "凭证无效或已过期");
    }
}
