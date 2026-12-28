package com.sixdegrees.web.controller;

import com.sixdegrees.sdk.request.FileTicketRequest;
import com.sixdegrees.sdk.response.FilePlayTicketResponse;
import com.sixdegrees.sdk.result.Result;
import com.sixdegrees.sdk.service.FilePlaybackService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.security.Principal;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FilePlaybackController {
    private final FilePlaybackService service;

    @PostMapping("/playTicket")
    public Result<FilePlayTicketResponse> ticket(@Valid @RequestBody FileTicketRequest request, Principal principal) {
        return Result.success(service.playTicket(principal.getName(), request.getFileId()));
    }

    @GetMapping("/play/{fileId}")
    public void play(@PathVariable long fileId, @RequestParam(required = false) String ticket,
                     @RequestHeader(value = "Range", required = false) String range,
                     HttpServletResponse response) throws IOException {
        FileStreamWriter.write(service.openPlayback(fileId, ticket), "inline", range, response);
    }
}
