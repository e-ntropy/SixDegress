package com.sixdegrees.sdk.response;

import lombok.Value;

import java.time.Instant;

@Value
public class FileUploadResponse {
    Long fileId;
    String fileName;
    int fileStatus;
    Instant createTime;
}
