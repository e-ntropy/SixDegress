package com.sixdegrees.sdk.service;

import com.sixdegrees.sdk.response.FileDownloadTicketResponse;
import com.sixdegrees.sdk.response.FileStream;

public interface FileDownloadService {
    FileDownloadTicketResponse downloadTicket(String account, long fileId);
    FileStream openDownload(long fileId, String ticket);
}
