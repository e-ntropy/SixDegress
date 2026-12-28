package com.sixdegrees.repository.file;

/** Optional downstream schemas may be deployed independently. */
public interface FileReferences {
    boolean exists(long fileId);
}
