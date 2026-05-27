import { Component, OnInit, inject, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Asset, AssetLifecycle, AssetService, Custody } from '../../core/asset.service';
import { AssetAuditEvent, AssetAuditService } from '../../core/asset-audit.service';

@Component({
  selector: 'app-asset-detail',
  standalone: true,
  imports: [FormsModule, RouterLink, JsonPipe],
  template: `
    <div class="p-6 max-w-5xl mx-auto">
      <a routerLink="/assets" class="text-sm text-deep_twilight-400 hover:underline">&larr; Back to assets</a>
      @if (asset(); as a) {
        <div class="flex items-center justify-between mt-2 mb-4">
          <h1 class="text-2xl font-bold">Asset <code class="text-base">{{ a.id }}</code></h1>
          <span class="badge">{{ a.lifecycleStatus }}</span>
        </div>

        <div class="card mb-4">
          <h2 class="font-semibold mb-2">Overview</h2>
          <div class="text-sm">Org node: <code>{{ a.orgNodeId }}</code></div>
          <div class="text-sm">Template v{{ a.templateVersion }}</div>
          <pre class="text-xs font-mono mt-2">{{ a.attributes | json }}</pre>
          @if (custody(); as c) {
            <div class="mt-3 text-sm">
              <div><strong>Current custodian:</strong> <code>{{ c.custodianOrgNodeId }}</code></div>
              <div class="text-deep_twilight-300">since {{ c.assignedAt }}</div>
            </div>
          } @else {
            <div class="mt-3 text-sm text-deep_twilight-300">No custodian assigned yet.</div>
          }
        </div>

        <div class="card mb-4">
          <h2 class="font-semibold mb-2">Actions</h2>
          <div class="flex flex-wrap gap-2">
            <button class="btn btn-primary" (click)="commission()" [disabled]="!can('IN_SERVICE')">Commission</button>
            <button class="btn btn-secondary" (click)="openTransfer()" [disabled]="!canTransfer()">Transfer</button>
            <button class="btn btn-danger" (click)="dispose()" [disabled]="!can('DISPOSED')">Dispose</button>
            <button class="btn btn-danger" (click)="writeOff()" [disabled]="!can('WRITTEN_OFF')">Write off</button>
          </div>
          @if (error()) {
            <div class="mt-2 text-sm text-red-600">{{ error() }}</div>
          }
        </div>

        @if (showTransfer()) {
          <div class="card mb-4">
            <h2 class="font-semibold mb-2">Transfer custody</h2>
            <label class="block text-sm font-semibold mb-1">New custodian org node ID</label>
            <input class="input mb-2" [(ngModel)]="transferTo" />
            <label class="block text-sm font-semibold mb-1">Reason</label>
            <input class="input mb-2" [(ngModel)]="transferReason" />
            <div class="flex gap-2">
              <button class="btn btn-primary" (click)="doTransfer()">Confirm</button>
              <button class="btn btn-secondary" (click)="showTransfer.set(false)">Cancel</button>
            </div>
          </div>
        }

        <div class="card">
          <h2 class="font-semibold mb-2">Audit timeline</h2>
          @if (audit().length === 0) {
            <div class="text-sm text-deep_twilight-300">No audit events yet.</div>
          } @else {
            <ul class="space-y-2">
              @for (e of audit(); track e.eventId) {
                <li class="border-l-2 border-pale_aqua-500 pl-3 text-sm">
                  <div><strong>{{ e.type }}</strong>
                    @if (e.fromStatus && e.toStatus && e.fromStatus !== e.toStatus) {
                      <span class="text-deep_twilight-400">({{ e.fromStatus }} → {{ e.toStatus }})</span>
                    }
                  </div>
                  <div class="text-xs text-deep_twilight-300">{{ e.occurredAt }}</div>
                  @if (e.reason) { <div class="text-xs italic">{{ e.reason }}</div> }
                  @if (e.custodianOrgNodeId) { <div class="text-xs">→ custodian <code>{{ e.custodianOrgNodeId }}</code></div> }
                </li>
              }
            </ul>
          }
        </div>
      } @else {
        <div class="p-4">Loading...</div>
      }
    </div>
  `
})
export class AssetDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private svc = inject(AssetService);
  private auditSvc = inject(AssetAuditService);

  asset = signal<Asset | null>(null);
  custody = signal<Custody | null>(null);
  audit = signal<AssetAuditEvent[]>([]);
  error = signal<string | null>(null);

  showTransfer = signal(false);
  transferTo = '';
  transferReason = '';

  private id = '';

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') ?? '';
    this.reload();
  }

  private reload(): void {
    this.svc.getAsset(this.id).subscribe(a => this.asset.set(a));
    this.svc.getCustody(this.id).subscribe({
      next: c => this.custody.set(c),
      error: () => this.custody.set(null)
    });
    this.auditSvc.timeline(this.id).subscribe(es => this.audit.set(es));
  }

  can(target: AssetLifecycle): boolean {
    const a = this.asset();
    if (!a) return false;
    const allowed: Record<AssetLifecycle, AssetLifecycle[]> = {
      DRAFT: ['REGISTERED'],
      REGISTERED: ['IN_SERVICE', 'DISPOSED', 'WRITTEN_OFF'],
      IN_SERVICE: ['DISPOSED', 'WRITTEN_OFF'],
      DISPOSED: [],
      WRITTEN_OFF: []
    };
    return allowed[a.lifecycleStatus].includes(target);
  }

  canTransfer(): boolean {
    const s = this.asset()?.lifecycleStatus;
    return s === 'REGISTERED' || s === 'IN_SERVICE';
  }

  commission(): void { this.act(this.svc.commission(this.id)); }
  dispose(): void { this.act(this.svc.dispose(this.id, 'disposed via UI')); }
  writeOff(): void { this.act(this.svc.writeOff(this.id, 'written off via UI')); }

  openTransfer(): void { this.showTransfer.set(true); this.error.set(null); }

  doTransfer(): void {
    if (!this.transferTo.trim()) return;
    this.svc.transfer(this.id, { newCustodianOrgNodeId: this.transferTo.trim(), reason: this.transferReason })
      .subscribe({
        next: () => { this.showTransfer.set(false); this.transferTo = ''; this.transferReason = ''; this.reload(); },
        error: e => this.error.set(e?.error?.message ?? 'transfer failed')
      });
  }

  private act(obs: ReturnType<AssetService['commission']>): void {
    this.error.set(null);
    obs.subscribe({
      next: () => this.reload(),
      error: e => this.error.set(e?.error?.message ?? 'action failed')
    });
  }
}
