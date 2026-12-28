package com.sixdegrees.sdk.response;

import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class FileInfoResponse {
    Long fileId;
    String fileName;
    String description;
    long fileSize;
    int fileStatus;
    int permission;
    BigDecimal filePrice;
    Long ownerId;
    long fileView;
    long fileDownload;
    Instant createTime;
    Instant updateTime;
    boolean playable;
}
