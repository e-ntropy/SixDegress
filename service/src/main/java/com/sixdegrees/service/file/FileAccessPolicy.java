package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileRecord;
import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.exception.ForbiddenException;
import com.sixdegrees.sdk.service.UserLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FileAccessPolicy {
    private final UserLoginService accounts;

    public long actor(String account) {
        return accounts.getByUserId(account).getId();
    }

    public void requireOwner(long userId, FileRecord file) {
        if (file == null) throw new FileOperationException(ResultCode.NOT_FOUND, "文件不存在");
        if (file.getOwnerId() != userId) throw new ForbiddenException("无权操作该文件");
    }
}
