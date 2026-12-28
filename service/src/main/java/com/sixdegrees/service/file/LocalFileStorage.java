package com.sixdegrees.service.file;

import com.sixdegrees.sdk.enums.ResultCode;
import com.sixdegrees.sdk.exception.FileOperationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
public class LocalFileStorage implements FileStorageService {
    private final Path root;
    private final Path staging;
    private final long limit;

    public LocalFileStorage(@Value("${app.file.storage-dir}") String directory,
                            @Value("${app.upload.dir:uploads}") String avatars,
                            @Value("${app.file.max-size}") DataSize max) throws IOException {
        root = Files.createDirectories(Paths.get(directory)).toRealPath();
        Path publicRoot = Files.createDirectories(Paths.get(avatars)).toRealPath();
        if (root.startsWith(publicRoot) || publicRoot.startsWith(root)) {
            throw new IllegalStateException("文件目录和公开头像目录必须隔离");
        }
        staging = directory(root.resolve(".staging"));
        limit = Math.min(max.toBytes(), 200L * 1024 * 1024);
    }

    private Path directory(Path dir) throws IOException {
        if (Files.isSymbolicLink(dir)) throw new IOException("不支持链接目录");
        Files.createDirectories(dir);
        if (!dir.toRealPath().startsWith(root)) throw new IOException("非法目录");
        return dir;
    }

    private Path target(String key) throws IOException {
        if (key == null || !key.matches("files/[0-9]{4}/[0-9]{2}/[a-f0-9]{32}(\\.[a-z0-9]{1,32})?")) {
            throw new NoSuchFileException("非法存储标识");
        }
        Path path = root;
        for (String segment : key.split("/")) {
            path = path.resolve(segment);
            if (Files.isSymbolicLink(path)) throw new NoSuchFileException("不支持链接路径");
        }
        return path;
    }

    private Path part(Path file) {
        return staging.resolve(file.getFileName().toString().substring(0, 32) + ".part");
    }

    @Override
    public Staged stage(InputStream source, String name) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
        String key = "files/" + YearMonth.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy/MM"))
                + "/" + uuid + (ext.matches("\\.[a-z0-9]{1,32}") ? ext : "");
        Path tmp = staging.resolve(uuid + ".part");
        boolean complete = false;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long size = 0;
            try (OutputStream out = Files.newOutputStream(tmp, StandardOpenOption.CREATE_NEW)) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = source.read(buffer)) != -1) {
                    size += count;
                    if (size > limit) throw new IllegalArgumentException("文件大小不能超过 200MB，无法上传");
                    digest.update(buffer, 0, count);
                    out.write(buffer, 0, count);
                }
            }
            if (size == 0) throw new IllegalArgumentException("文件内容不能为空");
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest.digest()) {
                hex.append(Character.forDigit((b >>> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            complete = true;
            return new Staged(key, hex.toString(), size);
        } catch (IOException | NoSuchAlgorithmException e) {
            log.error("文件暂存失败: {}", e.getClass().getSimpleName());
            throw new FileOperationException(ResultCode.INTERNAL_ERROR, "保存文件失败，请稍后重试");
        } finally {
            if (!complete) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException e) {
                    log.warn("暂存清理待重试");
                }
            }
        }
    }

    @Override
    public void publish(String key) throws IOException {
        Path file = target(key);
        if (Files.isRegularFile(file)) return;
        directory(file.getParent());
        try {
            Files.move(part(file), file, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(part(file), file);
        } catch (NoSuchFileException e) {
            if (!Files.isRegularFile(file)) throw e;
        }
    }

    private Path readable(String key) throws IOException {
        Path file = target(key).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                || !file.toRealPath().startsWith(root)) {
            throw new NoSuchFileException("文件内容不存在");
        }
        return file;
    }

    @Override
    public void requireContent(String key) throws IOException {
        readable(key);
    }

    @Override
    public SeekableByteChannel open(String key) throws IOException {
        return Files.newByteChannel(readable(key), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public void remove(String key) throws IOException {
        Path file = target(key);
        Files.deleteIfExists(part(file));
        Files.deleteIfExists(file);
    }

    @Override
    public void sweep(Instant cutoff) throws IOException {
        try (DirectoryStream<Path> parts = Files.newDirectoryStream(staging, "*.part")) {
            for (Path tmp : parts) {
                if (Files.isRegularFile(tmp, LinkOption.NOFOLLOW_LINKS)
                        && Files.getLastModifiedTime(tmp).toInstant().isBefore(cutoff)) {
                    Files.deleteIfExists(tmp);
                }
            }
        }
    }
}
