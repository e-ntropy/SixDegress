package com.sixdegrees.service.file;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.Instant;

public interface FileAccessTicketService {
    Ticket issue(long viewerId, long fileId, FilePurpose purpose);

    /** Returns the numeric viewer identity only after all claims are verified. */
    long verify(String token, long fileId, FilePurpose purpose);

    @Getter
    @RequiredArgsConstructor
    class Ticket {
        private final String value;
        private final Instant expiresAt;
    }
}
