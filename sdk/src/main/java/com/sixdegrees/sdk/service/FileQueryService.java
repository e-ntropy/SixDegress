package com.sixdegrees.sdk.service;

import com.sixdegrees.sdk.request.FileSearchRequest;
import com.sixdegrees.sdk.response.FileInfoResponse;

import java.util.List;

public interface FileQueryService {
    List<FileInfoResponse> search(String account, FileSearchRequest request);
}
