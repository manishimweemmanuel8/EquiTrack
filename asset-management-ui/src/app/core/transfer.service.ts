import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type TransferStatus = 'INITIATED' | 'ACKNOWLEDGED' | 'EXPIRED' | 'AUTO_COMPLETED';

export interface CustodyTransfer {
  id: string;
  assetId: string;
  sourceOrgNodeId: string;
  targetOrgNodeId: string;
  status: TransferStatus;
  ackRequired: boolean;
  initiatedAt: string;
  expiresAt: string | null;
  acceptedAt: string | null;
  reason: string | null;
  proofObjectKey: string | null;
}

export interface InitiateTransferRequest {
  targetOrgNodeId: string;
  reason?: string;
}

@Injectable({ providedIn: 'root' })
export class TransferService {
  private http = inject(HttpClient);
  private base = '/api/asset-core';

  initiate(assetId: string, req: InitiateTransferRequest): Observable<CustodyTransfer> {
    return this.http.post<CustodyTransfer>(`${this.base}/assets/${assetId}/transfers`, req);
  }

  accept(transferId: string, proofObjectKey: string): Observable<CustodyTransfer> {
    return this.http.post<CustodyTransfer>(`${this.base}/transfers/${transferId}/accept`, { proofObjectKey });
  }

  inbox(targetOrgNodeIds: string[]): Observable<CustodyTransfer[]> {
    let params = new HttpParams();
    for (const id of targetOrgNodeIds) {
      params = params.append('target', id);
    }
    return this.http.get<CustodyTransfer[]>(`${this.base}/transfers`, { params });
  }
}
