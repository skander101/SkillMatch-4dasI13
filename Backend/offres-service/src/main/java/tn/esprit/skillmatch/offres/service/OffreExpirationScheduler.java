package tn.esprit.skillmatch.offres.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.enums.OffreStatut;
import tn.esprit.skillmatch.offres.repository.OffreRepository;
import java.time.LocalDate;
import java.util.List;

@Component
public class OffreExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(OffreExpirationScheduler.class);
    private final OffreRepository offres;

    public OffreExpirationScheduler(OffreRepository offres) {
        this.offres = offres;
    }

    @Scheduled(cron = "${skillmatch.offres.expiration-cron:0 0 1 * * *}")
    @Transactional
    public void expirerOffres() {
        List<Offre> expirees = offres.findByStatutAndDateExpirationBefore(OffreStatut.PUBLIEE, LocalDate.now());
        for (Offre offre : expirees) {
            offre.setStatut(OffreStatut.EXPIREE);
        }
        if (!expirees.isEmpty()) {
            offres.saveAll(expirees);
            log.info("Offres expirées: {}", expirees.size());
        }
    }
}
