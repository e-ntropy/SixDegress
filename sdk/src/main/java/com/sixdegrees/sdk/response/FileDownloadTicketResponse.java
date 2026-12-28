package com.sixdegrees.sdk.response;

import lombok.Value;
import lombok.ToString;

import java.time.Instant;

@Value
public class FileDownloadTicketResponse {
    long fileId;
    @ToString.Exclude String downloadUrl;
    Instant expiresAt;
}
