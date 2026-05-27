import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, from, catchError } from 'rxjs';
import { SyncService } from './sync.service';
import { SyncQueueService } from './sync-queue.service';

export interface AssetTemplate {
  id: string;
  code: string;
  version: number;
  jsonSchema: Record<string, unknown>;
  publishedAt: string | null;
}

export interface PublishTemplateRequest {
  code: string;
  jsonSchema: Record<string, unknown>;
}

export interface AssetPicture {
  id: string;
  objectKey: string;
  contentType: string | null;
  sizeBytes: number | null;
  primary: boolean;
  url: string;
}

export interface Asset {
  id: string;
  orgNodeId: string;
  templateId: string;
  templateVersion: number;
  attributes: Record<string, unknown>;
  lifecycleStatus: AssetLifecycle;
  pictures: AssetPicture[];
  _pending?: boolean;
}

export type AssetLifecycle = 'DRAFT' | 'REGISTERED' | 'IN_SERVICE' | 'DISPOSED' | 'WRITTEN_OFF';

export interface Custody {
  assetId: string;
  custodianOrgNodeId: string;
  assignedAt: string;
  assignedBy: string | null;
  reason: string | null;
}

export interface TransferRequest {
  newCustodianOrgNodeId: string;
  reason?: string;
}

export interface CreateAssetRequest {
  orgNodeId: string;
  templateCode: string;
  attributes: Record<string, unknown>;
}

export interface UpdateAssetRequest {
  assetId: string;
  attributes?: Record<string, unknown>;
  lifecycleStatus?: AssetLifecycle;
  orgNodeId?: string;
}

@Injectable({ providedIn: 'root' })
export class AssetService {
  private http = inject(HttpClient);
  private syncSvc = inject(SyncService);
  private syncQueue = inject(SyncQueueService);
  private base = '/api/asset-core';

  publishTemplate(req: PublishTemplateRequest): Observable<AssetTemplate> {
    return this.http.post<AssetTemplate>(`${this.base}/asset-templates`, req);
  }

  listTemplates(): Observable<AssetTemplate[]> {
    return this.http.get<AssetTemplate[]>(`${this.base}/asset-templates`);
  }

  latestTemplate(code: string): Observable<AssetTemplate> {
    return this.http.get<AssetTemplate>(`${this.base}/asset-templates/${code}/latest`);
  }

  createAssetWithKeys(req: CreateAssetRequest, pictureKeys: string[]): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets`, { ...req, pictureKeys });
  }

  /** Enqueue an attribute-only asset update for offline sync (no picture changes). */
  updateAssetOffline(req: UpdateAssetRequest): Observable<Asset> {
    const assetId = req.assetId;
    const payload: Record<string, unknown> = {};
    if (req.attributes !== undefined) payload['attributes'] = req.attributes;
    if (req.lifecycleStatus !== undefined) payload['lifecycleStatus'] = req.lifecycleStatus;
    if (req.orgNodeId !== undefined) payload['orgNodeId'] = req.orgNodeId;

    const optimistic: Asset = {
      id: assetId,
      orgNodeId: req.orgNodeId ?? '',
      templateId: '',
      templateVersion: 0,
      attributes: req.attributes ?? {},
      lifecycleStatus: req.lifecycleStatus ?? 'REGISTERED',
      pictures: [],
      _pending: true,
    };

    return from(
      this.syncQueue.cacheAsset({ ...optimistic })
        .then(() => this.syncSvc.enqueueMutation('ASSET_UPDATE', assetId, payload))
        .then(() => optimistic),
    );
  }

  listAssets(orgNodeId: string): Observable<Asset[]> {
    return this.http.get<Asset[]>(`${this.base}/assets`,
      { params: new HttpParams().set('orgNodeId', orgNodeId) });
  }

  /** Get asset; falls back to cache when offline. */
  getAsset(id: string): Observable<Asset> {
    return this.http.get<Asset>(`${this.base}/assets/${id}`).pipe(
      catchError(() => from(
        this.syncQueue.getCachedAsset(id).then((cached) => {
          if (!cached) throw new Error('Asset not found in cache');
          return cached as unknown as Asset;
        }),
      )),
    );
  }

  commission(id: string, reason?: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/commission`, { reason });
  }

  dispose(id: string, reason?: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/dispose`, { reason });
  }

  writeOff(id: string, reason?: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/write-off`, { reason });
  }

  transfer(id: string, req: TransferRequest): Observable<Custody> {
    return this.http.post<Custody>(`${this.base}/assets/${id}/transfer`, req);
  }

  getCustody(id: string): Observable<Custody | null> {
    return this.http.get<Custody | null>(`${this.base}/assets/${id}/custody`);
  }

  findWithinBoundary(orgNodeId: string): Observable<Asset[]> {
    return this.http.get<Asset[]>(`${this.base}/assets/within-boundary`,
      { params: new HttpParams().set('orgNodeId', orgNodeId) });
  }
}
