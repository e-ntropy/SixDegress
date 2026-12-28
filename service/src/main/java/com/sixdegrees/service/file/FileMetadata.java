package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileBasic;
import com.sixdegrees.entity.file.FileInfo;
import com.sixdegrees.entity.file.FileRecord;
import com.sixdegrees.sdk.request.FileMetadataRequest;
import com.sixdegrees.sdk.response.FileInfoResponse;

final class FileMetadata {
    private FileMetadata() {}

    static FileInfo fields(long owner, FileMetadataRequest request) {
        FileInfo info = new FileInfo();
        info.setOwnerId(owner);
        info.setFileName(request.getFileName());
        info.setDescription(request.getDescription());
        info.setPermission(request.getPermission());
        info.setFilePrice(request.getFilePrice());
        return info;
    }

    static FileInfoResponse response(FileRecord row) {
        return new FileInfoResponse(row.getFileId(), row.getFileName(), row.getDescription(),
                row.getFileSize(), row.getFileStatus(), row.getPermission(), row.getFilePrice(),
                row.getOwnerId(), row.getFileView(), row.getFileDownload(),
                row.getCreateTime(), row.getUpdateTime(),
                row.getFileStatus() == FileBasic.READY
                        && VideoFormat.contentType(row.getStorageKey()) != null);
    }
}
