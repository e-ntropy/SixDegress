package com.sixdegrees.service.file;

import lombok.Value;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;

/** Private keys only. Storage implementations also own their staging lifecycle. */
public interface FileStorageService {
    @Value
    class Staged {
        String key;
        String hash;
        long size;
    }

    Staged stage(InputStream source, String name);
    void publish(String key) throws IOException;
    void remove(String key) throws IOException;
    void sweep(Instant cutoff) throws IOException;
}
