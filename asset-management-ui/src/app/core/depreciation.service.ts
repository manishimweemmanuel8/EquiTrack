import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type RunStatus = 'PENDING' | 'COMPLETED' | 'FAILED';
export type LineStatus = 'OK' | 'SKIPPED_MISSING_INPUT' | 'FULLY_DEPRECIATED';

export interface DepreciationRun {
  id: string;
  orgNodeId: string | null;
  period: string;
  method: string;
  status: RunStatus;
  checksum: string | null;
  lineCount: number;
  error: string | null;
  createdAt: string;
  completedAt: string | null;
}

export interface DepreciationLine {
  id: string;
  runId: string;
  assetId: string;
  cost: number | null;
  salvageValue: number | null;
  usefulLifeMonths: number | null;
  inServiceDate: string | null;
  monthsElapsed: number | null;
  monthlyDepreciation: number | null;
  periodDepreciation: number | null;
  accumulatedDepreciation: number | null;
  netBookValue: number | null;
  status: LineStatus;
  skipReason: string | null;
}

export interface TriggerRunRequest {
  orgNodeId: string;
  period: string; // YYYY-MM
}

@Injectable({ providedIn: 'root' })
export class DepreciationService {
  private http = inject(HttpClient);
  private base = '/api/depreciation';

  trigger(req: TriggerRunRequest): Observable<DepreciationRun> {
    return this.http.post<DepreciationRun>(`${this.base}/runs`, req);
  }

  listRuns(page = 0, size = 20): Observable<DepreciationRun[]> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<DepreciationRun[]>(`${this.base}/runs`, { params });
  }

  getRun(id: string): Observable<DepreciationRun> {
    return this.http.get<DepreciationRun>(`${this.base}/runs/${id}`);
  }

  listLines(runId: string, assetId?: string, page = 0, size = 100): Observable<DepreciationLine[]> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (assetId) params = params.set('assetId', assetId);
    return this.http.get<DepreciationLine[]>(`${this.base}/runs/${runId}/lines`, { params });
  }
}
