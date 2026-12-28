package com.sixdegrees.sdk.request;

import lombok.Data;

import javax.validation.constraints.*;
import java.math.BigDecimal;

@Data
public class FileSearchRequest {
    @Size(max = 100)
    private String keyword;
    @Min(0) @Max(2)
    private Integer permission;
    @PositiveOrZero @Digits(integer = 16, fraction = 2)
    private BigDecimal minPrice;
    @PositiveOrZero @Digits(integer = 16, fraction = 2)
    private BigDecimal maxPrice;
    @Positive
    private Long ownerId;
    @Min(0) @Max(2)
    private Integer fileStatus;
    @Min(1)
    private Integer pageNum;
    @Min(1) @Max(50)
    private Integer pageSize;

    public void setKeyword(String value) {
        keyword = value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
