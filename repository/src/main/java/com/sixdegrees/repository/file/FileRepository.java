package com.sixdegrees.repository.file;

import com.sixdegrees.entity.file.*;

import java.time.Instant;
import java.util.List;

public interface FileRepository {
    FileBasic find(long id);
    FileBasic findHash(String hash);
    FileBasic lock(long id);
    FileAccessRecord access(long id, long viewerId);
    FileRecord details(long id);
    List<FileRecord> search(FileFilter filter);
    List<FileBasic> stale(Instant before);
    boolean finish(long id, int state);
    void insert(FileBasic basic, FileInfo info);
    void update(FileInfo info);
    void archive(FileBasic basic);
}
