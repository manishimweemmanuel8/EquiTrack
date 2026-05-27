import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const PUBLIC_SUFFIXES = ['/api/auth/login', '/api/auth/refresh'];
const RETRIED_HEADER = 'X-Auth-Retried';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (PUBLIC_SUFFIXES.some(s => req.url.endsWith(s))) {
    return next(req);
  }

  const attach = (token: string | null, retried = false) => {
    const headers: Record<string, string> = {};
    if (token) headers['Authorization'] = `Bearer ${token}`;
    if (retried) headers[RETRIED_HEADER] = '1';
    return req.clone({ setHeaders: headers });
  };

  return next(attach(auth.accessToken())).pipe(
    catchError((err: HttpErrorResponse) => {
      const alreadyRetried = req.headers.has(RETRIED_HEADER);
      if (err.status !== 401 || alreadyRetried || !auth.refreshTokenValue()) {
        if (err.status === 401) {
          auth.logout().subscribe({
            next: () => router.navigate(['/login']),
            error: () => router.navigate(['/login'])
          });
        }
        return throwError(() => err);
      }
      return auth.refresh().pipe(
        switchMap(res => next(attach(res.accessToken, true))),
        catchError(refreshErr => {
          auth.logout().subscribe({
            next: () => router.navigate(['/login']),
            error: () => router.navigate(['/login'])
          });
          return throwError(() => refreshErr);
        })
      );
    })
  );
};
