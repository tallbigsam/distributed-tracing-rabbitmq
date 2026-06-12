package com.demo.serviceb.messaging;

import com.demo.serviceb.observability.PackageTracing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class PackageEventListener {

    private static final Logger log = LoggerFactory.getLogger(PackageEventListener.class);

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void handlePackageEvent(PackageMessage message) {
        PackageTracing.annotateBarcode(message.barcode());
        log.info(
                "Processing package event barcode={} destination={} priority={} createdAt={}",
                message.barcode(),
                message.destination(),
                message.priority(),
                message.createdAt()
        );
    }
}
