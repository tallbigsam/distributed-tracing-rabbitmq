package com.demo.serviceb.observability;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;

public final class PackageTracing {

    public static final AttributeKey<String> BARCODE = AttributeKey.stringKey("package.barcode");

    private PackageTracing() {
    }

    public static void annotateBarcode(String barcode) {
        Span span = Span.current();
        if (span.getSpanContext().isValid()) {
            span.setAttribute(BARCODE, barcode);
        }
    }
}
