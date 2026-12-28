package com.sixdegrees.entity.file;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Internal projection. Only FileMetadata maps it to a public response. */
@Getter
@Setter
public class FileRecord extends FileInfo {
    private String storageKey;
    private long fileSize;
    private int fileStatus;
    private long fileView;
    private long fileDownload;
    private Instant createTime;
    private Instant updateTime;
}
