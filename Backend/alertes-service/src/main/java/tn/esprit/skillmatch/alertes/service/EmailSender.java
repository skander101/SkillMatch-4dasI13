package tn.esprit.skillmatch.alertes.service;

import tn.esprit.skillmatch.alertes.entity.Notification;

public interface EmailSender {

    void send(Notification notification);
}
