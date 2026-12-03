import { CommonModule } from '@angular/common';
import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnDestroy, OnInit, Output, computed, inject, signal } from '@angular/core';
import { catchError, forkJoin, of } from 'rxjs';
import { Avis, Entreprise } from '../entreprises/entreprise.model';
import { EntrepriseService } from '../entreprises/entreprise.service';
import { Offre } from '../offres/offre.model';
import { OffreService } from '../offres/offre.service';
import { TestsService, TestSummary } from '../tests/tests.service';
import { Role } from '../user/user.model';

export interface AvisPublic extends Avis {
  entrepriseNom: string;
}

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './landing.html',
  styleUrls: ['./landing.css']
})
export class Landing implements OnInit, AfterViewInit, OnDestroy {
  @Input() role: Role | null = null;
  @Input() loggedIn = false;
  @Input() set entreprisesInput(value: Entreprise[]) {
    if (value && value.length > 0) {
      this.entreprises.set(value);
      this.entreprisesLoaded.set(true);
    }
  }

  @Output() creerCompte = new EventEmitter<void>();
  @Output() voirOffres = new EventEmitter<void>();
  @Output() offresRecommandees = new EventEmitter<void>();
  @Output() passerTest = new EventEmitter<void>();
  @Output() publierOffre = new EventEmitter<void>();
  @Output() candidaturesRecues = new EventEmitter<void>();
  @Output() ouvrirBackOffice = new EventEmitter<void>();
  @Output() voirEntreprise = new EventEmitter<Entreprise>();
  @Output() voirAnnuaire = new EventEmitter<void>();

  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly offreService = inject(OffreService);
  private readonly entrepriseService = inject(EntrepriseService);
  private readonly testsService = inject(TestsService);

  private observer?: IntersectionObserver;
  private counterTimers: number[] = [];

  readonly offres = signal<Offre[]>([]);
  readonly offresLoading = signal(true);
  readonly offresError = signal('');
  readonly offresCount = signal<number | null>(null);

  readonly entreprises = signal<Entreprise[]>([]);
  readonly entreprisesLoaded = signal(false);
  readonly entreprisesCount = computed(() => (this.entreprisesLoaded() ? this.entreprises().length : null));

  readonly testsCount = signal<number | null>(null);
  readonly avisRecents = signal<AvisPublic[]>([]);

  readonly animOffres = signal(0);
  readonly animEntreprises = signal(0);
  readonly animTests = signal(0);

  readonly imgErrors = signal<Record<string, boolean>>({});

  readonly hasStats = computed(
    () => this.offresCount() !== null || this.entreprisesCount() !== null || this.testsCount() !== null
  );
  readonly dernieresOffres = computed(() =>
    this.offres()
      .filter((o) => o.statut === 'PUBLIEE')
      .slice(0, 6)
  );
  readonly entreprisesUne = computed(() => this.entreprises().slice(0, 6));

  ngOnInit(): void {
    this.chargerDonnees();
  }

  ngAfterViewInit(): void {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const elements = (this.host.nativeElement as HTMLElement).querySelectorAll('.reveal');
    if (prefersReduced || typeof IntersectionObserver === 'undefined') {
      elements.forEach((el: Element) => el.classList.add('visible'));
      return;
    }
    this.observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) {
            entry.target.classList.add('visible');
            this.observer?.unobserve(entry.target);
          }
        }
      },
      { threshold: 0.12 }
    );
    elements.forEach((el: Element) => this.observer?.observe(el));
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
    for (const id of this.counterTimers) {
      cancelAnimationFrame(id);
    }
  }

  chargerDonnees(): void {
    this.offresLoading.set(true);
    this.offresError.set('');

    this.offreService.lister().subscribe({
      next: (liste) => {
        this.offres.set(liste);
        const publiees = liste.filter((o) => o.statut === 'PUBLIEE').length;
        this.offresCount.set(publiees);
        this.animerCompteur(publiees, this.animOffres);
        this.offresLoading.set(false);
      },
      error: (err) => {
        this.offresLoading.set(false);
        this.offresCount.set(null);
        this.offresError.set(
          err?.status === 401
            ? 'Connectez-vous pour consulter les dernières offres publiées.'
            : 'Impossible de charger les offres pour le moment.'
        );
      }
    });

    if (!this.entreprisesLoaded()) {
      this.entrepriseService.list().pipe(catchError(() => of(null))).subscribe((liste) => {
        if (liste) {
          this.entreprises.set(liste);
          this.entreprisesLoaded.set(true);
          this.animerCompteur(liste.length, this.animEntreprises);
          this.chargerAvisPublics(liste.slice(0, 3));
        }
      });
    } else {
      const liste = this.entreprises();
      this.animerCompteur(liste.length, this.animEntreprises);
      this.chargerAvisPublics(liste.slice(0, 3));
    }

    this.testsService.list().pipe(catchError(() => of(null as TestSummary[] | null))).subscribe((tests) => {
      if (tests) {
        this.testsCount.set(tests.length);
        this.animerCompteur(tests.length, this.animTests);
      } else {
        this.testsCount.set(null);
      }
    });
  }

  private chargerAvisPublics(echantillon: Entreprise[]): void {
    if (echantillon.length === 0) return;
    forkJoin(
      echantillon.map((e) =>
        this.entrepriseService.listAvis(e.id).pipe(catchError(() => of([] as Avis[])))
      )
    ).subscribe((groupes) => {
      const publies: AvisPublic[] = [];
      groupes.forEach((avisList, idx) => {
        const nom = echantillon[idx].nom;
        for (const a of avisList) {
          if (a.statut === 'PUBLIE') {
            publies.push({ ...a, entrepriseNom: nom });
          }
        }
      });
      this.avisRecents.set(publies.slice(0, 3));
    });
  }

  private animerCompteur(cible: number, targetSignal: { set(v: number): void }): void {
    if (cible <= 0 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      targetSignal.set(cible);
      return;
    }
    const duree = 550;
    const debut = performance.now();
    const step = (now: number) => {
      const t = Math.min(1, (now - debut) / duree);
      targetSignal.set(Math.round(cible * (1 - Math.pow(1 - t, 3))));
      if (t < 1) {
        this.counterTimers.push(requestAnimationFrame(step));
      }
    };
    this.counterTimers.push(requestAnimationFrame(step));
  }

  onImgError(cle: string): void {
    this.imgErrors.update((m) => ({ ...m, [cle]: true }));
  }

  hasImgError(cle: string): boolean {
    return !!this.imgErrors()[cle];
  }

  formatNote(note: number): string {
    return note > 0 ? note.toFixed(1) : '—';
  }
}
