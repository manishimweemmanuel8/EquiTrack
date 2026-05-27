import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { RoleResponse, RoleService } from '../../../core/role.service';
import { UserDetailResponse, UserService } from '../../../core/user.service';

@Component({
  selector: 'app-user-detail',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <section class="grid gap-4 max-w-3xl">
      <a routerLink="/admin/users" class="text-xs text-deep_twilight-300">&larr; Back to users</a>
      @if (loading()) { <p>Loading…</p> }
      @else if (!user()) { <p class="text-red-700">{{ error() }}</p> }
      @else {
        <header class="flex items-center justify-between">
          <div>
            <h1 class="text-2xl font-bold text-deep_twilight-500">{{ user()!.displayName }}</h1>
            <p class="text-deep_twilight-300 text-sm">{{ user()!.email }}</p>
          </div>
          @if (user()!.status === 'ACTIVE') {
            <button class="btn btn-secondary" (click)="toggleStatus()">Disable</button>
          } @else {
            <button class="btn btn-primary" (click)="toggleStatus()">Enable</button>
          }
        </header>

        <div class="card grid gap-1 text-sm">
          <div><strong>Status:</strong> {{ user()!.status }}</div>
          <div><strong>Email verified:</strong> {{ user()!.emailVerified ? 'yes' : 'no' }}</div>
          <div><strong>MFA:</strong> {{ user()!.mfaEnabled ? 'enabled' : 'off' }}</div>
        </div>

        <div class="card">
          <h2 class="text-lg font-semibold text-deep_twilight-500 mb-3">Role grants</h2>
          <table class="w-full text-sm mb-4">
            <thead class="text-left text-deep_twilight-300 border-b">
              <tr><th class="py-2">Role</th><th>Scope</th><th></th></tr>
            </thead>
            <tbody>
              @for (g of user()!.grants; track g.id) {
                <tr class="border-b last:border-0">
                  <td class="py-2">{{ roleLabel(g.roleId) }}</td>
                  <td class="font-mono text-xs">{{ g.scopeRoot }}</td>
                  <td class="text-right">
                    <button class="text-red-700 text-sm" (click)="revoke(g.id)">Revoke</button>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="3" class="py-2 text-deep_twilight-300">No grants.</td></tr>
              }
            </tbody>
          </table>

          <form (submit)="addGrant($event)" class="grid sm:grid-cols-[1fr_1fr_auto] gap-2 items-end">
            <label class="field">
              <span>Role</span>
              <select name="role" [(ngModel)]="newRoleId" required>
                <option value="">Select…</option>
                @for (r of roles(); track r.id) {
                  <option [value]="r.id">{{ r.code }} — {{ r.label }}</option>
                }
              </select>
            </label>
            <label class="field">
              <span>Scope (ltree path)</span>
              <input name="scope" [(ngModel)]="newScope" required placeholder="root" />
            </label>
            <button type="submit" class="btn btn-primary" [disabled]="adding()">Add grant</button>
          </form>
          @if (error()) {
            <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2 mt-2">{{ error() }}</div>
          }
        </div>
      }
    </section>
  `
})
export class UserDetailComponent implements OnInit {
  private svc = inject(UserService);
  private roleSvc = inject(RoleService);
  private route = inject(ActivatedRoute);

  id = this.route.snapshot.paramMap.get('id')!;
  user = signal<UserDetailResponse | null>(null);
  roles = signal<RoleResponse[]>([]);
  loading = signal(true);
  adding = signal(false);
  error = signal<string | null>(null);

  newRoleId = '';
  newScope = '';

  roleMap = computed(() => new Map(this.roles().map(r => [r.id, r])));
  roleLabel = (id: string) => {
    const r = this.roleMap().get(id);
    return r ? `${r.code} — ${r.label}` : id;
  };

  ngOnInit(): void {
    forkJoin({ user: this.svc.get(this.id), roles: this.roleSvc.list() }).subscribe({
      next: ({ user, roles }) => { this.user.set(user); this.roles.set(roles); this.loading.set(false); },
      error: e => { this.error.set(e?.error?.message ?? 'Failed to load'); this.loading.set(false); }
    });
  }

  toggleStatus(): void {
    const u = this.user()!;
    const obs = u.status === 'ACTIVE' ? this.svc.disable(u.id) : this.svc.enable(u.id);
    obs.subscribe({ next: () => this.reload(), error: e => this.error.set(e?.error?.message ?? 'Failed') });
  }

  addGrant(ev: Event): void {
    ev.preventDefault();
    this.adding.set(true);
    this.error.set(null);
    this.svc.addGrant(this.id, { roleId: this.newRoleId, scopeRoot: this.newScope }).subscribe({
      next: () => { this.adding.set(false); this.newRoleId = ''; this.newScope = ''; this.reload(); },
      error: e => { this.adding.set(false); this.error.set(e?.error?.message ?? 'Failed'); }
    });
  }

  revoke(grantId: string): void {
    if (!confirm('Revoke this grant?')) return;
    this.svc.revokeGrant(this.id, grantId).subscribe({
      next: () => this.reload(),
      error: e => this.error.set(e?.error?.message ?? 'Failed')
    });
  }

  private reload(): void {
    this.svc.get(this.id).subscribe({
      next: u => this.user.set(u),
      error: e => this.error.set(e?.error?.message ?? 'Failed')
    });
  }
}
