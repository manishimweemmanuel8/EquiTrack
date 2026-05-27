import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AccountService } from '../../core/account.service';

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="min-h-screen flex items-center justify-center p-6 bg-light_cyan-700">
      <div class="w-full max-w-md card">
        <h1 class="text-2xl font-bold text-deep_twilight-500 mb-1">Reset password</h1>
        <p class="text-deep_twilight-300 text-sm mb-6">Choose a new password for your account.</p>

        @if (done()) {
          <div class="bg-light_cyan-500 text-deep_twilight-500 text-sm rounded px-3 py-2 mb-4">
            Password updated. You can sign in now.
          </div>
          <a routerLink="/login" class="btn btn-primary w-full justify-center">Go to sign in</a>
        } @else {
          <form (submit)="submit($event)" class="grid gap-4">
            <label class="field">
              <span>New password</span>
              <input type="password" name="pwd" [(ngModel)]="password" minlength="8" required />
            </label>
            <label class="field">
              <span>Confirm</span>
              <input type="password" name="pwd2" [(ngModel)]="confirm" minlength="8" required />
            </label>
            @if (error()) {
              <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
            }
            <button type="submit" class="btn btn-primary w-full justify-center" [disabled]="loading()">
              {{ loading() ? 'Saving…' : 'Reset password' }}
            </button>
          </form>
        }
      </div>
    </div>
  `
})
export class ResetPasswordComponent {
  private accounts = inject(AccountService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  token = this.route.snapshot.paramMap.get('token') ?? '';
  password = '';
  confirm = '';
  loading = signal(false);
  error = signal<string | null>(null);
  done = signal(false);

  submit(ev: Event): void {
    ev.preventDefault();
    if (this.password !== this.confirm) {
      this.error.set('Passwords do not match');
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    this.accounts.resetPassword(this.token, this.password).subscribe({
      next: () => { this.loading.set(false); this.done.set(true); },
      error: err => { this.loading.set(false); this.error.set(err?.error?.message ?? 'Reset failed'); }
    });
  }
}
