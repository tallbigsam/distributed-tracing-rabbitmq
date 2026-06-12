package com.demo.servicea.messaging;

import com.demo.servicea.observability.PackageTracing;
import com.demo.servicea.web.CreatePackageRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class PackagePublisher {

    private static final Logger log = LoggerFactory.getLogger(PackagePublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String routingKey;

    public PackagePublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange}") String exchangeName,
            @Value("${app.rabbitmq.routing-key}") String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.routingKey = routingKey;
    }

    public void publish(CreatePackageRequest request) {
        PackageMessage message = new PackageMessage(
                request.barcode(),
                request.destination(),
                request.priority(),
                Instant.now()
        );

        PackageTracing.annotateBarcode(message.barcode());
        rabbitTemplate.convertAndSend(exchangeName, routingKey, message);

        log.info(
                "Published package message barcode={} destination={} priority={}",
                message.barcode(),
                message.destination(),
                message.priority()
        );
    }
}
