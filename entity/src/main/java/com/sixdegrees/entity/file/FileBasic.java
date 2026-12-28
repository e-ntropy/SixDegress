package com.sixdegrees.entity.file;

import lombok.Data;

import java.time.Instant;

@Data
public class FileBasic {
    public static final int PENDING = 0;
    public static final int READY = 1;
    public static final int FAILED = 2;

    private Long fileId;
    private String fileUrl;
    private String fileHash;
    private long fileSize;
    private int fileStatus;
    private Instant createTime;
}
