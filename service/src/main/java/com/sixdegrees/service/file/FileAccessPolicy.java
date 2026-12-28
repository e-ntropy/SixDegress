package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileRecord;
import com.sixdegrees.entity.file.FileAccessRecord;
import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.sdk.exception.ForbiddenException;
import com.sixdegrees.sdk.service.FilePurchasePermission;
import com.sixdegrees.sdk.service.UserLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FileAccessPolicy {
    private final UserLoginService accounts;

    // No transaction provider is installed in this release. Missing grants never unlock a file.
    private final Optional<FilePurchasePermission> purchases;

    public void requireAccess(long viewerId, FileAccessRecord file, FilePurpose purpose) {
        if (file.getOwnerId() == viewerId) return;
        if (file.isVisible() && (purpose == FilePurpose.PLAY || file.getFilePrice().signum() == 0)) return;
        if (purchases.isPresent() && purchases.get().hasPurchased(viewerId, file.getFileId())) return;
        if (!file.isVisible()) throw new ForbiddenException("无权" + purpose.getAction() + "该文件");
        throw new ForbiddenException("需先购买该文件后才能下载");
    }

    public long actor(String account) {
        return accounts.getByUserId(account).getId();
    }

    public void requireOwner(long userId, FileRecord file) {
        if (file == null) throw new FileOperationException(ResultCode.NOT_FOUND, "文件不存在");
        if (file.getOwnerId() != userId) throw new ForbiddenException("无权操作该文件");
    }
}
