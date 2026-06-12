package com.demo.servicea.messaging;

import java.time.Instant;

public record PackageMessage(
        String barcode,
        String destination,
        int priority,
        Instant createdAt
) {
}
