import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-sso-callback',
  standalone: true,
  template: `
    <div class="flex items-center justify-center min-h-screen">
      <div class="text-center">
        <p class="text-lg">{{ message }}</p>
      </div>
    </div>
  `
})
export class SsoCallbackComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private auth = inject(AuthService);

  message = 'Completing sign-in...';

  ngOnInit(): void {
    const code = this.route.snapshot.queryParamMap.get('code');
    const state = this.route.snapshot.queryParamMap.get('state');
    if (!code || !state) {
      this.message = 'Missing code or state in callback URL.';
      return;
    }
    this.auth.completeSsoLogin(code, state).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: err => {
        this.message = `Sign-in failed: ${err?.error?.message ?? err.message ?? 'unknown error'}`;
      }
    });
  }
}
