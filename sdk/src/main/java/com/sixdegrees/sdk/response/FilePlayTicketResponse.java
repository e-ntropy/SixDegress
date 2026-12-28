package com.sixdegrees.sdk.response;

import lombok.Value;
import lombok.ToString;

import java.time.Instant;

@Value
public class FilePlayTicketResponse {
    long fileId;
    @ToString.Exclude String playUrl;
    Instant expiresAt;
}
