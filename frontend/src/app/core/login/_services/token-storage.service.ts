import { HttpClient } from '@angular/common/http';
import { Injectable, Optional } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom, timeout } from 'rxjs';
import { environment } from 'src/environments/environment';

const TOKEN_KEY = 'auth-token';
const USER_KEY = 'auth-user';
const SESSION_URL = environment.apiBaseUrl + '/api/session';

type Session = { mode: 'local' } | { mode: 'cambridge', user: unknown, csrfToken: string };

function validUser(user: any): boolean {
  if (!user || typeof user !== 'object' || Array.isArray(user)) return false;
  const validId = typeof user.id === 'string'
    ? /^[1-9][0-9]*$/.test(user.id)
    : Number.isSafeInteger(user.id) && user.id > 0;
  return validId && Array.isArray(user.roles) && user.roles.length > 0
    && user.roles.every((role: unknown) =>
      role === 'ROLE_USER' || role === 'ROLE_ADMIN' || role === 'ROLE_REVIEWER');
}

@Injectable({ providedIn: 'root' })
export class TokenStorageService {
  mode: 'local' | 'cambridge' | 'unavailable' = 'local';
  private identity: unknown = null;
  csrfToken = '';

  constructor(private _router: Router, @Optional() private http?: HttpClient) {}

  // APP_INITIALIZER completes before any component or navigation guard runs.
  async initialize(): Promise<void> {
    this.mode = 'unavailable';
    this.identity = null;
    this.csrfToken = '';
    if (!this.http) return;
    try {
      const session = await firstValueFrom(this.http.get<Session>(SESSION_URL).pipe(timeout(15000)));
      if (session.mode === 'local') {
        this.mode = 'local';
        return;
      }
      if (session.mode === 'cambridge' && typeof session.csrfToken === 'string'
          && session.csrfToken.trim() && (session.user === null || validUser(session.user))) {
        this.identity = session.user;
        this.csrfToken = session.csrfToken;
        this.mode = 'cambridge';
      }
    } catch {
      // A failed discovery request must never fall back to a stored bearer token.
    }
    this.clearLocal();
  }

  private clearLocal(): void {
    try {
      sessionStorage.removeItem(TOKEN_KEY);
      sessionStorage.removeItem(USER_KEY);
    } catch { /* Storage may be unavailable. Cambridge sessions do not require it. */ }
  }

  async logout(): Promise<void> {
    if (this.mode === 'cambridge') {
      if (!this.http) throw new Error('Session unavailable');
      await firstValueFrom(this.http.post(SESSION_URL + '/logout', null, { responseType: 'text' }).pipe(timeout(15000)));
    }
    this.signOut();
  }

  signOut(): void {
    this.clearLocal();
    this.identity = null;
    this.csrfToken = '';
    // Angular skips same-URL navigation, leaving the old toolbar on Home.
    if (this._router.url === '/home') {
      this.reloadPage();
      return;
    }
    this._router.navigate(['home']).then(navigated => {
      if (navigated) this.reloadPage();
    });
  }

  private reloadPage(): void { window.location.reload(); }

  saveToken(token: string): void {
    if (this.mode === 'local') sessionStorage.setItem(TOKEN_KEY, token);
  }

  getToken(): string | null {
    if (this.mode !== 'local') return null;
    try {
      const token = sessionStorage.getItem(TOKEN_KEY)?.trim();
      return token && token !== 'null' && token !== 'undefined' ? token : null;
    } catch {
      return null;
    }
  }

  saveUser(user: any): void {
    if (this.mode === 'local') sessionStorage.setItem(USER_KEY, JSON.stringify(user));
  }

  getUser(): any | null {
    if (this.mode === 'cambridge') return this.identity;
    if (!this.getToken()) return null;
    try {
      const user = JSON.parse(sessionStorage.getItem(USER_KEY) || 'null');
      return validUser(user) ? user : null;
    } catch {
      return null;
    }
  }
}
