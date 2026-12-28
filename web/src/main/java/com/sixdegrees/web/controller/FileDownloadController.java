package com.sixdegrees.web.controller;

import com.sixdegrees.sdk.request.FileTicketRequest;
import com.sixdegrees.sdk.response.FileDownloadTicketResponse;
import com.sixdegrees.sdk.result.Result;
import com.sixdegrees.sdk.service.FileDownloadService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.security.Principal;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileDownloadController {
    private final FileDownloadService service;

    @PostMapping("/downloadTicket")
    public Result<FileDownloadTicketResponse> ticket(@Valid @RequestBody FileTicketRequest request, Principal principal) {
        return Result.success(service.downloadTicket(principal.getName(), request.getFileId()));
    }

    @GetMapping("/download/{fileId}")
    public void download(@PathVariable long fileId, @RequestParam(required = false) String ticket,
                     @RequestHeader(value = "Range", required = false) String range,
                     HttpServletResponse response) throws IOException {
        FileStreamWriter.write(service.openDownload(fileId, ticket), "attachment", range, response);
    }
}
