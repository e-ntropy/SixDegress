package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileBasic;
import com.sixdegrees.repository.file.FileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static com.sixdegrees.entity.file.FileBasic.*;

@Slf4j
@Service
public class FileFinalizeService {
    private final FileRepository files;
    private final FileStorageService storage;
    private final Executor executor;
    private final TransactionTemplate independent;
    private final Duration timeout;

    public FileFinalizeService(FileRepository files, FileStorageService storage,
                               @Qualifier("fileExecutor") Executor executor,
                               PlatformTransactionManager tx,
                               @Value("${app.file.stale-upload-timeout}") Duration timeout) {
        this.files = files;
        this.storage = storage;
        this.executor = executor;
        this.timeout = timeout;
        independent = new TransactionTemplate(tx);
        independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    void afterCommit(Runnable task) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                submit(task);
            }
        });
    }

    void submit(Runnable task) {
        Runnable guarded = () -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("文件后台任务异常: {}", e.getClass().getSimpleName());
            }
        };
        try {
            executor.execute(guarded);
        } catch (RejectedExecutionException rejected) {
            // Registration or deletion has already committed. Never discard the work.
            guarded.run();
        }
    }

    public void finish(long id, String key) {
        // A short row lock serializes concurrent deletion and duplicate finalization.
        // Only the same-filesystem rename happens here, never the upload stream.
        independent.executeWithoutResult(tx -> {
            FileBasic row = files.lock(id);
            if (row != null && !key.equals(row.getFileUrl())) return;
            if (row == null || row.getFileStatus() == FAILED) {
                remove(key);
                return;
            }
            if (row.getFileStatus() == READY) return;
            try {
                storage.publish(key);
                if (!files.finish(id, READY)) cleanUnlessReady(id, key);
            } catch (IOException | RuntimeException failure) {
                log.warn("文件收尾失败 fileId={} type={}", id, failure.getClass().getSimpleName());
                if (files.finish(id, FAILED)) remove(key);
                else cleanUnlessReady(id, key);
            }
        });
    }

    private void cleanUnlessReady(long id, String key) {
        FileBasic current = files.find(id);
        if (current == null || current.getFileStatus() == FAILED) remove(key);
    }

    void remove(String key) {
        try {
            storage.remove(key);
        } catch (IOException e) {
            log.warn("文件清理失败，保留快照供重试: {}", e.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void recover() throws IOException {
        for (FileBasic old : files.stale(Instant.now().minus(timeout))) {
            if (files.finish(old.getFileId(), FAILED)) remove(old.getFileUrl());
        }
        storage.sweep(Instant.now().minus(Duration.ofHours(24)));
    }
}
