package com.sixdegrees.service.file;

import com.sixdegrees.sdk.response.FileDownloadTicketResponse;
import com.sixdegrees.sdk.response.FileStream;
import com.sixdegrees.sdk.service.FileDownloadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FileDownloadServiceImpl implements FileDownloadService {
    private final FileDelivery delivery;

    @Override
    public FileDownloadTicketResponse downloadTicket(String account, long fileId) {
        FileAccessTicketService.Ticket ticket = delivery.issue(account, fileId, FilePurpose.DOWNLOAD);
        return new FileDownloadTicketResponse(fileId, "/api/file/download/" + fileId + "?ticket=" + ticket.getValue(),
                ticket.getExpiresAt());
    }

    @Override
    public FileStream openDownload(long fileId, String ticket) {
        return delivery.open(fileId, ticket, FilePurpose.DOWNLOAD);
    }
}
