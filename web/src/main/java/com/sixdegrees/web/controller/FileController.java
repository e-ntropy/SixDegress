package com.sixdegrees.web.controller;

import com.sixdegrees.sdk.request.*;
import com.sixdegrees.sdk.response.FileInfoResponse;
import com.sixdegrees.sdk.response.FileUploadResponse;
import com.sixdegrees.sdk.result.Result;
import com.sixdegrees.sdk.service.FileManagementService;
import com.sixdegrees.sdk.service.FileQueryService;
import com.sixdegrees.sdk.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.IOException;
import java.io.InputStream;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {
    private final FileUploadService uploads;
    private final FileQueryService queries;
    private final FileManagementService management;

    @PostMapping(value = "/uploadFile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileUploadResponse> upload(@RequestParam("file") MultipartFile file,
                                              @Valid @ModelAttribute FileUploadRequest request,
                                              Principal principal) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return Result.success(uploads.upload(principal.getName(), request, in));
        }
    }

    @PostMapping("/searchFile")
    public Result<List<FileInfoResponse>> search(@Valid @RequestBody(required = false) FileSearchRequest request,
                                                  Principal principal) {
        return Result.success(queries.search(principal.getName(), request == null ? new FileSearchRequest() : request));
    }

    @PostMapping(value = "/editFileInfo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Result<FileInfoResponse> edit(@Valid @RequestBody FileEditRequest request, Principal principal) {
        return Result.success(management.edit(principal.getName(), request));
    }

    @DeleteMapping(value = "/deleteFile", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Result<Void> delete(@Valid @RequestBody FileDeleteRequest request, Principal principal) {
        management.delete(principal.getName(), request.getFileId());
        return Result.success(null);
    }
}
