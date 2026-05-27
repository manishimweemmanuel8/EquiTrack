import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, of, tap, throwError } from 'rxjs';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface MeResponse {
  userId: string;
  tenantId: string;
  email: string;
  displayName: string;
  roles: string[];
  scopeRoots: string[];
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: 'Bearer';
  expiresInSeconds: number;
  user: MeResponse;
}

const ACCESS_KEY = 'equitrack.accessToken';
const REFRESH_KEY = 'equitrack.refreshToken';
const USER_KEY = 'equitrack.user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);

  readonly accessToken = signal<string | null>(localStorage.getItem(ACCESS_KEY));
  readonly refreshTokenValue = signal<string | null>(localStorage.getItem(REFRESH_KEY));
  readonly currentUser = signal<MeResponse | null>(this.loadUser());

  readonly roles = computed(() => this.currentUser()?.roles ?? []);
  readonly isAdmin = computed(() =>
    this.roles().some(r => r === 'SYS_ADMIN' || r === 'TENANT_ADMIN'));
  readonly permissions = computed<string[]>(() => {
    const token = this.accessToken();
    if (!token) return [];
    const parts = token.split('.');
    if (parts.length < 2) return [];
    try {
      const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
      const perms = payload.permissions ?? payload.perms ?? [];
      return Array.isArray(perms) ? perms : [];
    } catch {
      return [];
    }
  });

  hasPermission(key: string): boolean {
    const perms = this.permissions();
    if (perms.includes(key)) return true;
    const [group] = key.split(':');
    return perms.includes(`${group}:*`) || this.isAdmin();
  }

  login(req: LoginRequest): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/login', req).pipe(
      tap(res => this.persist(res))
    );
  }

  startSsoLogin(redirectAfter: string = '/'): void {
    const url = `/api/auth/oidc/authorize?redirectAfter=${encodeURIComponent(redirectAfter)}`;
    window.location.assign(url);
  }

  completeSsoLogin(code: string, state: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/oidc/callback', { code, state }).pipe(
      tap(res => this.persist(res))
    );
  }

  refresh(): Observable<TokenResponse> {
    const rt = this.refreshTokenValue();
    if (!rt) {
      return throwError(() => new Error('No refresh token'));
    }
    return this.http.post<TokenResponse>('/api/auth/refresh', { refreshToken: rt }).pipe(
      tap(res => this.persist(res))
    );
  }

  logout(): Observable<void> {
    const rt = this.refreshTokenValue();
    this.clear();
    if (!rt) {
      return of(void 0);
    }
    return this.http.post<void>('/api/auth/logout', { refreshToken: rt });
  }

  get isAuthenticated(): boolean {
    return this.accessToken() !== null;
  }

  private persist(res: TokenResponse): void {
    localStorage.setItem(ACCESS_KEY, res.accessToken);
    localStorage.setItem(REFRESH_KEY, res.refreshToken);
    localStorage.setItem(USER_KEY, JSON.stringify(res.user));
    this.accessToken.set(res.accessToken);
    this.refreshTokenValue.set(res.refreshToken);
    this.currentUser.set(res.user);
  }

  private clear(): void {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
    localStorage.removeItem(USER_KEY);
    this.accessToken.set(null);
    this.refreshTokenValue.set(null);
    this.currentUser.set(null);
  }

  private loadUser(): MeResponse | null {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as MeResponse;
    } catch {
      return null;
    }
  }
}
