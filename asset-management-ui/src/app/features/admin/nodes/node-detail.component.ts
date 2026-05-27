import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { OrgMember, OrgNode, OrgService } from '../../../core/org.service';
import { UserResponse, UserService } from '../../../core/user.service';
import { DatePipe } from '@angular/common';

@Component({
  selector: 'app-node-detail',
  standalone: true,
  imports: [FormsModule, RouterLink, DatePipe],
  template: `
    <section class="grid gap-4 max-w-3xl">
      <a routerLink="/org" class="text-xs text-deep_twilight-300">&larr; Back to organization</a>

      @if (!node()) {
        <p>Loading…</p>
      } @else {
        <header class="flex items-center justify-between">
          <div>
            <h1 class="text-2xl font-bold text-deep_twilight-500">{{ node()!.name }}</h1>
            <p class="font-mono text-xs text-deep_twilight-300">{{ node()!.path }}</p>
          </div>
          <div class="flex gap-2">
            @if (!node()!.archivedAt) {
              <button class="btn btn-secondary" (click)="archive()">Archive</button>
            } @else {
              <span class="px-2 py-1 text-xs rounded bg-deep_twilight-900 text-deep_twilight-300">Archived</span>
            }
            <button class="btn btn-danger" (click)="remove()">Delete</button>
          </div>
        </header>

        <div class="card">
          <h2 class="text-lg font-semibold text-deep_twilight-500 mb-3">Details</h2>
          <form (submit)="save($event)" class="grid gap-3">
            <label class="field">
              <span>Name</span>
              <input name="name" [(ngModel)]="name" required maxlength="255" />
            </label>
            <div class="flex justify-end">
              <button type="submit" class="btn btn-primary" [disabled]="saving()">Save</button>
            </div>
          </form>
        </div>

        <div class="card">
          <h2 class="text-lg font-semibold text-deep_twilight-500 mb-3">Members</h2>
          <table class="w-full text-sm mb-3">
            <thead class="text-left text-deep_twilight-300 border-b">
              <tr><th class="py-2">User</th><th>Assigned</th><th></th></tr>
            </thead>
            <tbody>
              @for (m of members(); track m.id) {
                <tr class="border-b last:border-0">
                  <td class="py-2">{{ userLabel(m.userId) }}</td>
                  <td class="text-xs">{{ m.assignedAt | date:'short' }}</td>
                  <td class="text-right">
                    <button class="text-red-700" (click)="removeMember(m.id)">Remove</button>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="3" class="py-2 text-deep_twilight-300">No members.</td></tr>
              }
            </tbody>
          </table>

          <form (submit)="addMember($event)" class="grid sm:grid-cols-[1fr_auto] gap-2 items-end">
            <label class="field">
              <span>User</span>
              <select [(ngModel)]="newUserId" name="user" required>
                <option value="">Select…</option>
                @for (u of users(); track u.id) {
                  <option [value]="u.id">{{ u.email }} — {{ u.displayName }}</option>
                }
              </select>
            </label>
            <button type="submit" class="btn btn-primary" [disabled]="adding()">Add member</button>
          </form>
        </div>

        @if (error()) {
          <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
        }
      }
    </section>
  `
})
export class NodeDetailComponent implements OnInit {
  private org = inject(OrgService);
  private userSvc = inject(UserService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  id = this.route.snapshot.paramMap.get('id')!;
  node = signal<OrgNode | null>(null);
  members = signal<OrgMember[]>([]);
  users = signal<UserResponse[]>([]);
  name = '';
  newUserId = '';

  saving = signal(false);
  adding = signal(false);
  error = signal<string | null>(null);

  ngOnInit(): void {
    forkJoin({
      node: this.org.get(this.id),
      members: this.org.listMembers(this.id),
      users: this.userSvc.list()
    }).subscribe({
      next: ({ node, members, users }) => {
        this.node.set(node); this.members.set(members); this.users.set(users);
        this.name = node.name;
      },
      error: e => this.error.set(e?.error?.message ?? 'Failed to load')
    });
  }

  userLabel = (id: string) => {
    const u = this.users().find(x => x.id === id);
    return u ? `${u.email}` : id;
  };

  save(ev: Event): void {
    ev.preventDefault();
    this.saving.set(true);
    this.org.update(this.id, { name: this.name }).subscribe({
      next: n => { this.node.set(n); this.saving.set(false); },
      error: e => { this.saving.set(false); this.error.set(e?.error?.message ?? 'Save failed'); }
    });
  }

  archive(): void {
    if (!confirm('Archive this node?')) return;
    this.org.archive(this.id).subscribe({
      next: n => this.node.set(n),
      error: e => this.error.set(e?.error?.message ?? 'Archive failed')
    });
  }

  remove(): void {
    if (!confirm('Delete this node permanently? This is blocked if it has children or members.')) return;
    this.org.remove(this.id).subscribe({
      next: () => this.router.navigate(['/org']),
      error: e => this.error.set(e?.error?.message ?? 'Delete failed')
    });
  }

  addMember(ev: Event): void {
    ev.preventDefault();
    this.adding.set(true);
    this.error.set(null);
    this.org.assignMember(this.id, { userId: this.newUserId }).subscribe({
      next: () => {
        this.adding.set(false); this.newUserId = '';
        this.org.listMembers(this.id).subscribe(m => this.members.set(m));
      },
      error: e => { this.adding.set(false); this.error.set(e?.error?.message ?? 'Failed'); }
    });
  }

  removeMember(mid: string): void {
    if (!confirm('Remove this member?')) return;
    this.org.removeMember(this.id, mid).subscribe({
      next: () => this.org.listMembers(this.id).subscribe(m => this.members.set(m)),
      error: e => this.error.set(e?.error?.message ?? 'Failed')
    });
  }
}
