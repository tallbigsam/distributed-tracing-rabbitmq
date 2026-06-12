package com.demo.serviceb.messaging;

import java.time.Instant;

public record PackageMessage(
        String barcode,
        String destination,
        int priority,
        Instant createdAt
) {
}
