import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AccountService } from '../../core/account.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="min-h-screen flex items-center justify-center p-6 bg-light_cyan-700">
      <div class="w-full max-w-md card">
        <h1 class="text-2xl font-bold text-deep_twilight-500 mb-1">Forgot your password?</h1>
        <p class="text-deep_twilight-300 text-sm mb-6">Enter your email and we'll send a reset link.</p>

        @if (sent()) {
          <div class="bg-light_cyan-500 text-deep_twilight-500 text-sm rounded px-3 py-2 mb-4">
            If an account exists for that email, a reset link is on its way.
          </div>
          <a routerLink="/login" class="btn btn-primary w-full justify-center">Back to sign in</a>
        } @else {
          <form (submit)="submit($event)" class="grid gap-4">
            <label class="field">
              <span>Email</span>
              <input type="email" name="email" [(ngModel)]="email" required />
            </label>
            @if (error()) {
              <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
            }
            <button type="submit" class="btn btn-primary w-full justify-center" [disabled]="loading()">
              {{ loading() ? 'Sending…' : 'Send reset link' }}
            </button>
            <a routerLink="/login" class="text-xs text-deep_twilight-300 text-center">Back to sign in</a>
          </form>
        }
      </div>
    </div>
  `
})
export class ForgotPasswordComponent {
  private accounts = inject(AccountService);
  email = '';
  loading = signal(false);
  error = signal<string | null>(null);
  sent = signal(false);

  submit(ev: Event): void {
    ev.preventDefault();
    this.loading.set(true);
    this.error.set(null);
    this.accounts.forgotPassword(this.email).subscribe({
      next: () => { this.loading.set(false); this.sent.set(true); },
      error: err => { this.loading.set(false); this.error.set(err?.error?.message ?? 'Request failed'); }
    });
  }
}
