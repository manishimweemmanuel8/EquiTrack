import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="min-h-screen grid lg:grid-cols-[480px_1fr] bg-light_cyan-700">
      <aside class="hidden lg:flex flex-col gap-6 p-10 text-white bg-gradient-to-b from-deep_twilight-200 to-deep_twilight-400">
        <a routerLink="/" class="inline-flex items-center gap-2.5 font-bold text-white">
          <span class="w-8 h-8 rounded bg-electric_blue-500 inline-flex items-center justify-center font-extrabold">E</span>
          <span>EquiTrack</span>
        </a>
        <h2 class="text-white text-3xl mt-auto leading-tight font-bold">Sign in to your<br/>asset control plane.</h2>
        <ul class="grid gap-2.5 text-sm text-white/85">
          <li><i class="pi pi-check text-turquoise_surf-500 mr-2"></i>Hierarchical access control</li>
          <li><i class="pi pi-check text-turquoise_surf-500 mr-2"></i>Immutable audit trail</li>
          <li><i class="pi pi-check text-turquoise_surf-500 mr-2"></i>Multi-tenant by design</li>
        </ul>
        <div class="text-white/50 text-xs">© EquiTrack · All rights reserved</div>
      </aside>

      <main class="flex items-center justify-center p-6">
        <div class="w-full max-w-md card">
          <header class="mb-6">
            <h1 class="text-2xl font-bold text-deep_twilight-500 mb-1">Sign in</h1>
            <p class="text-deep_twilight-300 text-sm">Enter your credentials to continue.</p>
          </header>

          <form (submit)="submit($event)" autocomplete="on" class="grid gap-4">
            <label class="field">
              <span>Email</span>
              <input name="email" type="email" autocomplete="username"
                     [(ngModel)]="email" required placeholder="you@company.com" />
            </label>

            <label class="field">
              <span>Password</span>
              <input name="password" type="password" autocomplete="current-password"
                     [(ngModel)]="password" required />
            </label>

            @if (error()) {
              <div class="bg-deep_twilight-900 border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
            }

            <button type="submit" class="btn btn-primary w-full justify-center"
                    [disabled]="loading()">
              {{ loading() ? 'Signing in…' : 'Sign in' }}
            </button>

            <div class="flex justify-between text-xs text-deep_twilight-300">
              <a routerLink="/forgot-password">Forgot password?</a>
              <a routerLink="/">Back to home</a>
            </div>
          </form>
        </div>
      </main>
    </div>
  `
})
export class LoginComponent {
  private auth = inject(AuthService);
  private router = inject(Router);

  email = '';
  password = '';
  loading = signal(false);
  error = signal<string | null>(null);

  submit(ev: Event): void {
    ev.preventDefault();
    this.loading.set(true);
    this.error.set(null);
    this.auth.login({ email: this.email, password: this.password }).subscribe({
      next: () => {
        this.loading.set(false);
        const dest = this.auth.roles().includes('SYS_ADMIN') ? '/admin/tenants' : '/org';
        this.router.navigate([dest]);
      },
      error: err => {
        this.loading.set(false);
        const msg = err?.status === 401
          ? 'Invalid email or password'
          : err?.status === 423
            ? 'Account is temporarily locked. Try again later.'
            : err?.error?.message ?? 'Sign in failed';
        this.error.set(msg);
      }
    });
  }
}
