package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BindingResult {
    private boolean success;
    private String message;

    public static BindingResult success(String message) {
        return BindingResult.builder()
                .success(true)
                .message(message)
                .build();
    }

    public static BindingResult fail(String message) {
        return BindingResult.builder()
                .success(false)
                .message(message)
                .build();
    }
}
