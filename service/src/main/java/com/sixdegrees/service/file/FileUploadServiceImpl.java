package com.sixdegrees.service.file;

import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.exception.ForbiddenException;
import com.sixdegrees.sdk.request.FileUploadRequest;
import com.sixdegrees.sdk.response.FileUploadResponse;
import com.sixdegrees.sdk.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {
    private final FileAccessPolicy access;
    private final FileStorageService storage;
    private final FileCatalog catalog;
    private final FileFinalizeService tasks;

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public FileUploadResponse upload(String account, FileUploadRequest request, InputStream content) {
        long actor = access.actor(account);
        if (request.getUserId() != actor) throw new ForbiddenException("userId 与当前登录用户不一致");
        FileStorageService.Staged staged = storage.stage(content, request.getFileName());
        FileUploadResponse result;
        try {
            result = catalog.register(FileMetadata.fields(actor, request), staged);
        } catch (RuntimeException failure) {
            tasks.remove(staged.getKey());
            if (failure instanceof DuplicateKeyException) {
                throw FileOperationException.conflict("文件内容已存在，无需重复上传");
            }
            throw failure;
        }

        // The transactional proxy has committed AND released its connection. A saturated
        // worker can now acquire a connection even when it runs on this request thread.
        tasks.submit(() -> tasks.finish(result.getFileId(), staged.getKey()));
        return result;
    }
}
