package com.sixdegrees.entity.file;

import lombok.Getter;
import lombok.Setter;

/** Current visibility computed in the same query as price and status. */
@Getter
@Setter
public class FileAccessRecord extends FileRecord {
    private boolean visible;
}
