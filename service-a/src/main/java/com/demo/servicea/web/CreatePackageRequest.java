package com.demo.servicea.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreatePackageRequest(
        @NotBlank(message = "barcode is required")
        String barcode,

        @NotBlank(message = "destination is required")
        String destination,

        @NotNull(message = "priority is required")
        @Min(value = 1, message = "priority must be between 1 and 10")
        @Max(value = 10, message = "priority must be between 1 and 10")
        Integer priority
) {
}
