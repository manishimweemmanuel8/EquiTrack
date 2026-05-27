import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface AuditEventResponse {
  id: string;
  tenantId?: string;
  actorUserId?: string;
  action: string;
  targetType?: string;
  targetId?: string;
  payload: Record<string, unknown>;
  ip?: string;
  occurredAt: string;
}

export interface AuditPageResponse {
  items: AuditEventResponse[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AuditQuery {
  actor?: string;
  action?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class AuditService {
  private http = inject(HttpClient);

  search(q: AuditQuery = {}): Observable<AuditPageResponse> {
    let params = new HttpParams();
    for (const [k, v] of Object.entries(q)) {
      if (v !== undefined && v !== null && v !== '') {
        params = params.set(k, String(v));
      }
    }
    return this.http.get<AuditPageResponse>('/api/auth/admin/audit', { params });
  }
}
