import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { HttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { authInterceptorProviders } from '../_helpers/auth.interceptor';
import { TokenStorageService } from './token-storage.service';
import { AdminAuthGuard } from './admin-auth-guard.service';
import { LoginCheck } from './LoginCheck.service';
import { environment } from 'src/environments/environment';

describe('Cambridge session', () => {
  let http: HttpTestingController;
  let session: TokenStorageService;
  let client: HttpClient;
  const endpoint = environment.apiBaseUrl + '/api/session';
  const router = { url: '/home', navigate: () => Promise.resolve(false) } as unknown as Router;
  const reviewer = { id: '5', roles: ['ROLE_USER', 'ROLE_REVIEWER'] };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [authInterceptorProviders, { provide: Router, useValue: router }],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
    session = TestBed.inject(TokenStorageService);
    session.saveToken('old-token');
    session.saveUser({ id: '6', roles: ['ROLE_ADMIN'] });
  });

  afterEach(() => {
    sessionStorage.clear();
    http.verify();
  });

  async function start(user: unknown) {
    const ready = session.initialize();
    const request = http.expectOne(endpoint);
    expect(request.request.headers.has('Authorization')).toBeFalse();
    request.flush({ mode: 'cambridge', user, csrfToken: 'synthetic' });
    await ready;
  }

  it('accepts a reviewer without granting a previous local administrator session', async () => {
    await start(reviewer);
    expect(sessionStorage.getItem('auth-user')).toBeNull();
    expect(session.getToken()).toBeNull();
    expect(session.getUser()).toEqual(reviewer);
    expect(new LoginCheck(router, session).canActivate()).toBeTrue();
    expect(new AdminAuthGuard(router, session).canActivate()).toBeFalse();
  });

  it('refreshes the toolbar after a Cambridge administrator signs out on Home', async () => {
    await start({ id: '7', roles: ['ROLE_USER', 'ROLE_ADMIN'] });
    expect(new AdminAuthGuard(router, session).canActivate()).toBeTrue();
    const reload = spyOn<any>(session, 'reloadPage');
    const done = session.logout();
    const req = http.expectOne(endpoint + '/logout');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('X-CSRF-TOKEN')).toBe('synthetic');
    expect(reload).not.toHaveBeenCalled();
    req.flush(null, { status: 204, statusText: 'No Content' });
    await done;
    expect(reload).toHaveBeenCalledTimes(1);
    expect(session.getUser()).toBeNull();
  });

  it('keeps the Home session visible if Cambridge sign-out fails', async () => {
    await start(reviewer);
    const reload = spyOn<any>(session, 'reloadPage');
    const done = session.logout();
    http.expectOne(endpoint + '/logout').flush(null, { status: 503, statusText: 'Unavailable' });
    await expectAsync(done).toBeRejected();
    expect(session.getUser()).toEqual(reviewer);
    expect(reload).not.toHaveBeenCalled();
  });

  it('keeps local sessions when the server explicitly selects local mode', async () => {
    const ready = session.initialize();
    http.expectOne(endpoint).flush({ mode: 'local' });
    await ready;
    expect(session.getToken()).toBe('old-token');
    expect(new AdminAuthGuard(router, session).canActivate()).toBeTrue();
  });

  it('denies access on failed mode discovery', async () => {
    const ready = session.initialize();
    http.expectOne(endpoint).flush(null, { status: 503, statusText: 'Unavailable' });
    await ready;
    expect(session.mode).toBe('unavailable');
    expect(session.getUser()).toBeNull();
    expect(session.getToken()).toBeNull();
  });

  it('never restores an anonymous session from browser storage', async () => {
    await start(null);
    session.saveToken('tampered');
    session.saveUser({ id: '1', roles: ['ROLE_ADMIN'] });
    expect(session.getUser()).toBeNull();
    expect(session.getToken()).toBeNull();
  });

  it('rejects unknown roles', async () => {
    await start({ id: '3', roles: ['ROLE_UNKNOWN'] });
    expect(session.mode).toBe('unavailable');
    expect(session.getUser()).toBeNull();
  });

  it('only attaches CSRF protection to same-origin writes', async () => {
    await start(reviewer);
    for (const [method, url, csrf] of [
      ['GET', '/api/projects', null],
      ['PUT', '/api/projects', 'synthetic'],
      ['POST', 'https://external.invalid/', null]
    ] as const) {
      client.request(method, url).subscribe();
      const req = http.expectOne(url);
      expect(req.request.headers.get('X-CSRF-TOKEN')).toBe(csrf);
      expect(req.request.headers.has('Authorization')).toBeFalse();
      req.flush({});
    }
  });
});
