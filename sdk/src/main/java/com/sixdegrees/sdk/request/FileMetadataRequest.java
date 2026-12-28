package com.sixdegrees.sdk.request;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.*;
import java.math.BigDecimal;

@Getter
@Setter
public abstract class FileMetadataRequest {
    @NotBlank
    @Size(max = 255)
    @Pattern(regexp = "[^/\\\\\\p{Cc}]+", message = "文件名不能包含斜杠、反斜杠或控制字符")
    private String fileName;

    @Size(max = 512)
    private String description;

    @NotNull @Min(0) @Max(2)
    private Integer permission;

    @NotNull @PositiveOrZero @Digits(integer = 16, fraction = 2)
    private BigDecimal filePrice;

    public void setFileName(String value) {
        fileName = value == null ? null : value.replaceAll("^ +| +$", "");
    }
}
