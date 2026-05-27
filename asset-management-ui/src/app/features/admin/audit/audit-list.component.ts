import { DatePipe, JsonPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditPageResponse, AuditService } from '../../../core/audit.service';

@Component({
  selector: 'app-audit-list',
  standalone: true,
  imports: [FormsModule, DatePipe, JsonPipe],
  template: `
    <section class="grid gap-4">
      <header>
        <h1 class="text-2xl font-bold text-deep_twilight-500">Audit log</h1>
        <p class="text-deep_twilight-300 text-sm">Recent admin actions in your tenant.</p>
      </header>

      <form (submit)="run($event)" class="card grid sm:grid-cols-2 lg:grid-cols-5 gap-2 items-end">
        <label class="field">
          <span>Action</span>
          <input name="action" [(ngModel)]="action" placeholder="role.create" />
        </label>
        <label class="field">
          <span>Actor user id</span>
          <input name="actor" [(ngModel)]="actor" placeholder="UUID" />
        </label>
        <label class="field">
          <span>From</span>
          <input type="datetime-local" name="from" [(ngModel)]="from" />
        </label>
        <label class="field">
          <span>To</span>
          <input type="datetime-local" name="to" [(ngModel)]="to" />
        </label>
        <button type="submit" class="btn btn-primary" [disabled]="loading()">
          {{ loading() ? 'Loading…' : 'Search' }}
        </button>
      </form>

      @if (error()) {
        <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
      }

      <div class="card overflow-auto">
        <table class="w-full text-sm">
          <thead class="text-left text-deep_twilight-300 border-b">
            <tr>
              <th class="py-2">When</th>
              <th>Actor</th>
              <th>Action</th>
              <th>Target</th>
              <th>Payload</th>
              <th>IP</th>
            </tr>
          </thead>
          <tbody>
            @for (e of page()?.items ?? []; track e.id) {
              <tr class="border-b last:border-0 align-top">
                <td class="py-2 text-xs whitespace-nowrap">{{ e.occurredAt | date:'medium' }}</td>
                <td class="font-mono text-[11px]">{{ e.actorUserId ?? '—' }}</td>
                <td class="font-mono text-xs">{{ e.action }}</td>
                <td class="font-mono text-[11px]">
                  {{ e.targetType ?? '—' }}<br/><span class="text-deep_twilight-300">{{ e.targetId ?? '' }}</span>
                </td>
                <td class="font-mono text-[10px] max-w-md whitespace-pre-wrap">{{ e.payload | json }}</td>
                <td class="font-mono text-[11px]">{{ e.ip ?? '—' }}</td>
              </tr>
            } @empty {
              <tr><td colspan="6" class="py-4 text-center text-deep_twilight-300">No events.</td></tr>
            }
          </tbody>
        </table>
      </div>

      @if (page()) {
        <div class="flex justify-between items-center text-sm text-deep_twilight-300">
          <span>Page {{ page()!.page + 1 }} of {{ page()!.totalPages || 1 }} · {{ page()!.totalItems }} events</span>
          <div class="flex gap-2">
            <button class="btn btn-secondary" (click)="go(-1)" [disabled]="page()!.page === 0">Prev</button>
            <button class="btn btn-secondary" (click)="go(1)" [disabled]="page()!.page + 1 >= page()!.totalPages">Next</button>
          </div>
        </div>
      }
    </section>
  `
})
export class AuditListComponent implements OnInit {
  private svc = inject(AuditService);

  action = '';
  actor = '';
  from = '';
  to = '';
  pageIdx = 0;
  size = 50;
  loading = signal(false);
  error = signal<string | null>(null);
  page = signal<AuditPageResponse | null>(null);

  ngOnInit(): void { this.load(); }

  run(ev: Event): void { ev.preventDefault(); this.pageIdx = 0; this.load(); }

  go(delta: number): void {
    this.pageIdx = Math.max(0, this.pageIdx + delta);
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.svc.search({
      action: this.action || undefined,
      actor: this.actor || undefined,
      from: this.from ? new Date(this.from).toISOString() : undefined,
      to: this.to ? new Date(this.to).toISOString() : undefined,
      page: this.pageIdx,
      size: this.size
    }).subscribe({
      next: p => { this.page.set(p); this.loading.set(false); },
      error: e => { this.error.set(e?.error?.message ?? 'Failed to load'); this.loading.set(false); }
    });
  }
}
