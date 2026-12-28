package com.sixdegrees.service.file;

import com.sixdegrees.sdk.response.FilePlayTicketResponse;
import com.sixdegrees.sdk.response.FileStream;
import com.sixdegrees.sdk.service.FilePlaybackService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FilePlaybackServiceImpl implements FilePlaybackService {
    private final FileDelivery delivery;

    @Override
    public FilePlayTicketResponse playTicket(String account, long fileId) {
        FileAccessTicketService.Ticket ticket = delivery.issue(account, fileId, FilePurpose.PLAY);
        return new FilePlayTicketResponse(fileId, "/api/file/play/" + fileId + "?ticket=" + ticket.getValue(),
                ticket.getExpiresAt());
    }

    @Override
    public FileStream openPlayback(long fileId, String ticket) {
        return delivery.open(fileId, ticket, FilePurpose.PLAY);
    }
}
