package com.sixdegrees.sdk.response;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.Closeable;
import java.io.IOException;
import java.nio.channels.SeekableByteChannel;

/** A request-scoped resource, never serialized. The consumer closes it. */
@Getter
@RequiredArgsConstructor
public final class FileStream implements Closeable {
    private final String fileName;
    private final String contentType;
    private final SeekableByteChannel channel;

    @Override
    public void close() throws IOException {
        channel.close();
    }
}
