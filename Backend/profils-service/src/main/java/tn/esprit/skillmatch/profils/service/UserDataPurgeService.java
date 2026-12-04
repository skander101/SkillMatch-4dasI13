package tn.esprit.skillmatch.profils.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.profils.entity.CV;
import tn.esprit.skillmatch.profils.entity.Profil;
import tn.esprit.skillmatch.profils.repository.CVRepository;
import tn.esprit.skillmatch.profils.repository.ProfilRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class UserDataPurgeService {

    private static final Logger log = LoggerFactory.getLogger(UserDataPurgeService.class);

    private final ProfilRepository profilRepository;
    private final CVRepository cvRepository;

    public UserDataPurgeService(ProfilRepository profilRepository, CVRepository cvRepository) {
        this.profilRepository = profilRepository;
        this.cvRepository = cvRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        Map<String, Long> counts = new LinkedHashMap<>();
        Optional<Profil> profilOpt = profilRepository.findByUserId(userId);
        if (profilOpt.isEmpty()) {
            counts.put("cvs", 0L);
            counts.put("profils", 0L);
            return counts;
        }
        Profil profil = profilOpt.get();
        List<CV> cvs = cvRepository.findByProfilIdOrderByDateUploadDesc(profil.getId());
        long cvCount = cvs.size();
        if (!dryRun) {
            for (CV cv : cvs) {
                deleteFileQuietly(cv.getFichierUri());
            }
            cvRepository.deleteByProfilId(profil.getId());
            profilRepository.delete(profil);
        }
        counts.put("cvs", cvCount);
        counts.put("profils", 1L);
        return counts;
    }

    private void deleteFileQuietly(String uri) {
        if (uri == null || uri.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(uri));
        } catch (Exception ex) {
            log.warn("Could not delete CV file {}: {}", uri, ex.getMessage());
        }
    }
}
