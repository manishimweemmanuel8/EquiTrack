import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Asset, AssetService } from '../../core/asset.service';

@Component({
  selector: 'app-asset-list',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <div class="flex items-center justify-between mb-4">
        <h1 class="text-2xl font-bold">Assets</h1>
        <a routerLink="/assets/new" class="btn btn-primary">
          <i class="pi pi-plus"></i><span>Register asset</span>
        </a>
      </div>

      <div class="card mb-4 flex gap-2 items-end">
        <div class="flex-1">
          <label class="block text-sm font-semibold mb-1">Filter by org node ID</label>
          <input class="input" [(ngModel)]="orgNodeId" />
        </div>
        <button type="button" class="btn btn-secondary" (click)="reload()">
          <i class="pi pi-search"></i><span>Load</span>
        </button>
      </div>

      @if (assets().length === 0) {
        <div class="text-sm text-deep_twilight-300">No assets for that node.</div>
      } @else {
        <table class="w-full text-sm card !p-0 overflow-hidden">
          <thead class="bg-light_cyan-800 text-left">
            <tr>
              <th class="px-4 py-2">Picture</th>
              <th class="px-4 py-2">ID</th>
              <th class="px-4 py-2">Template v</th>
              <th class="px-4 py-2">Attributes</th>
              <th class="px-4 py-2">Status</th>
            </tr>
          </thead>
          <tbody>
            @for (a of assets(); track a.id) {
              <tr class="border-t border-pale_aqua-700 hover:bg-light_cyan-900 cursor-pointer"
                  [routerLink]="['/assets', a.id]">
                <td class="px-4 py-2">
                  @if (primaryUrl(a); as url) {
                    <img [src]="url" alt="" class="h-10 w-10 object-cover rounded" />
                  }
                </td>
                <td class="px-4 py-2"><code>{{ a.id }}</code></td>
                <td class="px-4 py-2">v{{ a.templateVersion }}</td>
                <td class="px-4 py-2 font-mono text-xs">{{ summarize(a) }}</td>
                <td class="px-4 py-2">{{ a.lifecycleStatus }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `
})
export class AssetListComponent implements OnInit {
  private svc = inject(AssetService);
  private route = inject(ActivatedRoute);
  orgNodeId = '';
  assets = signal<Asset[]>([]);

  ngOnInit(): void {
    const q = this.route.snapshot.queryParamMap.get('orgNodeId');
    if (q) { this.orgNodeId = q; this.reload(); }
  }

  reload(): void {
    if (!this.orgNodeId.trim()) return;
    this.svc.listAssets(this.orgNodeId.trim()).subscribe({ next: a => this.assets.set(a) });
  }

  summarize(a: Asset): string {
    return Object.entries(a.attributes).slice(0, 4)
      .map(([k, v]) => `${k}=${v}`).join('  ');
  }

  primaryUrl(a: Asset): string | null {
    const pics = a.pictures ?? [];
    const primary = pics.find(p => p.primary) ?? pics[0];
    return primary?.url ?? null;
  }
}
