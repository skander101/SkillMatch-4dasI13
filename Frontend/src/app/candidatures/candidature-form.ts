import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { AuthService } from '../user/auth.service';
import { UserService } from '../user/user.service';
import { User } from '../user/user.model';
import { Offre } from '../offres/offre.model';
import { OffreService } from '../offres/offre.service';
import { Cv } from '../cv/cv.model';
import { CvService } from '../cv/cv.service';
import { Candidature, CandidatureCreation, CandidatureStatut, CandidatureUpdate } from './candidature.model';
import { SaisieValide } from '../saisie-valide';

@Component({
  selector: 'app-candidature-form', standalone: true, imports: [CommonModule, FormsModule, SaisieValide],
  templateUrl: './candidature-form.html', styleUrls: ['../app.css', '../offres/offres.css']
})
export class CandidatureForm implements OnInit, OnChanges {
  @Input() candidature: Candidature | null = null;
  @Input() offreId: number | null = null;
  @Input() enCours = false;
  @Input() erreur = '';
  @Output() valider = new EventEmitter<CandidatureCreation | CandidatureUpdate>();
  @Output() annuler = new EventEmitter<void>();
  @Output() ouvrirCv = new EventEmitter<void>();
  readonly role = inject(AuthService).currentUser()?.role;
  private readonly utilisateurs = inject(UserService);
  private readonly apiOffres = inject(OffreService);
  private readonly cvService = inject(CvService);
  readonly offres = signal<Offre[]>([]);
  readonly candidats = signal<User[]>([]);
  readonly chargement = signal(false);
  readonly erreurChoix = signal('');
  readonly cvs = signal<Cv[]>([]);
  readonly cvChoisi = signal<number | null>(null);
  readonly chargementCvs = signal(false);
  readonly erreurCv = signal('');
  readonly enSoumission = signal(false);
  readonly statuts: CandidatureStatut[] = this.role === 'ADMIN'
    ? ['RECUE', 'PRESELECTIONNEE', 'ENTRETIEN_PLANIFIE', 'ACCEPTEE', 'REFUSEE', 'RETIREE']
    : ['PRESELECTIONNEE', 'ENTRETIEN_PLANIFIE', 'ACCEPTEE', 'REFUSEE'];
  readonly aujourdHui = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  lettre = '';
  userId: number | null = null;
  statut: CandidatureStatut = 'RECUE';
  entretien = '';
  note: number | null = null;
  commentaire = '';

  ngOnInit(): void {
    const c = this.candidature;
    if (c) { // Copie les valeurs sans modifier la carte affichée.
      this.lettre = c.lettre; this.statut = c.statut;
      this.entretien = c.dateEntretien?.slice(0, 16) || '';
      this.note = c.noteRecruteur; this.commentaire = c.commentaireRecruteur || '';
    }
    if (!c && this.role === 'CANDIDAT') {
      this.chargerCvs();
    }
    if (this.role !== 'ADMIN' || c) return;
    this.chargement.set(true);
    forkJoin({ offres: this.apiOffres.lister(), users: this.utilisateurs.list() }).subscribe({
      next: ({ offres, users }) => {
        const maintenant = new Date();
        const aujourdHui = new Date(maintenant.getTime() - maintenant.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
        this.offres.set(offres.filter(o => o.statut === 'PUBLIEE' && o.dateExpiration >= aujourdHui));
        this.candidats.set(users.filter(u => u.role === 'CANDIDAT'));
        this.chargement.set(false);
      },
      error: () => { this.erreurChoix.set('Impossible de charger les offres et candidats. Fermez puis réessayez.'); this.chargement.set(false); }
    });
  }

  private chargerCvs(): void {
    this.chargementCvs.set(true);
    this.erreurCv.set('');
    this.cvService.list().subscribe({
      next: cvs => this.appliquerCvs(cvs),
      error: (err: HttpErrorResponse) => {
        this.chargementCvs.set(false);
        this.erreurCv.set(this.messageCv(err));
      }
    });
  }

  chargerCvsAdmin(userId: number | null): void {
    this.cvs.set([]);
    this.cvChoisi.set(null);
    this.erreurCv.set('');
    if (this.candidature || this.role !== 'ADMIN' || !userId) {
      this.chargementCvs.set(false);
      return;
    }
    this.chargementCvs.set(true);
    this.cvService.listByUser(userId).subscribe({
      next: cvs => this.appliquerCvs(cvs),
      error: (err: HttpErrorResponse) => {
        this.chargementCvs.set(false);
        this.erreurCv.set(this.messageCv(err));
      }
    });
  }

  private appliquerCvs(cvs: Cv[]): void {
    this.cvs.set(cvs);
    this.cvChoisi.set(cvs.length > 0 ? cvs[0].id : null);
    this.chargementCvs.set(false);
  }

  aBesoinCv(): boolean {
    return !this.candidature && this.role !== 'RECRUTEUR';
  }

  afficherCv(): boolean {
    return this.aBesoinCv() && (this.role === 'CANDIDAT' || !!this.userId);
  }

  cvIndisponible(): boolean {
    return this.afficherCv() && !this.chargementCvs() && this.cvs().length === 0;
  }

  fileName(cv: Cv): string {
    return cv.nom || cv.fichierUri.split(/[\\/]/).pop() || 'CV';
  }

  allerAuCv(): void {
    this.ouvrirCv.emit();
  }

  private messageCv(err: HttpErrorResponse): string {
    const body = err.error as { detail?: string; message?: string } | null;
    if (err.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
    if (err.status === 404) return 'Créez d’abord votre profil pour pouvoir choisir un CV.';
    return body?.detail ?? body?.message ?? 'Impossible de charger vos CV. Réessayez dans un instant.';
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['enCours'] && !this.enCours) {
      this.enSoumission.set(false);
    }
  }

  statutsDisponibles(): CandidatureStatut[] {
    const autorises = this.candidature?.transitionsAutorisees;
    return Array.isArray(autorises) ? autorises : this.statuts;
  }

  libelleStatut(s: CandidatureStatut): string {
    switch (s) {
      case 'PRESELECTIONNEE': return 'Présélectionner';
      case 'ENTRETIEN_PLANIFIE': return 'Planifier un entretien';
      case 'ACCEPTEE': return 'Accepter';
      case 'REFUSEE': return 'Refuser';
      case 'RETIREE': return 'Retirer';
      default: return s;
    }
  }

  entretienRequis(): boolean {
    return !!this.candidature && this.role !== 'CANDIDAT' && this.statut === 'ENTRETIEN_PLANIFIE';
  }

  erreurEntretien(): string {
    if (!this.candidature || this.role === 'CANDIDAT') return '';
    if (!this.entretien) {
      return this.entretienRequis() ? 'Choisissez une date et une heure pour l’entretien.' : '';
    }
    if (!Number.isFinite(Date.parse(this.entretien)) || this.entretien.slice(0, 10) < this.aujourdHui) {
      return 'La date d’entretien doit être aujourd’hui ou dans le futur.';
    }
    return '';
  }

  enregistrer(valide = true): void {
    if (!valide || this.enCours || this.enSoumission() || this.chargement() || this.erreurChoix() || this.erreurEntretien()) return;
    if (this.role !== 'RECRUTEUR' && !this.lettre.trim()) return;
    if (!this.candidature) {
      if (!this.offreId || this.chargementCvs() || this.erreurCv()) return;
      const cvId = this.cvChoisi();
      if (this.aBesoinCv() && cvId === null) return;
      this.enSoumission.set(true);
      this.valider.emit({
        offreId: this.offreId,
        lettre: this.lettre.trim(),
        ...(cvId !== null ? { cvId } : {}),
        ...(this.role === 'ADMIN' && this.userId ? { userId: this.userId } : {})
      });
      return;
    }
    const demande: CandidatureUpdate = {};
    if (this.role !== 'RECRUTEUR') { demande.lettre = this.lettre.trim(); }
    if (this.role !== 'CANDIDAT') {
      if (this.statut !== this.candidature.statut) demande.statut = this.statut;
      // Envoie les champs validés, y compris pour ADMIN.
      if (this.entretien) {
        demande.dateEntretien = this.entretien.length === 16 ? this.entretien + ':00' : this.entretien;
      }
      if (this.note !== null) demande.noteRecruteur = this.note;
      demande.commentaireRecruteur = this.commentaire.trim();
    }
    this.enSoumission.set(true);
    this.valider.emit(demande);
  }
}
