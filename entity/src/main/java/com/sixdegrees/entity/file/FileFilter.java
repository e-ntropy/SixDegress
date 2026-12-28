package com.sixdegrees.entity.file;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class FileFilter {
    long viewerId;
    Long ownerId;
    String keyword;
    Integer permission;
    Integer fileStatus;
    BigDecimal minPrice;
    BigDecimal maxPrice;
    long offset;
    int limit;

    public boolean isMine() {
        return ownerId != null && ownerId == viewerId;
    }
}
