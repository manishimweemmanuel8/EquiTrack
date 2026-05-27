import { Injectable } from '@angular/core';
import { openDB, IDBPDatabase } from 'idb';

export type SyncOpType = 'ASSET_CREATE' | 'ASSET_UPDATE';

export interface PendingOperation {
  opId: number;
  idempotencyKey: string;
  opType: SyncOpType;
  assetId: string;
  payload: Record<string, unknown>;
  clientTimestamp: string;
}

interface DeviceMeta {
  key: 'device';
  clientId: string | null;
  nextOpId: number;
  lastPulledServerSeq: number;
}

const DB_NAME = 'equitrack-sync';
const DB_VERSION = 1;

@Injectable({ providedIn: 'root' })
export class SyncQueueService {
  private dbPromise: Promise<IDBPDatabase> | null = null;

  private db(): Promise<IDBPDatabase> {
    if (!this.dbPromise) {
      this.dbPromise = openDB(DB_NAME, DB_VERSION, {
        upgrade(db) {
          if (!db.objectStoreNames.contains('pending_operations')) {
            db.createObjectStore('pending_operations', { keyPath: 'opId' });
          }
          if (!db.objectStoreNames.contains('device_meta')) {
            db.createObjectStore('device_meta', { keyPath: 'key' });
          }
          if (!db.objectStoreNames.contains('assets_cache')) {
            db.createObjectStore('assets_cache', { keyPath: 'id' });
          }
        },
      });
    }
    return this.dbPromise;
  }

  async getMeta(): Promise<DeviceMeta> {
    const db = await this.db();
    const existing = (await db.get('device_meta', 'device')) as DeviceMeta | undefined;
    return existing ?? { key: 'device', clientId: null, nextOpId: 1, lastPulledServerSeq: 0 };
  }

  async setMeta(meta: DeviceMeta): Promise<void> {
    const db = await this.db();
    await db.put('device_meta', meta);
  }

  async enqueue(
    opType: SyncOpType,
    assetId: string,
    payload: Record<string, unknown>,
  ): Promise<PendingOperation> {
    const meta = await this.getMeta();
    const opId = meta.nextOpId;
    const op: PendingOperation = {
      opId,
      idempotencyKey: `${meta.clientId ?? 'unknown'}-${opId}`,
      opType,
      assetId,
      payload,
      clientTimestamp: new Date().toISOString(),
    };
    const db = await this.db();
    const tx = db.transaction(['pending_operations', 'device_meta'], 'readwrite');
    await tx.objectStore('pending_operations').put(op);
    await tx.objectStore('device_meta').put({ ...meta, nextOpId: opId + 1 });
    await tx.done;
    return op;
  }

  async listPending(): Promise<PendingOperation[]> {
    const db = await this.db();
    return (await db.getAll('pending_operations')) as PendingOperation[];
  }

  async removePending(opIds: number[]): Promise<void> {
    const db = await this.db();
    const tx = db.transaction('pending_operations', 'readwrite');
    for (const id of opIds) {
      await tx.store.delete(id);
    }
    await tx.done;
  }

  async cacheAsset(asset: { id: string } & Record<string, unknown>): Promise<void> {
    const db = await this.db();
    await db.put('assets_cache', asset);
  }

  async getCachedAsset(id: string): Promise<Record<string, unknown> | undefined> {
    const db = await this.db();
    return (await db.get('assets_cache', id)) as Record<string, unknown> | undefined;
  }

  async listCachedAssets(): Promise<Record<string, unknown>[]> {
    const db = await this.db();
    return (await db.getAll('assets_cache')) as Record<string, unknown>[];
  }

  async queueDepth(): Promise<number> {
    const db = await this.db();
    return db.count('pending_operations');
  }
}
