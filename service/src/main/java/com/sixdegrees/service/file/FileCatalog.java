package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileBasic;
import com.sixdegrees.entity.file.FileInfo;
import com.sixdegrees.entity.file.FileRecord;
import com.sixdegrees.repository.file.FileReferences;
import com.sixdegrees.repository.file.FileRepository;
import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.request.FileEditRequest;
import com.sixdegrees.sdk.response.FileInfoResponse;
import com.sixdegrees.sdk.response.FileUploadResponse;
import com.sixdegrees.sdk.service.FileManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.sixdegrees.entity.file.FileBasic.*;
import static com.sixdegrees.sdk.exception.FileOperationException.conflict;

@Service
@RequiredArgsConstructor
public class FileCatalog implements FileManagementService {
    private final FileRepository files;
    private final FileReferences references;
    private final FileAccessPolicy access;
    private final FileFinalizeService tasks;

    @Transactional
    public FileUploadResponse register(FileInfo info, FileStorageService.Staged staged) {
        FileBasic previous = files.findHash(staged.getHash());
        if (previous != null) {
            if (previous.getFileStatus() != FAILED) throw conflict("文件内容已存在，无需重复上传");
            FileBasic locked = files.lock(previous.getFileId());
            if (locked == null || locked.getFileStatus() != FAILED) throw conflict("文件状态已变化，请刷新后重试");
            archive(locked);
        }
        FileBasic basic = new FileBasic();
        basic.setFileSize(staged.getSize());
        basic.setFileHash(staged.getHash());
        basic.setFileUrl(staged.getKey());
        files.insert(basic, info);
        long id = basic.getFileId();
        tasks.afterCommit(() -> tasks.finish(id, staged.getKey()));
        return new FileUploadResponse(id, info.getFileName(), PENDING, files.find(id).getCreateTime());
    }

    @Override
    @Transactional
    public FileInfoResponse edit(String account, FileEditRequest request) {
        long owner = access.actor(account);
        long id = request.getFileId();
        FileBasic row = lockOwned(owner, id);
        if (row.getFileStatus() != READY) {
            throw conflict(row.getFileStatus() == PENDING ? "文件尚未上传完成，暂不可编辑" : "文件上传失败，暂不可编辑");
        }
        FileInfo changes = FileMetadata.fields(owner, request);
        changes.setFileId(id);
        files.update(changes);
        return FileMetadata.response(files.details(id));
    }

    @Override
    @Transactional
    public void delete(String account, long fileId) {
        archive(lockOwned(access.actor(account), fileId));
    }

    private FileBasic lockOwned(long owner, long id) {
        FileBasic basic = files.lock(id);
        if (basic == null) throw new FileOperationException(ResultCode.NOT_FOUND, "文件不存在");
        FileRecord details = files.details(id);
        access.requireOwner(owner, details);
        return basic;
    }

    private void archive(FileBasic row) {
        String blocked = "文件存在交易、评论或标签引用，无法删除";
        if (references.exists(row.getFileId())) throw conflict(blocked);
        try {
            files.archive(row);
        } catch (DataIntegrityViolationException e) {
            throw conflict(blocked);
        }
        tasks.afterCommit(() -> tasks.remove(row.getFileUrl()));
    }
}
