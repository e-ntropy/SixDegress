package com.sixdegrees.sdk.service;

import com.sixdegrees.sdk.response.FilePlayTicketResponse;
import com.sixdegrees.sdk.response.FileStream;

public interface FilePlaybackService {
    FilePlayTicketResponse playTicket(String account, long fileId);
    FileStream openPlayback(long fileId, String ticket);
}
