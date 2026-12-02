package tn.esprit.skillmatch.profils.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import tn.esprit.skillmatch.profils.entity.CV;
import tn.esprit.skillmatch.profils.entity.Profil;
import tn.esprit.skillmatch.profils.exception.CvLimitReachedException;
import tn.esprit.skillmatch.profils.repository.CVRepository;
import tn.esprit.skillmatch.profils.repository.ProfilRepository;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfilServiceCvLimitTest {

    @Mock
    ProfilRepository profilRepository;

    @Mock
    CVRepository cvRepository;

    @TempDir
    Path cvDirectory;

    @Test
    void refuseUnQuatriemeCv() throws Exception {
        Profil profil = new Profil(5L, "Développeur", "Tunis", List.of(), List.of(), List.of());
        profil.setId(1L);
        when(profilRepository.findByUserId(5L)).thenReturn(Optional.of(profil));
        when(cvRepository.findByProfilIdOrderByDateUploadDesc(1L)).thenReturn(List.of(
                new CV(profil, cvDirectory.resolve("cv-1.pdf").toString(), LocalDateTime.now()),
                new CV(profil, cvDirectory.resolve("cv-2.pdf").toString(), LocalDateTime.now()),
                new CV(profil, cvDirectory.resolve("cv-3.pdf").toString(), LocalDateTime.now())
        ));
        ProfilService service = new ProfilService(profilRepository, cvRepository, cvDirectory.toString(), 5242880L);
        MockMultipartFile fichier = new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4".getBytes());

        assertThrows(CvLimitReachedException.class, () -> service.uploadCV(5L, fichier));
        verify(cvRepository, never()).save(any());
    }
}
