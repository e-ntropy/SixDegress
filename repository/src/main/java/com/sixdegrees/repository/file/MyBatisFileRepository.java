package com.sixdegrees.repository.file;

import com.sixdegrees.entity.file.*;
import com.sixdegrees.mapper.FileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class MyBatisFileRepository implements FileRepository {
    private final FileMapper mapper;

    public FileBasic find(long id) { return mapper.find(id); }
    public FileBasic findHash(String hash) { return mapper.findHash(hash); }
    public FileBasic lock(long id) { return mapper.lock(id); }
    public FileAccessRecord access(long id, long viewerId) { return mapper.access(id, viewerId); }
    public FileRecord details(long id) { return mapper.details(id); }
    public List<FileRecord> search(FileFilter filter) { return mapper.search(filter); }
    public List<FileBasic> stale(Instant before) { return mapper.stale(before); }

    public boolean finish(long id, int state) {
        return mapper.finish(id, state) == 1;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void insert(FileBasic basic, FileInfo info) {
        requireOne(mapper.insertBasic(basic));
        info.setFileId(basic.getFileId());
        requireOne(mapper.insertInfo(info));
    }

    public void update(FileInfo info) {
        requireOne(mapper.updateInfo(info));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void archive(FileBasic basic) {
        requireOne(mapper.snapshot(basic));
        requireOne(mapper.deleteInfo(basic.getFileId()));
        requireOne(mapper.deleteBasic(basic.getFileId()));
    }

    private static void requireOne(int count) {
        if (count != 1) throw new OptimisticLockingFailureException("文件状态已变化，请刷新后重试");
    }
}
