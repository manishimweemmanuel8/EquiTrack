import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface AssetAuditEvent {
  id: string;
  eventId: string;
  tenantId: string;
  assetId: string;
  type: string;
  fromStatus: string | null;
  toStatus: string | null;
  custodianOrgNodeId: string | null;
  reason: string | null;
  actorId: string | null;
  occurredAt: string;
}

@Injectable({ providedIn: 'root' })
export class AssetAuditService {
  private http = inject(HttpClient);
  private base = '/api/asset-audit';

  timeline(assetId: string, page = 0, size = 100): Observable<AssetAuditEvent[]> {
    return this.http.get<AssetAuditEvent[]>(`${this.base}/audit/assets/${assetId}`,
      { params: new HttpParams().set('page', page).set('size', size) });
  }
}
