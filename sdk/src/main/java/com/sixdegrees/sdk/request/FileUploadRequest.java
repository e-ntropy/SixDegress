package com.sixdegrees.sdk.request;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;

@Getter
@Setter
public class FileUploadRequest extends FileMetadataRequest {
    @NotNull @Positive
    private Long userId;
}
