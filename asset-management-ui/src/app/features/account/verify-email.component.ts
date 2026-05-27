import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AccountService } from '../../core/account.service';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="min-h-screen flex items-center justify-center p-6 bg-light_cyan-700">
      <div class="w-full max-w-md card text-center">
        <h1 class="text-2xl font-bold text-deep_twilight-500 mb-4">Email verification</h1>
        @if (state() === 'loading') {
          <p class="text-deep_twilight-300">Verifying…</p>
        } @else if (state() === 'ok') {
          <p class="text-deep_twilight-500 mb-4">Your email is now verified.</p>
          <a routerLink="/login" class="btn btn-primary w-full justify-center">Continue</a>
        } @else {
          <p class="text-red-700 mb-4">{{ error() }}</p>
          <a routerLink="/login" class="btn btn-secondary w-full justify-center">Back to sign in</a>
        }
      </div>
    </div>
  `
})
export class VerifyEmailComponent implements OnInit {
  private accounts = inject(AccountService);
  private route = inject(ActivatedRoute);

  state = signal<'loading' | 'ok' | 'err'>('loading');
  error = signal('Verification failed');

  ngOnInit(): void {
    const token = this.route.snapshot.paramMap.get('token') ?? '';
    if (!token) {
      this.state.set('err');
      this.error.set('Missing token');
      return;
    }
    this.accounts.confirmEmailVerification(token).subscribe({
      next: () => this.state.set('ok'),
      error: err => { this.error.set(err?.error?.message ?? 'Verification failed'); this.state.set('err'); }
    });
  }
}
