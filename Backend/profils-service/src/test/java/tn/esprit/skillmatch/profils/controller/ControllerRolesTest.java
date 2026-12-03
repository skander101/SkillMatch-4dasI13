package tn.esprit.skillmatch.profils.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.skillmatch.profils.service.ProfilService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ControllerRolesTest {

    @Mock
    ProfilService profilService;

    @InjectMocks
    ProfilController profilController;

    @InjectMocks
    CVController cvController;

    @Test
    void superuserAccedeAuxProfilsEtCvsGlobaux() {
        when(profilService.listerProfils()).thenReturn(List.of());
        when(profilService.listerCVs()).thenReturn(List.of());

        assertEquals(List.of(), profilController.tous("SUPERUSER"));
        assertEquals(List.of(), profilController.tousLesCVs("SUPERUSER"));
    }

    @Test
    void superuserGereLesProfilsEtCvsDautrui() {
        profilController.supprimerCv("SUPERUSER", 3L);
        profilController.supprimer("SUPERUSER", 7L);
        cvController.cvsParUtilisateur("SUPERUSER", 7L);
        cvController.cvParUtilisateur("SUPERUSER", 7L, 3L);

        verify(profilService).supprimerCVParAdmin(3L);
        verify(profilService).supprimerProfilParAdmin(7L);
        verify(profilService).findCVs(7L);
        verify(profilService).findCV(7L, 3L);
    }

    @Test
    void superuserConsulteLeProfilDunUtilisateur() {
        when(profilService.findByUserId(7L)).thenReturn(null);

        assertEquals(null, profilController.parUtilisateur("SUPERUSER", 7L));
    }
}
