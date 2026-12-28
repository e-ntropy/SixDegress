package com.sixdegrees.entity.file;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Joined metadata projection. No storage key or content hash. */
@Getter
@Setter
public class FileRecord extends FileInfo {
    private long fileSize;
    private int fileStatus;
    private long fileView;
    private long fileDownload;
    private Instant createTime;
    private Instant updateTime;
}
