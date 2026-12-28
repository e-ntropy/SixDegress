package com.sixdegrees.entity.file;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class FileInfo {
    private Long fileId;
    private String fileName;
    private String description;
    private Long ownerId;
    private int permission;
    private BigDecimal filePrice;
}
