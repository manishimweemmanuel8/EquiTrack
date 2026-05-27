import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { RoleResponse, RoleService } from '../../../core/role.service';

@Component({
  selector: 'app-role-list',
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="grid gap-4">
      <header class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-deep_twilight-500">Roles</h1>
          <p class="text-deep_twilight-300 text-sm">Permission bundles assignable to users.</p>
        </div>
        <a routerLink="/admin/roles/new" class="btn btn-primary"><i class="pi pi-plus"></i>New role</a>
      </header>

      @if (loading()) {
        <p class="text-deep_twilight-300">Loading…</p>
      } @else if (error()) {
        <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
      } @else {
        <div class="card overflow-auto">
          <table class="w-full text-sm">
            <thead class="text-left text-deep_twilight-300 border-b">
              <tr><th class="py-2">Code</th><th>Label</th><th>Permissions</th><th>Assigned</th><th></th></tr>
            </thead>
            <tbody>
              @for (r of roles(); track r.id) {
                <tr class="border-b last:border-0">
                  <td class="py-2 font-mono text-xs">{{ r.code }}</td>
                  <td>{{ r.label }}</td>
                  <td class="text-xs text-deep_twilight-300">{{ r.permissions.join(', ') || '—' }}</td>
                  <td>{{ r.grantCount }}</td>
                  <td class="text-right"><a [routerLink]="['/admin/roles', r.id]" class="text-electric_blue-500">Edit</a></td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="py-4 text-center text-deep_twilight-300">No roles yet.</td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `
})
export class RoleListComponent implements OnInit {
  private svc = inject(RoleService);
  roles = signal<RoleResponse[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.svc.list().subscribe({
      next: r => { this.roles.set(r); this.loading.set(false); },
      error: e => { this.error.set(e?.error?.message ?? 'Failed to load'); this.loading.set(false); }
    });
  }
}
