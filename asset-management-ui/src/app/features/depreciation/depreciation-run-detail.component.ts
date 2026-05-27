import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DepreciationLine, DepreciationRun, DepreciationService } from '../../core/depreciation.service';

@Component({
  selector: 'app-depreciation-run-detail',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <a routerLink="/depreciation" class="text-sm">← back to runs</a>
      @if (run(); as r) {
        <h1 class="text-2xl font-bold mt-2 mb-2">Run {{ r.period }}</h1>
        <div class="card mb-4 grid grid-cols-2 gap-2 text-sm">
          <div><span class="font-semibold">Status:</span> {{ r.status }}</div>
          <div><span class="font-semibold">Method:</span> {{ r.method }}</div>
          <div><span class="font-semibold">Lines:</span> {{ r.lineCount }}</div>
          <div><span class="font-semibold">Checksum:</span> <code class="text-xs">{{ r.checksum || '—' }}</code></div>
          @if (r.error) {
            <div class="col-span-2 text-red-600">{{ r.error }}</div>
          }
        </div>

        <div class="card mb-4 flex gap-2 items-end">
          <div class="flex-1">
            <label class="block text-sm font-semibold mb-1">Filter by asset ID</label>
            <input class="input" [(ngModel)]="assetIdFilter" />
          </div>
          <button class="btn btn-secondary" (click)="reloadLines()">
            <i class="pi pi-search"></i><span>Apply</span>
          </button>
        </div>

        @if (lines().length === 0) {
          <div class="text-sm text-deep_twilight-300">No lines.</div>
        } @else {
          <table class="w-full text-sm card !p-0 overflow-hidden">
            <thead class="bg-light_cyan-800 text-left">
              <tr>
                <th class="px-4 py-2">Asset</th>
                <th class="px-4 py-2">Cost</th>
                <th class="px-4 py-2">Monthly</th>
                <th class="px-4 py-2">Months elapsed</th>
                <th class="px-4 py-2">Accumulated</th>
                <th class="px-4 py-2">NBV</th>
                <th class="px-4 py-2">Status</th>
              </tr>
            </thead>
            <tbody>
              @for (l of lines(); track l.id) {
                <tr class="border-t border-pale_aqua-700">
                  <td class="px-4 py-2"><a [routerLink]="['/assets', l.assetId]"><code>{{ l.assetId }}</code></a></td>
                  <td class="px-4 py-2">{{ l.cost }}</td>
                  <td class="px-4 py-2">{{ l.monthlyDepreciation }}</td>
                  <td class="px-4 py-2">{{ l.monthsElapsed }}</td>
                  <td class="px-4 py-2">{{ l.accumulatedDepreciation }}</td>
                  <td class="px-4 py-2">{{ l.netBookValue }}</td>
                  <td class="px-4 py-2">{{ l.status }}@if (l.skipReason) {<span class="text-xs text-deep_twilight-300"> ({{ l.skipReason }})</span>}</td>
                </tr>
              }
            </tbody>
          </table>
        }
      }
    </div>
  `
})
export class DepreciationRunDetailComponent implements OnInit {
  private svc = inject(DepreciationService);
  private route = inject(ActivatedRoute);
  run = signal<DepreciationRun | null>(null);
  lines = signal<DepreciationLine[]>([]);
  assetIdFilter = '';
  private id = '';

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') ?? '';
    if (!this.id) return;
    this.svc.getRun(this.id).subscribe({ next: r => this.run.set(r) });
    this.reloadLines();
  }

  reloadLines(): void {
    this.svc.listLines(this.id, this.assetIdFilter.trim() || undefined)
      .subscribe({ next: l => this.lines.set(l) });
  }
}
