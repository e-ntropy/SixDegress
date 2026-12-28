package com.sixdegrees.sdk.request;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;

@Data
public class FileTicketRequest {
    @NotNull @Positive
    private Long fileId;
}
