import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { InvitationResponse, InvitationService } from '../../../core/invitation.service';
import { RoleResponse, RoleService } from '../../../core/role.service';

@Component({
  selector: 'app-invitation-list',
  standalone: true,
  imports: [FormsModule, DatePipe],
  template: `
    <section class="grid gap-4">
      <header>
        <h1 class="text-2xl font-bold text-deep_twilight-500">Invitations</h1>
        <p class="text-deep_twilight-300 text-sm">Invite people into your tenant.</p>
      </header>

      <form (submit)="invite($event)" class="card grid sm:grid-cols-2 lg:grid-cols-5 gap-2 items-end">
        <label class="field">
          <span>Email</span>
          <input type="email" name="email" [(ngModel)]="email" required />
        </label>
        <label class="field">
          <span>Name</span>
          <input name="name" [(ngModel)]="displayName" required />
        </label>
        <label class="field">
          <span>Role</span>
          <select name="role" [(ngModel)]="roleId" required>
            <option value="">Select…</option>
            @for (r of roles(); track r.id) {
              <option [value]="r.id">{{ r.code }}</option>
            }
          </select>
        </label>
        <label class="field">
          <span>Scope</span>
          <input name="scope" [(ngModel)]="scopeRoot" placeholder="root" required />
        </label>
        <button type="submit" class="btn btn-primary" [disabled]="sending()">
          {{ sending() ? 'Sending…' : 'Send invite' }}
        </button>
      </form>

      @if (lastUrl()) {
        <div class="card text-sm">
          <div class="text-deep_twilight-300 mb-1">Invitation sent. Dev mode share link:</div>
          <code class="text-xs break-all">{{ lastUrl() }}</code>
        </div>
      }
      @if (error()) {
        <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
      }

      <div class="card overflow-auto">
        <table class="w-full text-sm">
          <thead class="text-left text-deep_twilight-300 border-b">
            <tr><th class="py-2">Email</th><th>Name</th><th>Role</th><th>Scope</th><th>Status</th><th>Expires</th><th></th></tr>
          </thead>
          <tbody>
            @for (i of invites(); track i.id) {
              <tr class="border-b last:border-0">
                <td class="py-2">{{ i.email }}</td>
                <td>{{ i.displayName }}</td>
                <td>{{ roleLabel(i.roleId) }}</td>
                <td class="font-mono text-xs">{{ i.scopeRoot }}</td>
                <td>{{ i.status }}</td>
                <td class="text-xs">{{ i.expiresAt | date:'short' }}</td>
                <td class="text-right">
                  @if (i.status === 'PENDING') {
                    <button class="text-red-700" (click)="revoke(i.id)">Revoke</button>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="7" class="py-4 text-center text-deep_twilight-300">No invitations yet.</td></tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `
})
export class InvitationListComponent implements OnInit {
  private svc = inject(InvitationService);
  private roleSvc = inject(RoleService);

  invites = signal<InvitationResponse[]>([]);
  roles = signal<RoleResponse[]>([]);
  email = '';
  displayName = '';
  roleId = '';
  scopeRoot = 'root';
  sending = signal(false);
  error = signal<string | null>(null);
  lastUrl = signal<string | null>(null);

  roleMap = computed(() => new Map(this.roles().map(r => [r.id, r])));
  roleLabel = (id: string) => this.roleMap().get(id)?.code ?? id;

  ngOnInit(): void {
    forkJoin({ list: this.svc.list(), roles: this.roleSvc.list() }).subscribe({
      next: ({ list, roles }) => { this.invites.set(list); this.roles.set(roles); },
      error: e => this.error.set(e?.error?.message ?? 'Failed to load')
    });
  }

  invite(ev: Event): void {
    ev.preventDefault();
    this.sending.set(true);
    this.error.set(null);
    this.svc.create({ email: this.email, displayName: this.displayName, roleId: this.roleId, scopeRoot: this.scopeRoot }).subscribe({
      next: inv => {
        this.sending.set(false);
        this.lastUrl.set(inv.acceptUrl ?? null);
        this.email = this.displayName = '';
        this.reload();
      },
      error: e => { this.sending.set(false); this.error.set(e?.error?.message ?? 'Failed'); }
    });
  }

  revoke(id: string): void {
    if (!confirm('Revoke this invitation?')) return;
    this.svc.revoke(id).subscribe({ next: () => this.reload(), error: e => this.error.set(e?.error?.message ?? 'Failed') });
  }

  private reload(): void {
    this.svc.list().subscribe(list => this.invites.set(list));
  }
}
