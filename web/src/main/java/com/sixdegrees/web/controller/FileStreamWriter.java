package com.sixdegrees.web.controller;

import com.sixdegrees.sdk.response.FileStream;
import org.springframework.http.ContentDisposition;

import javax.servlet.http.HttpServletResponse;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class FileStreamWriter {
    private static final Pattern SINGLE = Pattern.compile("bytes=([0-9]*)-([0-9]*)", Pattern.CASE_INSENSITIVE);

    private FileStreamWriter() {}

    static void write(FileStream stream, String disposition, String range, HttpServletResponse response)
            throws IOException {
        try (FileStream resource = stream) {
            SeekableByteChannel source = resource.getChannel();
            long size = source.size();
            long start = 0;
            long end = size - 1;
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Referrer-Policy", "no-referrer");
            response.setHeader("Accept-Ranges", "bytes");

            // Ignore malformed and multiple ranges. A valid but impossible interval gets 416.
            Matcher match = SINGLE.matcher(range == null ? "" : range.trim());
            if (match.matches() && !(match.group(1).isEmpty() && match.group(2).isEmpty())) {
                if (match.group(1).isEmpty()) {
                    start = Math.max(0, size - offset(match.group(2)));
                } else {
                    start = offset(match.group(1));
                    if (!match.group(2).isEmpty()) end = Math.min(end, offset(match.group(2)));
                }
                if (start > end) {
                    response.setStatus(416);
                    response.setHeader("Content-Range", "bytes */" + size);
                    response.setContentLengthLong(0);
                    return;
                }
                response.setStatus(206);
                response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + size);
            }
            String name = resource.getFileName().replace("\r", "").replace("\n", "");
            response.setContentType(resource.getContentType());
            response.setHeader("Content-Disposition", ContentDisposition.builder(disposition)
                    .filename(name, StandardCharsets.UTF_8).build().toString());
            long remaining = end - start + 1;
            response.setContentLengthLong(remaining);
            source.position(start);
            ByteBuffer buffer = ByteBuffer.allocate(64 * 1024);
            OutputStream out = response.getOutputStream();
            while (remaining > 0) {
                buffer.clear();
                buffer.limit((int) Math.min(remaining, buffer.capacity()));
                int count = source.read(buffer);
                if (count < 0) throw new EOFException();
                out.write(buffer.array(), 0, count);
                remaining -= count;
            }
        } catch (IOException e) {
            // Seeking or closing the player can cancel a committed response.
            if (!response.isCommitted()) {
                response.reset();
                throw e;
            }
        }
    }

    private static long offset(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException overflow) {
            return Long.MAX_VALUE;
        }
    }
}
