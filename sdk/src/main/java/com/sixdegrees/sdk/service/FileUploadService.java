package com.sixdegrees.sdk.service;

import com.sixdegrees.sdk.request.FileUploadRequest;
import com.sixdegrees.sdk.response.FileUploadResponse;

import java.io.InputStream;

public interface FileUploadService {
    /** Caller owns the stream. Only private staged data survives the request. */
    FileUploadResponse upload(String account, FileUploadRequest request, InputStream content);
}
