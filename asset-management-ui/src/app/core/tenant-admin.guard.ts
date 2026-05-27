import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const tenantAdminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated) {
    router.navigate(['/login']);
    return false;
  }
  const roles = auth.roles();
  if (!roles.includes('SYS_ADMIN') && !roles.includes('TENANT_ADMIN')) {
    router.navigate(['/org']);
    return false;
  }
  return true;
};
