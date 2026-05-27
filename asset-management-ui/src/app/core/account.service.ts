import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private http = inject(HttpClient);

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/account/password/forgot', { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/auth/account/password/reset', { token, newPassword });
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/auth/account/password/change', { currentPassword, newPassword });
  }

  requestEmailVerification(): Observable<void> {
    return this.http.post<void>('/api/auth/account/email/verify/request', {});
  }

  confirmEmailVerification(token: string): Observable<void> {
    return this.http.post<void>('/api/auth/account/email/verify/confirm', { token });
  }

  acceptInvitation(token: string, password: string): Observable<void> {
    return this.http.post<void>('/api/auth/invitations/accept', { token, password });
  }
}
