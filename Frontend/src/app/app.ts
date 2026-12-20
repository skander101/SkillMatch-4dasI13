import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, HostListener, inject, OnDestroy, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from './user/auth.service';
import { NotificationItem, NotificationService } from './user/notification.service';
import { Role } from './user/user.model';
import { BackOffice } from './backoffice/backoffice';
import { Offres } from './offres/offres';
import { Candidatures } from './candidatures/candidatures';
import { ProfilPage } from './profil/profil';
import { CvPage } from './cv/cv';
import { FrontofficeTests, FrontofficeTestsView } from './tests/frontoffice-tests';
import { Avis, Entreprise, SubmitAvisRequest } from './entreprises/entreprise.model';
import { EntrepriseService } from './entreprises/entreprise.service';
import { AlertesService } from './alertes/alertes.service';
import { AlertesView, FrontofficeAlertes, OffreResume } from './alertes/frontoffice-alertes';
import { OffreService } from './offres/offre.service';
import { MessagerieComponent } from './messagerie/messagerie';
import { Landing } from './landing/landing';

interface NavService {
  id: string;
  label: string;
  full: string;
  items: string[];
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, BackOffice, Offres, Candidatures, ProfilPage, CvPage, FrontofficeTests, FrontofficeAlertes, MessagerieComponent, Landing],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit, OnDestroy {
  readonly navServices: NavService[] = [
    {
      id: 'offres',
      label: 'Offres',
      full: 'Offres & Candidatures',
      items: [
        'Voir les offres', 'Voir les candidatures'
      ]
    },
    {
      id: 'profils',
      label: 'Profils',
      full: 'Profils & CV',
      items: [
        'Compléter mon profil',
        'Compétences & badges',
        'Créer mon CV',
        'Complétude du profil'
      ]
    },
    {
      id: 'entreprises',
      label: 'Entreprises',
      full: 'Entreprises & Avis',
      items: [
        'Annuaire des entreprises',
        'Publier un avis',
        'Consulter les évaluations',
        'Modérer les avis'
      ]
    },
    {
      id: 'tests',
      label: 'Tests',
      full: 'Tests & Compétences',
      items: ['Tests disponibles']
    },
    {
      id: 'alertes',
      label: 'Alertes',
      full: 'Alertes & Favoris',
      items: [
        'Créer une alerte emploi',
        'Gérer mes alertes',
        'Sauvegarder une offre',
        'Mes favoris'
      ]
    },
    {
      id: 'messagerie',
      label: 'Messagerie',
      full: 'Messagerie',
      items: [
        'Conversations',
        'Envoyer un message',
        'Historique des messages',
        'Messagerie recruteur'
      ]
    }
  ];
  readonly openNav = signal<string | null>(null);
  readonly mobileNavOpen = signal(false);
  readonly mobileSection = signal<string | null>(null);
  readonly userMenuOpen = signal(false);
  private readonly activeSection = signal<'entreprises' | 'apropos' | null>(null);
  private navCloseTimer?: number;
  readonly navMessage = signal('');
  readonly notificationsOpen = signal(false);
  readonly notifications = signal<NotificationItem[]>([]);
  readonly notificationsLoading = signal(false);
  readonly notificationsError = signal('');
  private readonly serverUnreadCount = signal<number | null>(null);
  readonly unreadCount = computed(() => this.serverUnreadCount() ?? this.notifications().filter((n) => !n.lu).length);
  readonly notificationToast = signal<NotificationItem | null>(null);
  readonly notificationsMuted = signal(localStorage.getItem('skillmatch.notifications.muted') === '1');
  private readonly baseTitle = document.title;
  private notifPollTimer?: number;
  private notifStream?: AbortController;
  private notifReconnectTimer?: number;
  private notifReconnectDelay = 1000;
  private notificationToastTimer?: number;
  private notificationAudio?: HTMLAudioElement;
  private navMessageTimer?: number;
  private readonly onSessionExpired = (): void => {
    this.logout();
    this.page.set('accueil');
    location.hash = 'accueil';
    this.openAuth('connexion');
    this.infoMessage.set('Votre session a expiré. Veuillez vous reconnecter.');
  };
  readonly searchTerm = signal('');
  readonly rechercheOffres = signal('');
  readonly offreSort = signal('dateExpiration');
  readonly candidaturesVersion = signal(0);
  readonly authMode = signal<'connexion' | 'inscription' | null>(null);
  readonly infoMessage = signal('');
  private readonly auth = inject(AuthService);
  private readonly notificationService = inject(NotificationService);
  private readonly entrepriseService = inject(EntrepriseService);
  private readonly alertesApi = inject(AlertesService);
  private readonly offreService = inject(OffreService);
  readonly alertesView = signal<AlertesView | null>(null);
  readonly favorites = this.alertesApi.favoriOfferIds;
  readonly offresResume = signal<OffreResume[]>([]);
  readonly currentUser = this.auth.currentUser;
  readonly isLoggedIn = this.auth.isLoggedIn;
  readonly isAdmin = this.auth.isAdmin;
  readonly isCandidat = computed(() => this.isLoggedIn() && this.currentUser()?.role === 'CANDIDAT');
  readonly backOfficeOpen = signal(this.auth.isAdmin());
  readonly profileOpen = signal(false);
  readonly cvOpen = signal(false);
  readonly page = signal(this.auth.isLoggedIn() ? (location.hash === '#candidatures' ? 'candidatures' : 'offres') : 'accueil');
  readonly testsView = signal<FrontofficeTestsView | null>(null);
  private readonly testsFrontoffice = viewChild(FrontofficeTests);
  readonly testsNavigation = computed(() => {
    const role = this.currentUser()?.role;
    if (role === 'CANDIDAT') return ['Tests disponibles', 'Mes résultats'];
    if (role === 'RECRUTEUR' || role === 'ADMIN') return ['Tests disponibles', 'Vérifier une réussite'];
    return ['Tests disponibles'];
  });
  readonly messagerieOpen = signal(false);
  readonly messagerieTarget = signal<string | null>(null);
  readonly authEmail = signal('');
  readonly authPassword = signal('');
  readonly authName = signal('');
  readonly authRole = signal<Role>('CANDIDAT');
  readonly authError = signal('');
  readonly authLoading = signal(false);

  constructor() {
    effect(() => {
      const count = this.unreadCount();
      document.title = count > 0 ? `(${count}) ${this.baseTitle}` : this.baseTitle;
    });
  }

  readonly entreprises = signal<Entreprise[]>([]);
  readonly entreprisesLoading = signal(false);
  readonly entreprisesError = signal('');
  readonly entrepriseSecteur = signal('');
  readonly entrepriseVille = signal('');
  readonly secteurs = computed(() => [...new Set(this.entreprises().map((entreprise) => entreprise.secteur))].sort());
  readonly villes = computed(() => [...new Set(this.entreprises().map((entreprise) => entreprise.ville))].sort());
  readonly filteredEntreprises = computed(() => {
    const secteur = this.entrepriseSecteur();
    const ville = this.entrepriseVille();
    return this.entreprises().filter((entreprise) => (!secteur || entreprise.secteur === secteur) && (!ville || entreprise.ville === ville));
  });
  readonly avisModal = signal<{ mode: 'list' | 'form'; entreprise: Entreprise } | null>(null);
  readonly selectedEntrepriseAvis = signal<Avis[]>([]);
  readonly approvedAvis = computed(() => this.selectedEntrepriseAvis().filter((avis) => avis.statut === 'PUBLIE'));
  readonly avisLoading = signal(false);
  readonly avisSaving = signal(false);
  readonly avisNote = signal(5);
  readonly avisCommentaire = signal('');
  readonly avisError = signal('');
  readonly avisSuccess = signal('');

  ngOnInit(): void {
    window.addEventListener('skillmatch:session-expired', this.onSessionExpired);
    this.loadEntreprises();
    this.auth.handleKeycloakCallback().subscribe({
      next: (session) => {
        if (session) {
          if (this.isAdmin()) this.backOfficeOpen.set(true);
          this.loadNotifications();
          this.startNotificationStream();
          if (this.isCandidat()) {
            this.loadFavorites();
            this.loadOffresResume();
          }
          this.showMessage(`Bienvenue ${session.user.nom} — rôle ${session.user.role}`);
        }
      },
      error: () => this.showMessage('Connexion Keycloak impossible pour le moment.')
    });
    if (this.isLoggedIn()) {
      this.loadNotifications();
      this.startNotificationStream();
    }
    this.notifPollTimer = window.setInterval(() => {
      if (this.isLoggedIn()) {
        this.loadNotifications(false);
      }
    }, 30000);
    if (this.isCandidat()) {
      this.loadFavorites();
      this.loadOffresResume();
    }
  }

  ngOnDestroy(): void {
    window.removeEventListener('skillmatch:session-expired', this.onSessionExpired);
    this.stopNotificationStream();
    window.clearTimeout(this.notificationToastTimer);
    if (this.notifPollTimer) {
      clearInterval(this.notifPollTimer);
    }
  }

  naviguer(page: string): void {
    this.page.set(page);
    this.alertesView.set(null);
    this.testsView.set(null);
    this.activeSection.set(null);
    location.hash = page;
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  @HostListener('window:hashchange')
  lirePage(): void {
    const page = location.hash.slice(1);
    if (page === 'offres' || page === 'candidatures' || page === 'accueil') {
      this.page.set(page);
    }
    this.activeSection.set(page === 'apropos' ? 'apropos' : page === 'entreprises' ? 'entreprises' : null);
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false);
  }

  libelleMenu(usage: string): string {
    if (usage === 'Voir les offres') return this.currentUser()?.role === 'RECRUTEUR' ? 'Mes offres' : 'Découvrir les offres';
    if (usage === 'Voir les candidatures') return this.currentUser()?.role === 'RECRUTEUR' ? 'Candidatures reçues' : 'Mes candidatures';
    return usage;
  }
  navLabel(service: NavService): string {
    return service.id === 'offres' ? 'Offres & candidatures' : service.label;
  }
  isAccueilActive(): boolean {
    return this.page() === 'accueil' && !this.testsView() && !this.alertesView() && !this.messagerieOpen() && this.activeSection() === null;
  }
  isServiceActive(id: string): boolean {
    switch (id) {
      case 'offres': return this.activeSection() === null && !this.testsView() && !this.alertesView() && !this.messagerieOpen() && (this.page() === 'offres' || this.page() === 'candidatures');
      case 'profils': return this.profileOpen() || this.cvOpen();
      case 'entreprises': return this.activeSection() === 'entreprises';
      case 'tests': return !!this.testsView();
      case 'alertes': return !!this.alertesView();
      case 'messagerie': return this.messagerieOpen();
      default: return false;
    }
  }
  isAproposActive(): boolean { return this.activeSection() === 'apropos'; }
  onNavHover(id: string): void {
    if (!window.matchMedia('(hover: hover) and (min-width: 1101px)').matches) return;
    window.clearTimeout(this.navCloseTimer);
    this.openNav.set(id);
  }
  onNavLeave(id: string): void {
    if (this.openNav() !== id) return;
    window.clearTimeout(this.navCloseTimer);
    this.navCloseTimer = window.setTimeout(() => {
      if (this.openNav() === id) this.openNav.set(null);
    }, 180);
  }
  toggleNav(id: string): void {
    window.clearTimeout(this.navCloseTimer);
    this.openNav.update((current) => current === id ? null : id);
    this.userMenuOpen.set(false);
    this.notificationsOpen.set(false);
  }
  closeNav(): void { this.openNav.set(null); }
  toggleMobileNav(): void {
    this.mobileNavOpen.update((open) => !open);
    this.mobileSection.set(null);
    this.openNav.set(null);
    this.userMenuOpen.set(false);
    this.notificationsOpen.set(false);
  }
  toggleMobileSection(id: string): void {
    this.mobileSection.update((current) => current === id ? null : id);
  }
  toggleUserMenu(): void {
    this.userMenuOpen.update((open) => !open);
    this.openNav.set(null);
    this.notificationsOpen.set(false);
    this.mobileNavOpen.set(false);
    this.mobileSection.set(null);
  }
  onApropos(): void {
    this.activeSection.set('apropos');
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false);
  }
  @HostListener('document:click')
  onDocumentClick(): void { this.closeNav(); this.notificationsOpen.set(false); this.userMenuOpen.set(false); }
  @HostListener('document:keydown.escape')
  onEscape(): void { this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false); this.notificationsOpen.set(false); this.closeModal(); }
  toggleNotifications(): void {
    this.notificationsOpen.update((open) => !open);
    this.closeNav();
    this.mobileNavOpen.set(false);
    this.mobileSection.set(null);
    this.userMenuOpen.set(false);
    if (this.notificationsOpen() && this.isLoggedIn()) {
      this.loadNotifications();
    }
  }
  loadNotifications(showLoading = true): void {
    if (!this.isLoggedIn()) {
      this.notifications.set([]);
      this.notificationsLoading.set(false);
      this.notificationsError.set('');
      return;
    }
    this.notificationsError.set('');
    if (showLoading && this.notifications().length === 0) {
      this.notificationsLoading.set(true);
    }
    this.notificationService.getMyNotifications().subscribe({
      next: (items) => {
        this.notifications.set(items);
        this.serverUnreadCount.set(null);
        this.notificationsLoading.set(false);
      },
      error: () => {
        this.notificationsLoading.set(false);
        this.notificationsError.set('Impossible de charger les notifications.');
      }
    });
  }
  toggleNotificationSound(): void {
    this.notificationsMuted.update((muted) => {
      const next = !muted;
      localStorage.setItem('skillmatch.notifications.muted', next ? '1' : '0');
      return next;
    });
  }

  dismissNotificationToast(event?: Event): void {
    event?.stopPropagation();
    window.clearTimeout(this.notificationToastTimer);
    this.notificationToast.set(null);
  }

  private startNotificationStream(): void {
    if (!this.isLoggedIn() || this.notifStream) {
      return;
    }
    const token = this.auth.token();
    if (!token) {
      return;
    }
    const controller = new AbortController();
    this.notifStream = controller;
    this.notificationService.streamNotifications(token, {
      onNotification: (notification) => this.handleLiveNotification(notification),
      onUnreadCount: (count) => this.serverUnreadCount.set(count),
      onConnected: () => {
        this.notifReconnectDelay = 1000;
      }
    }, controller.signal)
      .catch(() => {})
      .finally(() => {
        if (this.notifStream !== controller) {
          return;
        }
        this.notifStream = undefined;
        if (!controller.signal.aborted) {
          this.scheduleNotificationReconnect();
        }
      });
  }

  private stopNotificationStream(): void {
    window.clearTimeout(this.notifReconnectTimer);
    this.notifReconnectTimer = undefined;
    this.notifStream?.abort();
    this.notifStream = undefined;
  }

  private scheduleNotificationReconnect(): void {
    if (!this.isLoggedIn()) {
      return;
    }
    const delay = this.notifReconnectDelay;
    this.notifReconnectDelay = Math.min(delay * 2, 30000);
    this.notifReconnectTimer = window.setTimeout(() => this.startNotificationStream(), delay);
  }

  private handleLiveNotification(notification: NotificationItem): void {
    if (!notification?.id) {
      return;
    }
    this.notifications.update((list) => {
      const index = list.findIndex((item) => item.id === notification.id);
      if (index < 0) {
        return [notification, ...list];
      }
      const next = [...list];
      next[index] = notification;
      return next;
    });
    this.serverUnreadCount.set(null);
    this.playNotificationSound();
    this.showNotificationToast(notification);
  }

  private showNotificationToast(notification: NotificationItem): void {
    this.notificationToast.set(notification);
    window.clearTimeout(this.notificationToastTimer);
    this.notificationToastTimer = window.setTimeout(() => this.notificationToast.set(null), 6000);
  }

  private playNotificationSound(): void {
    if (this.notificationsMuted()) {
      return;
    }
    try {
      this.notificationAudio ??= new Audio('assets/notification.wav');
      this.notificationAudio.currentTime = 0;
      this.notificationAudio.volume = 0.35;
      void this.notificationAudio.play().catch(() => {});
    } catch {
      // Audio indisponible : la notification reste visible.
    }
  }

  markAllRead(): void {
    if (!this.isLoggedIn()) return;
    this.notificationService.markAllAsRead().subscribe({
      next: () => {
        this.notifications.update((list) => list.map((n) => ({ ...n, lu: true })));
        this.serverUnreadCount.set(0);
      },
      error: () => {}
    });
  }
  onNotification(notif: NotificationItem): void {
    this.notificationsOpen.set(false);
    this.markNotificationsRead([notif]);
    const conversationId = this.messagerieConversationId(notif.lien ?? null);
    if (conversationId) {
      this.ouvrirConversationDepuisNotification(conversationId);
      return;
    }
    if (notif.lien === '/candidatures' || notif.lien === '#candidatures') {
      this.naviguer('candidatures');
      this.candidaturesVersion.set(this.candidaturesVersion() + 1);
      return;
    }
    this.showMessage(`${this.notificationTitle(notif)} — ${notif.message}`);
  }
  onConversationOpened(conversationId: string): void {
    this.markConversationNotificationsRead(conversationId);
  }
  notificationTitle(notif: NotificationItem): string {
    const titre = notif.titre?.trim();
    return titre ? titre : this.notificationTypeLabel(notif.type);
  }
  notificationTypeLabel(type: string | null | undefined): string {
    switch ((type ?? '').toUpperCase()) {
      case 'MESSAGESENT':
      case 'MESSAGE_RECEIVED':
        return 'Nouveau message';
      case 'APPLICATIONSUBMITTED':
      case 'APPLICATION_RECEIVED':
        return 'Nouvelle candidature';
      case 'STATUSCHANGED':
      case 'APPLICATION_STATUS':
        return 'Candidature';
      case 'ALERTMATCHED':
      case 'ALERT_MATCHED':
        return 'Nouvelle offre pour vous';
      case 'TESTPASSED':
      case 'TEST_PASSED':
        return 'Test réussi';
      default:
        return 'Notification';
    }
  }
  notificationInitials(notif: NotificationItem): string {
    const parts = this.notificationTitle(notif).trim().split(/\s+/).filter(Boolean);
    return parts.slice(0, 2).map((part) => part.charAt(0)).join('').toUpperCase() || '?';
  }
  private messagerieConversationId(lien: string | null): string | null {
    if (!lien) return null;
    const match = /^\/messagerie\/([^/?#]+)/.exec(lien);
    return match ? decodeURIComponent(match[1]) : null;
  }
  private ouvrirConversationDepuisNotification(conversationId: string): void {
    this.markConversationNotificationsRead(conversationId);
    this.messagerieTarget.set(conversationId);
    this.backOfficeOpen.set(false);
    this.closeNav();
    this.mobileNavOpen.set(false);
    this.mobileSection.set(null);
    this.userMenuOpen.set(false);
    this.messagerieOpen.set(true);
  }
  private markConversationNotificationsRead(conversationId: string): void {
    const lien = `/messagerie/${conversationId}`;
    this.markNotificationsRead(this.notifications().filter((n) => !n.lu && n.lien === lien));
  }
  private markNotificationsRead(notifications: NotificationItem[]): void {
    const ids = new Set(notifications.filter((n) => !n.lu).map((n) => n.id));
    if (!ids.size) return;
    this.notifications.update((list) => list.map((n) => (ids.has(n.id) ? { ...n, lu: true } : n)));
    this.serverUnreadCount.set(null);
    ids.forEach((id) => this.notificationService.markAsRead(id).subscribe({ error: () => {} }));
  }
  formatRelativeDate(iso: string): string {
    if (!iso) return '';
    const parsed = Date.parse(iso);
    if (!Number.isFinite(parsed)) return iso.slice(0, 16).replace('T', ' ');
    const diffSec = Math.max(0, Math.floor((Date.now() - parsed) / 1000));
    if (diffSec < 60) return "à l'instant";
    const diffMin = Math.floor(diffSec / 60);
    if (diffMin < 60) return `il y a ${diffMin} min`;
    const diffH = Math.floor(diffMin / 60);
    if (diffH < 24) return `il y a ${diffH} h`;
    const diffD = Math.floor(diffH / 24);
    if (diffD < 7) return `il y a ${diffD} j`;
    return new Date(parsed).toLocaleDateString('fr-FR');
  }
  onNavAction(serviceId: string, label: string): void {
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.notificationsOpen.set(false); this.userMenuOpen.set(false); this.messagerieOpen.set(false);
    this.activeSection.set(serviceId === 'entreprises' ? 'entreprises' : null);
    if (serviceId === 'alertes') { this.onAlertesAction(label); return; }
    if (serviceId === 'tests') {
      const vue = label === 'Mes résultats' ? 'resultats'
        : label === 'Vérifier une réussite' ? 'verification' : 'catalogue';
      this.openTests(vue);
      return;
    }
    if (serviceId === 'offres') {
      if (!this.isLoggedIn()) this.openAuth('connexion');
      else this.naviguer(label === 'Voir les offres' ? 'offres' : 'candidatures');
      return;
    }
    if (serviceId === 'profils') {
      if (label === 'Créer mon CV') this.openCv();
      else this.openProfile();
      return;
    }
    const service = this.navServices.find((item) => item.id === serviceId);
    if (serviceId === 'entreprises') {
      document.getElementById('entreprises')?.scrollIntoView({ behavior: 'smooth' });
      this.showMessage(`${service?.full ?? serviceId} · ${label} — annuaire public connecté à l'API.`);
      return;
    }
    if (serviceId === 'messagerie') {
      if (!this.isLoggedIn()) {
        this.openAuth('connexion');
        this.showMessage('Connectez-vous pour accéder à la messagerie.');
        return;
      }
      this.backOfficeOpen.set(false);
      this.messagerieTarget.set(null);
      this.messagerieOpen.set(true);
      return;
    }
    this.showMessage(`${service?.full ?? serviceId} · ${label} — à brancher sur l'API Spring Boot.`);
  }
  openTests(vue: FrontofficeTestsView): void {
    const role = this.currentUser()?.role;
    if (vue === 'resultats' && role !== 'CANDIDAT') {
      if (!this.isLoggedIn()) this.openAuth('connexion');
      this.showMessage('Espace réservé aux candidats.');
      return;
    }
    if (vue === 'verification' && role !== 'RECRUTEUR' && role !== 'ADMIN') {
      if (!this.isLoggedIn()) this.openAuth('connexion');
      this.showMessage('Espace réservé aux recruteurs et administrateurs.');
      return;
    }
    this.navMessage.set('');
    this.activeSection.set(null);
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false);
    if (vue === 'catalogue') this.testsFrontoffice()?.fermerDetail();
    this.testsView.set(vue);
    window.scrollTo(0, 0);
  }
  openHome(): void {
    this.page.set('accueil');
    location.hash = 'accueil';
    this.alertesView.set(null);
    this.testsView.set(null);
    this.messagerieOpen.set(false);
    this.messagerieTarget.set(null);
    this.activeSection.set(null);
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false); this.notificationsOpen.set(false);
    window.scrollTo(0, 0);
  }

  allerAnnuaire(): void {
    document.getElementById('entreprises')?.scrollIntoView({ behavior: 'smooth' });
  }
  private onAlertesAction(label: string): void {
    if (label === 'Sauvegarder une offre') {
      this.openHome();
      this.naviguer('offres');
      this.showMessage('Cliquez sur ♡ d\'une offre pour la sauvegarder dans vos favoris.');
      window.setTimeout(() => document.getElementById('offres')?.scrollIntoView({ behavior: 'smooth' }));
      return;
    }
    this.openAlertes(label === 'Mes favoris' ? 'favoris' : 'alertes');
  }
  openAlertes(vue: AlertesView): void {
    if (!this.isLoggedIn()) {
      this.openAuth('connexion');
      this.showMessage('Connectez-vous en tant que candidat pour accéder aux alertes et favoris.');
      return;
    }
    if (!this.isCandidat()) {
      this.showMessage('Espace réservé aux candidats.');
      return;
    }
    this.alertesView.set(vue);
    this.testsView.set(null);
    this.activeSection.set(null);
    this.closeNav(); this.mobileNavOpen.set(false); this.mobileSection.set(null); this.userMenuOpen.set(false);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
  showOffers(): void {
    this.openHome();
    this.naviguer('offres');
    window.setTimeout(() => document.getElementById('offres')?.scrollIntoView({ behavior: 'smooth' }));
  }
  private loadFavorites(): void {
    this.alertesApi.chargerFavoris().subscribe({ error: () => this.alertesApi.viderFavoris() });
  }
  private loadOffresResume(): void {
    this.offreService.lister().subscribe({
      next: (offres) => this.offresResume.set(offres.map((offre) => ({
        id: offre.id,
        title: offre.titre,
        company: offre.nomEntreprise ?? 'Entreprise non renseignée',
        location: offre.localisation ?? 'Localisation non précisée',
        contract: offre.contrat
      }))),
      error: () => this.offresResume.set([])
    });
  }
  private showMessage(text: string): void {
    this.navMessage.set(text);
    window.clearTimeout(this.navMessageTimer);
    this.navMessageTimer = window.setTimeout(() => this.navMessage.set(''), 5000);
  }
  onSearch(): void {
    this.rechercheOffres.set(this.searchTerm().trim());
    if (!this.isLoggedIn()) this.openAuth('connexion');
    else this.naviguer('offres');
  }

  closeModal(): void {
    this.authMode.set(null);
    this.infoMessage.set('');
    this.authError.set('');
    this.authLoading.set(false);
    this.avisModal.set(null);
    this.selectedEntrepriseAvis.set([]);
    this.avisLoading.set(false);
    this.avisSaving.set(false);
    this.avisNote.set(5);
    this.avisCommentaire.set('');
    this.avisError.set('');
    this.avisSuccess.set('');
  }

  openAuth(mode: 'connexion' | 'inscription'): void {
    this.closeModal();
    this.authMode.set(mode);
    this.infoMessage.set('');
    this.authError.set('');
    this.authLoading.set(false);
  }

  loadEntreprises(): void {
    this.entreprisesLoading.set(true);
    this.entreprisesError.set('');
    this.entrepriseService.list().subscribe({
      next: (entreprises) => {
        this.entreprises.set(entreprises);
        this.entreprisesLoading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.entreprisesLoading.set(false);
        this.entreprisesError.set(this.readError(error));
      }
    });
  }

  resetEntrepriseFilters(): void { this.entrepriseSecteur.set('');this.entrepriseVille.set(''); }

  formatNote(note: number): string { return note.toFixed(2).replace('.', ','); }

  showAvis(entreprise: Entreprise): void {
    this.authMode.set(null);
    this.avisModal.set({ mode: 'list', entreprise });
    this.avisError.set('');
    this.avisSuccess.set('');
    this.loadAvis(entreprise);
  }

  openAvisForm(entreprise: Entreprise): void {
    if (!this.isLoggedIn()) {
      this.openAuth('connexion');
      this.infoMessage.set('Connectez-vous pour publier un avis.');
      return;
    }
    if (this.isAdmin()) {
      this.showMessage('Un administrateur ne peut pas publier d’avis.');
      return;
    }
    this.authMode.set(null);
    this.avisModal.set({ mode: 'form', entreprise });
    this.avisNote.set(5);
    this.avisCommentaire.set('');
    this.avisError.set('');
    this.avisSuccess.set('');
  }

  setAvisNote(value: string): void { this.avisNote.set(Number(value)); }

  submitAvis(): void {
    const modal = this.avisModal();
    const note = this.avisNote();
    const commentaire = this.avisCommentaire().trim();
    if (!modal || modal.mode !== 'form' || this.avisSaving()) { return; }
    if (!Number.isInteger(note) || note < 1 || note > 5) {
      this.avisError.set('La note doit être comprise entre 1 et 5.');
      return;
    }
    if (!commentaire) {
      this.avisError.set('Le commentaire est obligatoire.');
      return;
    }
    this.avisSaving.set(true);
    this.avisError.set('');
    this.avisSuccess.set('');
    const request: SubmitAvisRequest = { note, commentaire };
    this.entrepriseService.submitAvis(modal.entreprise.id, request).subscribe({
      next: () => {
        this.avisSaving.set(false);
        this.avisCommentaire.set('');
        this.avisSuccess.set('Votre avis a été envoyé en modération.');
        this.loadAvis(modal.entreprise);
        this.loadEntreprises();
      },
      error: (error: HttpErrorResponse) => {
        this.avisSaving.set(false);
        this.avisError.set(error.status === 409
          ? 'Vous avez déjà publié un avis pour cette entreprise.'
          : this.readError(error));
      }
    });
  }

  private loadAvis(entreprise: Entreprise): void {
    this.avisLoading.set(true);
    this.avisError.set('');
    this.selectedEntrepriseAvis.set([]);
    this.entrepriseService.listAvis(entreprise.id).subscribe({
      next: (avis) => {
        this.selectedEntrepriseAvis.set(avis);
        this.avisLoading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.avisLoading.set(false);
        this.avisError.set(this.readError(error));
      }
    });
  }

  private readError(error: HttpErrorResponse): string {
    return error.error?.message ?? error.error?.detail ?? error.message ?? 'Service indisponible pour le moment.';
  }

  setRole(value: string): void {
    this.authRole.set(value === 'RECRUTEUR' ? 'RECRUTEUR' : 'CANDIDAT');
  }

  submitAuth(mode: 'connexion' | 'inscription'): void {
    this.authError.set('');
    this.authLoading.set(true);
    const request$ = mode === 'connexion'
      ? this.auth.login({ email: this.authEmail(), password: this.authPassword() })
      : this.auth.register({
          nom: this.authName(),
          email: this.authEmail(),
          password: this.authPassword(),
          role: this.authRole()
        });

    request$.subscribe({
      next: () => {
        this.authLoading.set(false);
        this.closeModal();
        if (this.isAdmin()) this.backOfficeOpen.set(true);
        this.loadNotifications();
        this.startNotificationStream();
        if (this.isCandidat()) {
          this.loadFavorites();
          this.loadOffresResume();
        }
        this.naviguer('offres');
        this.showMessage(`Bienvenue ${this.currentUser()?.nom ?? ''} — rôle ${this.currentUser()?.role ?? ''}`);
      },
      error: (error) => {
        this.authLoading.set(false);
        this.authError.set(error?.error?.message ?? error?.error?.detail ?? error?.message ?? 'Service utilisateur indisponible pour le moment.');
      }
    });
  }

  loginWithKeycloak(): void {
    void this.auth.loginWithKeycloak();
  }

  logout(): void {
    this.auth.logout();
    this.stopNotificationStream();
    this.notifReconnectDelay = 1000;
    window.clearTimeout(this.notificationToastTimer);
    this.notificationToast.set(null);
    this.serverUnreadCount.set(null);
    this.notifications.set([]);
    this.backOfficeOpen.set(false);
    this.profileOpen.set(false);
    this.cvOpen.set(false);
    this.alertesApi.viderFavoris();
    this.alertesView.set(null);
    this.offresResume.set([]);
    this.testsView.set(null);
    this.messagerieOpen.set(false);
    this.messagerieTarget.set(null);
    this.activeSection.set(null);
    this.userMenuOpen.set(false);
    this.mobileSection.set(null);
    this.naviguer('accueil');
    this.showMessage('Vous êtes déconnecté.');
  }

  goHome(event?: Event): void {
    event?.preventDefault();
    this.openHome();
  }

  openBackOffice(): void {
    if (!this.isAdmin()) {
      this.showMessage('Accès au back office réservé aux administrateurs.');
      return;
    }
    this.backOfficeOpen.set(true);
    this.profileOpen.set(false);
    this.cvOpen.set(false);
    this.messagerieOpen.set(false);
    this.messagerieTarget.set(null);
    this.userMenuOpen.set(false);
    this.mobileSection.set(null);
  }

  closeBackOffice(): void { this.backOfficeOpen.set(false); }

  openProfile(): void {
    this.closeNav();
    this.mobileNavOpen.set(false);
    this.mobileSection.set(null);
    this.notificationsOpen.set(false);
    this.userMenuOpen.set(false);
    if (!this.isLoggedIn()) {
      this.openAuth('connexion');
      this.infoMessage.set('Connectez-vous pour consulter votre profil.');
      return;
    }
    this.backOfficeOpen.set(false);
    this.cvOpen.set(false);
    this.profileOpen.set(true);
  }

  closeProfile(): void { this.profileOpen.set(false); }

  openCv(): void {
    this.closeNav();
    this.mobileNavOpen.set(false);
    this.mobileSection.set(null);
    this.notificationsOpen.set(false);
    this.userMenuOpen.set(false);
    if (!this.isLoggedIn()) {
      this.openAuth('connexion');
      this.infoMessage.set('Connectez-vous pour gérer votre CV.');
      return;
    }
    this.backOfficeOpen.set(false);
    this.profileOpen.set(false);
    this.cvOpen.set(true);
  }

  closeCv(): void { this.cvOpen.set(false); }
}
