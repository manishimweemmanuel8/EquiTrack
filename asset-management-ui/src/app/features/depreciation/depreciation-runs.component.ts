import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { DepreciationRun, DepreciationService } from '../../core/depreciation.service';

@Component({
  selector: 'app-depreciation-runs',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <h1 class="text-2xl font-bold mb-4">Depreciation runs</h1>

      <div class="card mb-4 grid grid-cols-3 gap-3 items-end">
        <div>
          <label class="block text-sm font-semibold mb-1">Org node ID</label>
          <input class="input" [(ngModel)]="orgNodeId" placeholder="UUID" />
        </div>
        <div>
          <label class="block text-sm font-semibold mb-1">Period (YYYY-MM)</label>
          <input class="input" [(ngModel)]="period" placeholder="2026-05" />
        </div>
        <button type="button" class="btn btn-primary" (click)="trigger()" [disabled]="busy()">
          <i class="pi pi-play"></i><span>{{ busy() ? 'Running…' : 'Trigger run' }}</span>
        </button>
      </div>

      @if (error()) {
        <div class="text-sm text-red-600 mb-3">{{ error() }}</div>
      }

      @if (runs().length === 0) {
        <div class="text-sm text-deep_twilight-300">No runs yet.</div>
      } @else {
        <table class="w-full text-sm card !p-0 overflow-hidden">
          <thead class="bg-light_cyan-800 text-left">
            <tr>
              <th class="px-4 py-2">Period</th>
              <th class="px-4 py-2">Status</th>
              <th class="px-4 py-2">Lines</th>
              <th class="px-4 py-2">Checksum</th>
              <th class="px-4 py-2">Created</th>
            </tr>
          </thead>
          <tbody>
            @for (r of runs(); track r.id) {
              <tr class="border-t border-pale_aqua-700 hover:bg-light_cyan-900 cursor-pointer"
                  [routerLink]="['/depreciation', r.id]">
                <td class="px-4 py-2">{{ r.period }}</td>
                <td class="px-4 py-2">{{ r.status }}</td>
                <td class="px-4 py-2">{{ r.lineCount }}</td>
                <td class="px-4 py-2 font-mono text-xs" [title]="r.checksum || ''">
                  {{ r.checksum ? (r.checksum.substring(0, 12) + '…') : '—' }}
                </td>
                <td class="px-4 py-2">{{ r.createdAt }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `
})
export class DepreciationRunsComponent implements OnInit {
  private svc = inject(DepreciationService);
  orgNodeId = '';
  period = '';
  runs = signal<DepreciationRun[]>([]);
  busy = signal(false);
  error = signal<string | null>(null);

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.svc.listRuns().subscribe({ next: r => this.runs.set(r) });
  }

  trigger(): void {
    if (!this.orgNodeId.trim() || !this.period.trim()) {
      this.error.set('orgNodeId and period are required');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.svc.trigger({ orgNodeId: this.orgNodeId.trim(), period: this.period.trim() }).subscribe({
      next: () => { this.busy.set(false); this.reload(); },
      error: e => { this.busy.set(false); this.error.set(e?.error?.message ?? 'Run failed'); }
    });
  }
}
