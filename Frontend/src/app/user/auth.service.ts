import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { computed, Injectable, inject, signal } from '@angular/core';
import { map, Observable, of, switchMap, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthResponse, LoginRequest, RegisterRequest, User } from './user.model';

const TOKEN_KEY = 'skillmatch.jwt';
const USER_KEY = 'skillmatch.user';
const PKCE_VERIFIER_KEY = 'skillmatch.pkce_verifier';
const OAUTH_STATE_KEY = 'skillmatch.oauth_state';

interface KeycloakTokenResponse {
  access_token: string;
  id_token?: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;
  private readonly keycloakBase = `${environment.keycloakUrl}/realms/${environment.keycloakRealm}/protocol/openid-connect`;

  readonly token = signal<string | null>(localStorage.getItem(TOKEN_KEY));
  readonly currentUser = signal<User | null>(this.readStoredUser());
  readonly isLoggedIn = computed(() => !!this.token() && !!this.currentUser());
  readonly isAdmin = computed(() => this.currentUser()?.role === 'ADMIN');

  login(request: LoginRequest): Observable<AuthResponse> {
    const body = new HttpParams()
      .set('grant_type', 'password')
      .set('client_id', environment.keycloakClientId)
      .set('username', request.email)
      .set('password', request.password)
      .set('scope', 'openid profile email');
    const headers = new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' });
    return this.http.post<KeycloakTokenResponse>(`${this.keycloakBase}/token`, body.toString(), { headers }).pipe(
      switchMap((tokenResponse) => this.completeSession(tokenResponse.access_token))
    );
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/api/auth/register`, request)
      .pipe(switchMap((response) => response.token
        ? this.completeSession(response.token)
        : this.login({ email: request.email, password: request.password })));
  }

  async loginWithKeycloak(): Promise<void> {
    const verifier = this.randomString(64);
    const state = this.randomString(24);
    const challenge = await this.sha256Base64Url(verifier);
    sessionStorage.setItem(PKCE_VERIFIER_KEY, verifier);
    sessionStorage.setItem(OAUTH_STATE_KEY, state);
    const redirectUri = `${window.location.origin}/`;
    const params = new URLSearchParams({
      client_id: environment.keycloakClientId,
      redirect_uri: redirectUri,
      response_type: 'code',
      scope: 'openid profile email',
      state,
      code_challenge: challenge,
      code_challenge_method: 'S256'
    });
    window.location.assign(`${this.keycloakBase}/auth?${params.toString()}`);
  }

  handleKeycloakCallback(): Observable<AuthResponse | null> {
    const params = new URLSearchParams(window.location.search);
    const code = params.get('code');
    const state = params.get('state');
    if (!code) {
      return of(null);
    }
    const expectedState = sessionStorage.getItem(OAUTH_STATE_KEY);
    const verifier = sessionStorage.getItem(PKCE_VERIFIER_KEY);
    sessionStorage.removeItem(OAUTH_STATE_KEY);
    sessionStorage.removeItem(PKCE_VERIFIER_KEY);
    window.history.replaceState({}, document.title, window.location.pathname);
    if (!verifier || (expectedState && state !== expectedState)) {
      return of(null);
    }
    const body = new HttpParams()
      .set('grant_type', 'authorization_code')
      .set('client_id', environment.keycloakClientId)
      .set('code', code)
      .set('redirect_uri', `${window.location.origin}/`)
      .set('code_verifier', verifier);
    const headers = new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' });
    return this.http.post<KeycloakTokenResponse>(`${this.keycloakBase}/token`, body.toString(), { headers }).pipe(
      switchMap((tokenResponse) => this.completeSession(tokenResponse.access_token))
    );
  }

  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.token.set(null);
    this.currentUser.set(null);
  }

  private completeSession(accessToken: string): Observable<AuthResponse> {
    const headers = new HttpHeaders({ Authorization: `Bearer ${accessToken}` });
    return this.http.get<User>(`${this.apiUrl}/api/users/me`, { headers }).pipe(
      map((user) => ({ token: accessToken, user })),
      tap((response) => this.storeSession(response))
    );
  }

  private storeSession(response: AuthResponse): void {
    if (!response.token) {
      return;
    }
    localStorage.setItem(TOKEN_KEY, response.token);
    localStorage.setItem(USER_KEY, JSON.stringify(response.user));
    this.token.set(response.token);
    this.currentUser.set(response.user);
  }

  private readStoredUser(): User | null {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) {
      return null;
    }
    try {
      return JSON.parse(raw) as User;
    } catch {
      localStorage.removeItem(USER_KEY);
      return null;
    }
  }

  private randomString(length: number): string {
    const bytes = new Uint8Array(length);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('').slice(0, length);
  }

  private async sha256Base64Url(value: string): Promise<string> {
    const data = new TextEncoder().encode(value);
    const digest = await crypto.subtle.digest('SHA-256', data);
    const binary = String.fromCharCode(...new Uint8Array(digest));
    return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
}
