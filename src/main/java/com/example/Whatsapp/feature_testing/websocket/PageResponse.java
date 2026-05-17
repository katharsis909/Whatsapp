package com.example.Whatsapp.feature_testing.websocket;

import java.util.List;

public record PageResponse<T>(
        int page,
        int size,
        boolean hasNext,
        List<T> items) {
}
