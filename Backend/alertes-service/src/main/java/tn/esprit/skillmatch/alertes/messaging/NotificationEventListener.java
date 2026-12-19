package tn.esprit.skillmatch.alertes.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.skillmatch.alertes.dto.EventEnvelope;
import tn.esprit.skillmatch.alertes.service.NotificationService;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "alertes.messaging.enabled", havingValue = "true")
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;
    private final AdminEventLog adminEventLog;

    public NotificationEventListener(NotificationService notificationService, AdminEventLog adminEventLog) {
        this.notificationService = notificationService;
        this.adminEventLog = adminEventLog;
    }

    @RabbitListener(queues = "commun.status-changed")
    public void onStatusChanged(EventEnvelope envelope) {
        handle("StatusChanged", envelope);
    }

    @RabbitListener(queues = "commun.application-submitted")
    public void onApplicationSubmitted(EventEnvelope envelope) {
        handle("ApplicationSubmitted", envelope);
    }

    @RabbitListener(queues = "commun.alert-matched")
    public void onAlertMatched(EventEnvelope envelope) {
        handle("AlertMatched", envelope);
    }

    @RabbitListener(queues = "commun.test-passed")
    public void onTestPassed(EventEnvelope envelope) {
        handle("TestPassed", envelope);
    }

    @RabbitListener(queues = "commun.message-sent")
    public void onMessageSent(EventEnvelope envelope) {
        handle("MessageSent", envelope);
    }

    private void handle(String expectedType, EventEnvelope envelope) {
        try {
            log.info("RabbitMQ recu : {} eventId={} source={}", expectedType,
                    envelope != null ? envelope.eventId() : null, envelope != null ? envelope.source() : null);
            notificationService.handleEvent(envelope);
        } catch (Exception exception) {
            log.error("Failed handling event type={} eventId={}", expectedType,
                    envelope != null ? envelope.eventId() : null, exception);
            adminEventLog.record(
                    envelope != null ? envelope.eventId() : null,
                    envelope != null ? envelope.type() : expectedType,
                    envelope != null ? envelope.source() : null,
                    null,
                    null,
                    "failed");
        }
    }
}
