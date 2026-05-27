import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { PendingOperation, SyncQueueService, SyncOpType } from './sync-queue.service';

interface RegisterDeviceResponse {
  clientId: string;
  lastSeenOpId: number;
}

interface SyncPushResult {
  opId: number;
  idempotencyKey: string;
  assetId: string;
  outcome: 'APPLIED' | 'LWW_WINNER' | 'LWW_LOSER' | 'REJECTED_STALE';
  serverSeq: number | null;
}

interface SyncPushResponse {
  results: SyncPushResult[];
}

interface SyncDelta {
  serverSeq: number;
  assetId: string;
  opType: SyncOpType;
  payload: Record<string, unknown>;
  serverTimestamp: string;
  outcome: SyncPushResult['outcome'];
}

interface SyncPullResponse {
  deltas: SyncDelta[];
  nextSince: number;
}

@Injectable({ providedIn: 'root' })
export class SyncService {
  private http = inject(HttpClient);
  private queue = inject(SyncQueueService);
  private base = '/api/asset-core/sync';

  readonly queueDepth = signal(0);
  readonly lastSyncedAt = signal<string | null>(null);
  readonly online = signal(typeof navigator === 'undefined' ? true : navigator.onLine);

  private draining = false;
  private timer: ReturnType<typeof setInterval> | null = null;

  async ensureDevice(): Promise<string> {
    const meta = await this.queue.getMeta();
    if (meta.clientId) return meta.clientId;
    const resp = await firstValueFrom(
      this.http.post<RegisterDeviceResponse>(`${this.base}/devices`, { label: navigator.userAgent.slice(0, 120) }),
    );
    await this.queue.setMeta({ ...meta, clientId: resp.clientId });
    return resp.clientId;
  }

  bootstrap(): void {
    if (typeof window === 'undefined') return;
    window.addEventListener('online', () => {
      this.online.set(true);
      void this.runSyncCycle();
    });
    window.addEventListener('offline', () => this.online.set(false));
    this.timer = setInterval(() => void this.runSyncCycle(), 60_000);
    void this.refreshDepth();
    void this.runSyncCycle();
  }

  async runSyncCycle(): Promise<void> {
    if (this.draining) return;
    if (typeof navigator !== 'undefined' && !navigator.onLine) return;
    this.draining = true;
    try {
      await this.ensureDevice();
      await this.drain();
      await this.pull();
      this.lastSyncedAt.set(new Date().toISOString());
    } catch (e) {
      console.warn('sync cycle failed', e);
    } finally {
      this.draining = false;
      await this.refreshDepth();
    }
  }

  async enqueueMutation(opType: SyncOpType, assetId: string, payload: Record<string, unknown>): Promise<PendingOperation> {
    await this.ensureDevice().catch(() => undefined);
    const op = await this.queue.enqueue(opType, assetId, payload);
    await this.refreshDepth();
    void this.runSyncCycle();
    return op;
  }

  private async drain(): Promise<void> {
    const meta = await this.queue.getMeta();
    if (!meta.clientId) return;
    const pending = await this.queue.listPending();
    if (pending.length === 0) return;
    const resp = await firstValueFrom(
      this.http.post<SyncPushResponse>(`${this.base}/push`, {
        clientId: meta.clientId,
        operations: pending,
      }),
    );
    const acked = resp.results
      .filter((r) => r.outcome !== 'REJECTED_STALE')
      .map((r) => r.opId);
    if (acked.length) await this.queue.removePending(acked);
  }

  private async pull(): Promise<void> {
    const meta = await this.queue.getMeta();
    const resp = await firstValueFrom(
      this.http.get<SyncPullResponse>(`${this.base}/pull`, {
        params: { since: String(meta.lastPulledServerSeq), limit: '200' },
      }),
    );
    for (const d of resp.deltas) {
      if (d.outcome === 'LWW_LOSER') continue;
      const attrs = (d.payload?.['attributes'] as Record<string, unknown> | undefined) ?? {};
      await this.queue.cacheAsset({ id: d.assetId, ...d.payload, attributes: attrs });
    }
    if (resp.nextSince > meta.lastPulledServerSeq) {
      await this.queue.setMeta({ ...meta, lastPulledServerSeq: resp.nextSince });
    }
  }

  private async refreshDepth(): Promise<void> {
    this.queueDepth.set(await this.queue.queueDepth());
  }
}
