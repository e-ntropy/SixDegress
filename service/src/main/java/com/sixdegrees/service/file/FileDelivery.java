package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileAccessRecord;
import com.sixdegrees.entity.file.FileBasic;
import com.sixdegrees.repository.UserLoginRepository;
import com.sixdegrees.repository.file.FileRepository;
import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.response.FileStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.NoSuchFileException;

@Component
@RequiredArgsConstructor
class FileDelivery {
    private final FileRepository files;
    private final UserLoginRepository accounts;
    private final FileAccessPolicy policy;
    private final FileAccessTicketService tickets;
    private final FileStorageService storage;

    FileAccessTicketService.Ticket issue(String account, long fileId, FilePurpose purpose) {
        long viewer = policy.actor(account);
        FileAccessRecord file = resolve(viewer, fileId, purpose);
        try {
            storage.requireContent(file.getStorageKey());
            return tickets.issue(viewer, fileId, purpose);
        } catch (IOException e) {
            throw storageError(e);
        }
    }

    FileStream open(long fileId, String token, FilePurpose purpose) {
        long viewer = tickets.verify(token, fileId, purpose);
        if (!accounts.isActive(viewer)) throw purpose.invalid();
        FileAccessRecord file = resolve(viewer, fileId, purpose);
        String type = purpose == FilePurpose.PLAY
                ? VideoFormat.contentType(file.getStorageKey()) : "application/octet-stream";
        try {
            return new FileStream(file.getFileName(), type, storage.open(file.getStorageKey()));
        } catch (IOException e) {
            throw storageError(e);
        }
    }

    private FileAccessRecord resolve(long viewer, long fileId, FilePurpose purpose) {
        FileAccessRecord file = files.access(fileId, viewer);
        if (file == null) throw new FileOperationException(ResultCode.NOT_FOUND, "文件不存在");
        if (file.getFileStatus() != FileBasic.READY) {
            String status = file.getFileStatus() == FileBasic.PENDING ? "文件尚未上传完成" : "文件上传失败";
            throw FileOperationException.conflict(status + "，暂不可" + purpose.getAction());
        }
        policy.requireAccess(viewer, file, purpose);
        if (purpose == FilePurpose.PLAY && VideoFormat.contentType(file.getStorageKey()) == null) {
            throw new FileOperationException(ResultCode.BAD_REQUEST, "该文件格式暂不支持在线播放");
        }
        return file;
    }

    private FileOperationException storageError(IOException e) {
        return e instanceof NoSuchFileException
                ? new FileOperationException(ResultCode.NOT_FOUND, "文件内容不存在")
                : new FileOperationException(ResultCode.INTERNAL_ERROR, "读取文件失败，请稍后重试");
    }
}
