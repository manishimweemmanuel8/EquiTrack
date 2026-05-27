import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { sysAdminGuard } from './core/sys-admin.guard';
import { tenantAdminGuard } from './core/tenant-admin.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./features/landing/landing.component').then(m => m.LandingComponent)
  },
  {
    path: 'login',
    loadComponent: () => import('./features/login/login.component').then(m => m.LoginComponent)
  },
  {
    path: 'auth/callback',
    loadComponent: () => import('./features/auth/sso-callback.component').then(m => m.SsoCallbackComponent)
  },
  {
    path: 'forgot-password',
    loadComponent: () => import('./features/account/forgot-password.component').then(m => m.ForgotPasswordComponent)
  },
  {
    path: 'reset-password/:token',
    loadComponent: () => import('./features/account/reset-password.component').then(m => m.ResetPasswordComponent)
  },
  {
    path: 'verify-email/:token',
    loadComponent: () => import('./features/account/verify-email.component').then(m => m.VerifyEmailComponent)
  },
  {
    path: 'accept-invite/:token',
    loadComponent: () => import('./features/account/accept-invite.component').then(m => m.AcceptInviteComponent)
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./shared/layout/shell.component').then(m => m.ShellComponent),
    children: [
      {
        path: 'org',
        loadComponent: () => import('./features/org/org-page.component').then(m => m.OrgPageComponent)
      },
      {
        path: 'profile',
        loadComponent: () => import('./features/account/profile.component').then(m => m.ProfileComponent)
      },
      {
        path: 'admin/tenants',
        canActivate: [sysAdminGuard],
        loadComponent: () => import('./features/admin/tenant-list.component').then(m => m.TenantListComponent)
      },
      {
        path: 'admin/tenants/new',
        canActivate: [sysAdminGuard],
        loadComponent: () => import('./features/admin/tenant-onboard.component').then(m => m.TenantOnboardComponent)
      },
      {
        path: 'admin/roles',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/roles/role-list.component').then(m => m.RoleListComponent)
      },
      {
        path: 'admin/roles/new',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/roles/role-edit.component').then(m => m.RoleEditComponent)
      },
      {
        path: 'admin/roles/:id',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/roles/role-edit.component').then(m => m.RoleEditComponent)
      },
      {
        path: 'admin/users',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/users/user-list.component').then(m => m.UserListComponent)
      },
      {
        path: 'admin/users/:id',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/users/user-detail.component').then(m => m.UserDetailComponent)
      },
      {
        path: 'admin/invitations',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/invitations/invitation-list.component').then(m => m.InvitationListComponent)
      },
      {
        path: 'admin/audit',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/audit/audit-list.component').then(m => m.AuditListComponent)
      },
      {
        path: 'admin/tiers',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/tiers/tier-list.component').then(m => m.TierListComponent)
      },
      {
        path: 'org/nodes/:id',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/admin/nodes/node-detail.component').then(m => m.NodeDetailComponent)
      },
      {
        path: 'admin/templates',
        canActivate: [tenantAdminGuard],
        loadComponent: () => import('./features/assets/template-editor.component').then(m => m.TemplateEditorComponent)
      },
      {
        path: 'assets/new',
        loadComponent: () => import('./features/assets/asset-register.component').then(m => m.AssetRegisterComponent)
      },
      {
        path: 'assets',
        loadComponent: () => import('./features/assets/asset-list.component').then(m => m.AssetListComponent)
      },
      {
        path: 'assets/:id',
        loadComponent: () => import('./features/assets/asset-detail.component').then(m => m.AssetDetailComponent)
      },
      {
        path: 'inbox',
        loadComponent: () => import('./features/transfers/transfer-inbox.component').then(m => m.TransferInboxComponent)
      },
      {
        path: 'map',
        loadComponent: () => import('./features/map/asset-map.component').then(m => m.AssetMapComponent)
      },
      {
        path: 'org/:id/boundary',
        loadComponent: () => import('./features/map/boundary-editor.component').then(m => m.BoundaryEditorComponent)
      },
      {
        path: 'sync-conflicts',
        loadComponent: () => import('./features/sync/sync-conflicts.component').then(m => m.SyncConflictsComponent)
      },
      {
        path: 'depreciation',
        loadComponent: () => import('./features/depreciation/depreciation-runs.component').then(m => m.DepreciationRunsComponent)
      },
      {
        path: 'depreciation/:id',
        loadComponent: () => import('./features/depreciation/depreciation-run-detail.component').then(m => m.DepreciationRunDetailComponent)
      }
    ]
  }
];
