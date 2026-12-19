package tn.esprit.skillmatch.alertes.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.skillmatch.alertes.entity.Notification;

@Component
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(Notification notification) {
        log.info("EMAIL notification userId={} type={} message={}",
                notification.getUserId(), notification.getType(), notification.getMessage());
    }
}
