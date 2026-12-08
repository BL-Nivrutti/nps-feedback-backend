package com.bridgelabz.nps_feedback_backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CommonDto<T> {

    private boolean success;
    private String message;
    private T data;
    private Instant timestamp;

    public static <T> CommonDto<T> success(String message, T data) {
        return CommonDto.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .timestamp(Instant.now())
                .build();
    }

    public static <T> CommonDto<T> success(String message) {
        return success(message, null);
    }
}
