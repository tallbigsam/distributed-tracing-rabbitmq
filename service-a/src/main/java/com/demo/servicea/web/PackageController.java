package com.demo.servicea.web;

import com.demo.servicea.messaging.PackagePublisher;
import com.demo.servicea.observability.PackageTracing;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/packages")
public class PackageController {

    private final PackagePublisher packagePublisher;

    public PackageController(PackagePublisher packagePublisher) {
        this.packagePublisher = packagePublisher;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> createPackage(@Valid @RequestBody CreatePackageRequest request) {
        PackageTracing.annotateBarcode(request.barcode());
        packagePublisher.publish(request);
        return Map.of(
                "status", "accepted",
                "barcode", request.barcode()
        );
    }
}
