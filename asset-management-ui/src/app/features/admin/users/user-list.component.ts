import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { UserResponse, UserService } from '../../../core/user.service';

@Component({
  selector: 'app-user-list',
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="grid gap-4">
      <header class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-deep_twilight-500">Users</h1>
          <p class="text-deep_twilight-300 text-sm">All users in your tenant.</p>
        </div>
        <a routerLink="/admin/invitations" class="btn btn-primary"><i class="pi pi-send"></i>Invite user</a>
      </header>

      @if (loading()) { <p>Loading…</p> }
      @else if (error()) { <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div> }
      @else {
        <div class="card overflow-auto">
          <table class="w-full text-sm">
            <thead class="text-left text-deep_twilight-300 border-b">
              <tr><th class="py-2">Email</th><th>Name</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              @for (u of users(); track u.id) {
                <tr class="border-b last:border-0">
                  <td class="py-2">{{ u.email }}</td>
                  <td>{{ u.displayName }}</td>
                  <td>
                    <span class="px-2 py-0.5 rounded text-xs"
                          [class.bg-light_cyan-500]="u.status === 'ACTIVE'"
                          [class.bg-red-100]="u.status !== 'ACTIVE'">
                      {{ u.status }}
                    </span>
                  </td>
                  <td class="text-right"><a [routerLink]="['/admin/users', u.id]" class="text-electric_blue-500">Manage</a></td>
                </tr>
              } @empty {
                <tr><td colspan="4" class="py-4 text-center text-deep_twilight-300">No users yet.</td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `
})
export class UserListComponent implements OnInit {
  private svc = inject(UserService);
  users = signal<UserResponse[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.svc.list().subscribe({
      next: u => { this.users.set(u); this.loading.set(false); },
      error: e => { this.error.set(e?.error?.message ?? 'Failed to load'); this.loading.set(false); }
    });
  }
}
