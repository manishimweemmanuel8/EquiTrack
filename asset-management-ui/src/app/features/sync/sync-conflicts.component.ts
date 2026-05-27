import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';

interface SyncConflict {
  opId: string;
  assetId: string;
  field: string;
  serverValue: unknown;
  clientValue: unknown;
  serverLamport: number;
  clientLamport: number;
}

@Component({
  selector: 'app-sync-conflicts',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="p-6 max-w-4xl mx-auto">
      <h1 class="text-2xl font-semibold mb-4">Sync conflicts</h1>
      @if (loading()) {
        <p>Loading…</p>
      } @else if (conflicts().length === 0) {
        <p class="text-gray-600">No outstanding conflicts.</p>
      } @else {
        <table class="w-full border-collapse">
          <thead>
            <tr class="text-left border-b">
              <th class="py-2">Asset</th>
              <th>Field</th>
              <th>Server</th>
              <th>Your value</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (c of conflicts(); track c.opId) {
              <tr class="border-b">
                <td class="py-2 font-mono text-xs">{{ c.assetId }}</td>
                <td>{{ c.field }}</td>
                <td>{{ c.serverValue }}</td>
                <td>{{ c.clientValue }}</td>
                <td class="space-x-2">
                  <button class="px-2 py-1 bg-gray-200 rounded"
                          (click)="resolve(c, 'server')">Keep server</button>
                  <button class="px-2 py-1 bg-blue-600 text-white rounded"
                          (click)="resolve(c, 'client')">Keep mine</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `
})
export class SyncConflictsComponent implements OnInit {
  private http = inject(HttpClient);

  conflicts = signal<SyncConflict[]>([]);
  loading = signal(true);

  ngOnInit() {
    this.load();
  }

  private load() {
    this.loading.set(true);
    this.http.get<SyncConflict[]>('/api/asset-core/sync/conflicts').subscribe({
      next: list => { this.conflicts.set(list); this.loading.set(false); },
      error: () => { this.conflicts.set([]); this.loading.set(false); }
    });
  }

  resolve(c: SyncConflict, winner: 'server' | 'client') {
    this.http.post(`/api/asset-core/sync/resolve/${c.opId}`, { winner })
      .subscribe(() => this.load());
  }
}
