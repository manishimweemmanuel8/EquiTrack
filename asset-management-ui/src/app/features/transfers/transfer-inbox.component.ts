import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CustodyTransfer, TransferService } from '../../core/transfer.service';
import { PhotoUploadService } from '../../core/photo-upload.service';

@Component({
  selector: 'app-transfer-inbox',
  standalone: true,
  imports: [RouterLink, DatePipe],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <h1 class="text-2xl font-bold mb-4">Pending transfers</h1>

      @if (transfers().length === 0) {
        <div class="text-sm text-deep_twilight-300">Nothing waiting on your acknowledgement.</div>
      } @else {
        <table class="w-full text-sm card !p-0 overflow-hidden">
          <thead class="bg-light_cyan-800 text-left">
            <tr>
              <th class="px-4 py-2">Asset</th>
              <th class="px-4 py-2">From</th>
              <th class="px-4 py-2">To</th>
              <th class="px-4 py-2">Initiated</th>
              <th class="px-4 py-2">Expires</th>
              <th class="px-4 py-2">Reason</th>
              <th class="px-4 py-2">Proof photo</th>
              <th class="px-4 py-2"></th>
            </tr>
          </thead>
          <tbody>
            @for (t of transfers(); track t.id) {
              <tr class="border-t border-pale_aqua-700">
                <td class="px-4 py-2">
                  <a [routerLink]="['/assets', t.assetId]" class="underline"><code>{{ t.assetId }}</code></a>
                </td>
                <td class="px-4 py-2"><code>{{ t.sourceOrgNodeId }}</code></td>
                <td class="px-4 py-2"><code>{{ t.targetOrgNodeId }}</code></td>
                <td class="px-4 py-2">{{ t.initiatedAt | date:'short' }}</td>
                <td class="px-4 py-2">{{ t.expiresAt ? (t.expiresAt | date:'short') : '' }}</td>
                <td class="px-4 py-2">{{ t.reason }}</td>
                <td class="px-4 py-2">
                  <input type="file" accept="image/*" (change)="onFile(t.id, $event)" />
                  @if (errors()[t.id]) {
                    <div class="text-xs text-red-600 mt-1">{{ errors()[t.id] }}</div>
                  }
                </td>
                <td class="px-4 py-2 text-right">
                  <button type="button" class="btn btn-primary"
                          (click)="accept(t)"
                          [disabled]="busy() === t.id || !files()[t.id]">
                    <i class="pi pi-check"></i><span>Accept</span>
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `
})
export class TransferInboxComponent implements OnInit {
  private svc = inject(TransferService);
  private uploader = inject(PhotoUploadService);
  transfers = signal<CustodyTransfer[]>([]);
  busy = signal<string | null>(null);
  files = signal<Record<string, File>>({});
  errors = signal<Record<string, string>>({});

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.svc.inbox([]).subscribe({ next: list => this.transfers.set(list) });
  }

  onFile(transferId: string, ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const file = input.files && input.files[0];
    if (file) {
      this.files.update(m => ({ ...m, [transferId]: file }));
      this.errors.update(m => { const c = { ...m }; delete c[transferId]; return c; });
    }
  }

  accept(t: CustodyTransfer): void {
    const file = this.files()[t.id];
    if (!file) return;
    this.busy.set(t.id);
    this.uploader.upload('custody-proofs', file).subscribe({
      next: key => {
        this.svc.accept(t.id, key).subscribe({
          next: () => { this.busy.set(null); this.reload(); },
          error: err => {
            this.busy.set(null);
            this.errors.update(m => ({ ...m, [t.id]: err?.error?.message ?? 'Accept failed' }));
          }
        });
      },
      error: err => {
        this.busy.set(null);
        this.errors.update(m => ({ ...m, [t.id]: err?.message ?? 'Upload failed' }));
      }
    });
  }
}
