package tn.esprit.skillmatch.commun.service;

import tn.esprit.skillmatch.commun.entity.Notification;

public interface EmailSender {

    void send(Notification notification);
}
