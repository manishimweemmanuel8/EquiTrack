import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface InvitationResponse {
  id: string;
  tenantId: string;
  email: string;
  displayName: string;
  roleId: string;
  scopeRoot: string;
  status: 'PENDING' | 'ACCEPTED' | 'REVOKED' | 'EXPIRED';
  issuedAt: string;
  expiresAt: string;
  acceptUrl?: string;
}

export interface CreateInvitationRequest {
  email: string;
  displayName: string;
  roleId: string;
  scopeRoot: string;
}

@Injectable({ providedIn: 'root' })
export class InvitationService {
  private http = inject(HttpClient);

  list(): Observable<InvitationResponse[]> {
    return this.http.get<InvitationResponse[]>('/api/auth/admin/invitations');
  }

  create(req: CreateInvitationRequest): Observable<InvitationResponse> {
    return this.http.post<InvitationResponse>('/api/auth/admin/invitations', req);
  }

  revoke(id: string): Observable<void> {
    return this.http.delete<void>(`/api/auth/admin/invitations/${id}`);
  }
}
