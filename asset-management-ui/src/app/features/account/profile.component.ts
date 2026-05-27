import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AccountService } from '../../core/account.service';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [FormsModule],
  template: `
    <section class="grid gap-6 max-w-2xl">
      <header>
        <h1 class="text-2xl font-bold text-deep_twilight-500">My profile</h1>
        <p class="text-deep_twilight-300 text-sm">Manage your account.</p>
      </header>

      <div class="card grid gap-2">
        <h2 class="text-lg font-semibold text-deep_twilight-500">Account</h2>
        <div class="text-sm text-deep_twilight-400 grid gap-1">
          <div><strong>Name:</strong> {{ user()?.displayName }}</div>
          <div><strong>Email:</strong> {{ user()?.email }}</div>
          <div><strong>Roles:</strong> {{ (user()?.roles ?? []).join(', ') || '—' }}</div>
        </div>
      </div>

      <div class="card">
        <h2 class="text-lg font-semibold text-deep_twilight-500 mb-3">Change password</h2>
        <form (submit)="submit($event)" class="grid gap-3">
          <label class="field">
            <span>Current password</span>
            <input type="password" name="current" [(ngModel)]="current" required />
          </label>
          <label class="field">
            <span>New password</span>
            <input type="password" name="next" [(ngModel)]="next" minlength="8" required />
          </label>
          <label class="field">
            <span>Confirm new password</span>
            <input type="password" name="confirm" [(ngModel)]="confirm" minlength="8" required />
          </label>
          @if (error()) {
            <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
          }
          @if (ok()) {
            <div class="bg-light_cyan-500 text-deep_twilight-500 text-sm rounded px-3 py-2">Password changed.</div>
          }
          <button type="submit" class="btn btn-primary" [disabled]="loading()">
            {{ loading() ? 'Saving…' : 'Update password' }}
          </button>
        </form>
      </div>
    </section>
  `
})
export class ProfileComponent {
  private accounts = inject(AccountService);
  private auth = inject(AuthService);

  user = this.auth.currentUser;
  current = '';
  next = '';
  confirm = '';
  loading = signal(false);
  error = signal<string | null>(null);
  ok = signal(false);

  submit(ev: Event): void {
    ev.preventDefault();
    this.error.set(null);
    this.ok.set(false);
    if (this.next !== this.confirm) {
      this.error.set('Passwords do not match');
      return;
    }
    this.loading.set(true);
    this.accounts.changePassword(this.current, this.next).subscribe({
      next: () => {
        this.loading.set(false);
        this.ok.set(true);
        this.current = this.next = this.confirm = '';
      },
      error: err => { this.loading.set(false); this.error.set(err?.error?.message ?? 'Change failed'); }
    });
  }
}
