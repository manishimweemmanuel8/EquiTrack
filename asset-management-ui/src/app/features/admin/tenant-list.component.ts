import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Tenant, TenantService } from '../../core/tenant.service';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';

@Component({
  selector: 'app-tenant-list',
  standalone: true,
  imports: [RouterLink, PageHeaderComponent, EmptyStateComponent],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <app-page-header
        title="Tenants"
        subtitle="All organizations onboarded onto the EquiTrack platform.">
        <a routerLink="/admin/tenants/new" class="btn btn-primary">
          <i class="pi pi-plus"></i><span>Onboard new tenant</span>
        </a>
      </app-page-header>

      @if (error()) {
        <div class="mb-4 px-3 py-2 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{{ error() }}</div>
      }

      @if (loading()) {
        <div class="p-6 text-center text-deep_twilight-300"><i class="pi pi-spin pi-spinner mr-2"></i>Loading…</div>
      } @else if (tenants().length === 0) {
        <div class="card">
          <app-empty-state icon="pi-building"
            title="No tenants yet"
            body="Onboard your first organization to get started.">
            <a routerLink="/admin/tenants/new" class="btn btn-primary">
              <i class="pi pi-plus"></i><span>Onboard tenant</span>
            </a>
          </app-empty-state>
        </div>
      } @else {
        <div class="card !p-0 overflow-hidden">
          <table class="w-full text-sm">
            <thead class="bg-light_cyan-800 text-deep_twilight-300 text-left">
              <tr>
                <th class="px-4 py-3 font-semibold">Code</th>
                <th class="px-4 py-3 font-semibold">Display name</th>
                <th class="px-4 py-3 font-semibold">Status</th>
                <th class="px-4 py-3 font-semibold">Tenant ID</th>
                <th class="px-4 py-3 font-semibold text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (t of tenants(); track t.id) {
                <tr class="border-t border-pale_aqua-700 hover:bg-light_cyan-800/40">
                  <td class="px-4 py-3 font-semibold text-deep_twilight-500">{{ t.code }}</td>
                  <td class="px-4 py-3">{{ t.displayName }}</td>
                  <td class="px-4 py-3">
                    <span class="inline-block px-2 py-0.5 rounded text-[11px] font-semibold uppercase tracking-wider bg-turquoise_surf-800 text-electric_blue-200">
                      {{ t.status }}
                    </span>
                  </td>
                  <td class="px-4 py-3"><code class="truncate inline-block max-w-[260px] align-bottom">{{ t.id }}</code></td>
                  <td class="px-4 py-3 text-right">
                    @if (t.status === 'ACTIVE') {
                      <button type="button" class="btn btn-secondary"
                              [disabled]="busyId() === t.id"
                              (click)="toggle(t)">
                        <i class="pi pi-ban"></i><span>Deactivate</span>
                      </button>
                    } @else {
                      <button type="button" class="btn btn-primary"
                              [disabled]="busyId() === t.id"
                              (click)="toggle(t)">
                        <i class="pi pi-check"></i><span>Activate</span>
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `
})
export class TenantListComponent implements OnInit {
  private svc = inject(TenantService);
  tenants = signal<Tenant[]>([]);
  loading = signal(false);
  busyId = signal<string | null>(null);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.loading.set(true);
    this.svc.list().subscribe({
      next: ts => { this.tenants.set(ts); this.loading.set(false); },
      error: err => {
        this.error.set(err?.error?.message ?? 'Failed to load tenants');
        this.loading.set(false);
      }
    });
  }

  toggle(t: Tenant): void {
    const goingInactive = t.status === 'ACTIVE';
    const verb = goingInactive ? 'deactivate' : 'activate';
    if (!confirm(`Are you sure you want to ${verb} tenant "${t.displayName}"?`)) return;
    this.busyId.set(t.id);
    this.error.set(null);
    const call$ = goingInactive ? this.svc.deactivate(t.id) : this.svc.activate(t.id);
    call$.subscribe({
      next: updated => {
        this.tenants.update(list => list.map(x => x.id === updated.id ? updated : x));
        this.busyId.set(null);
      },
      error: err => {
        this.error.set(err?.error?.message ?? `Failed to ${verb} tenant`);
        this.busyId.set(null);
      }
    });
  }
}
