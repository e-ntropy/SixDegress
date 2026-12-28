package com.sixdegrees.sdk.service;

import com.sixdegrees.sdk.request.FileEditRequest;
import com.sixdegrees.sdk.response.FileInfoResponse;

public interface FileManagementService {
    FileInfoResponse edit(String account, FileEditRequest request);
    void delete(String account, long fileId);
}
