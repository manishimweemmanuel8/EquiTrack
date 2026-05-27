import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { SyncService } from '../../core/sync.service';

interface NavItem { label: string; icon: string; route: string; disabled?: boolean; }

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="min-h-screen grid grid-rows-[56px_1fr] grid-cols-[auto_1fr] bg-ink-50"
         style="grid-template-areas: 'side top' 'side main';">

      <aside class="bg-white border-r border-ink-200 flex flex-col transition-[width]"
             [class]="collapsed() ? 'w-16' : 'w-60'"
             style="grid-area: side;">
        <div class="h-14 flex items-center gap-3 px-4 border-b border-ink-200">
          <a [routerLink]="home()" class="inline-flex items-center gap-2.5 no-underline">
            <span class="w-9 h-9 rounded-lg bg-electric_blue-500 inline-flex items-center justify-center text-white font-extrabold">E</span>
            @if (!collapsed()) {
              <span class="font-semibold text-ink-900 tracking-tight">EquiTrack</span>
            }
          </a>
          <button class="ml-auto w-7 h-7 rounded-md inline-flex items-center justify-center text-ink-500 hover:bg-ink-100 hover:text-ink-800 bg-transparent border-0 cursor-pointer"
                  (click)="toggleNav()" aria-label="Toggle navigation">
            <i class="pi pi-bars text-sm"></i>
          </button>
        </div>

        <nav class="flex flex-col py-4">
          @if (!collapsed()) {
            <div class="px-4 pb-2 text-[11px] font-semibold uppercase tracking-wider text-ink-400">
              Main Navigation
            </div>
          }
          @for (item of nav(); track item.route) {
            <a class="nav-link"
               [routerLink]="item.route"
               routerLinkActive="nav-link-active"
               [class.opacity-40]="item.disabled"
               [class.pointer-events-none]="item.disabled"
               [attr.aria-disabled]="item.disabled ? 'true' : null">
              <i class="pi {{ item.icon }} w-4 text-center"></i>
              @if (!collapsed()) { <span>{{ item.label }}</span> }
            </a>
          }
        </nav>
      </aside>

      <header class="bg-white border-b border-ink-200 flex items-center justify-end gap-3 px-6"
              style="grid-area: top;">
        <!-- Offline sync status -->
        <span class="inline-flex items-center gap-1.5 text-xs font-medium px-2 py-1 rounded-full"
              [class]="sync.online() ? 'bg-green-100 text-green-700' : 'bg-amber-100 text-amber-700'"
              [title]="sync.lastSyncedAt() ? 'Last sync: ' + sync.lastSyncedAt() : 'Never synced'">
          <span class="w-1.5 h-1.5 rounded-full"
                [class]="sync.online() ? 'bg-green-500' : 'bg-amber-500'"></span>
          @if (sync.online()) { Online } @else { Offline }
          @if (sync.queueDepth() > 0) {
            <span class="ml-1 bg-amber-500 text-white text-[10px] font-bold rounded-full px-1.5 py-0.5 leading-none"
                  [title]="sync.queueDepth() + ' operations pending upload'">
              {{ sync.queueDepth() }}
            </span>
          }
        </span>
        @if (roleBadge()) {
          <span class="px-2 py-0.5 text-[10px] uppercase tracking-wider font-bold rounded bg-electric_blue-900/40 text-electric_blue-300">
            {{ roleBadge() }}
          </span>
        }
        <a routerLink="/profile"
           class="inline-flex items-center gap-2 pr-3 pl-1 py-1 rounded-full hover:bg-ink-100 no-underline text-ink-800"
           title="My profile">
          <span class="w-7 h-7 rounded-full bg-electric_blue-500 text-white inline-flex items-center justify-center font-bold text-xs">{{ initials() }}</span>
          <div class="flex flex-col leading-tight">
            <span class="text-sm font-semibold">{{ user()?.displayName || 'User' }}</span>
            <span class="text-[11px] text-ink-500">{{ user()?.email }}</span>
          </div>
        </a>
        <button class="text-ink-600 px-3 py-1.5 rounded-lg inline-flex items-center gap-1.5 text-sm hover:bg-ink-100 bg-transparent border-0 cursor-pointer"
                (click)="signOut()">
          <i class="pi pi-sign-out"></i><span>Sign out</span>
        </button>
      </header>

      <main class="overflow-auto" style="grid-area: main;">
        <router-outlet />
      </main>
    </div>
  `
})
export class ShellComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  protected sync = inject(SyncService);

  collapsed = signal(false);
  user = this.auth.currentUser;
  initials = computed(() => {
    const n = this.user()?.displayName || this.user()?.email || '?';
    return n.split(/[\s@.]+/).filter(Boolean).slice(0, 2).map(s => s[0]?.toUpperCase()).join('') || '?';
  });

  isSysAdmin = computed(() => this.auth.roles().includes('SYS_ADMIN'));
  isTenantAdmin = computed(() => this.auth.roles().includes('TENANT_ADMIN'));
  roleBadge = computed(() => {
    const r = this.auth.roles();
    if (r.includes('SYS_ADMIN')) return 'Platform Admin';
    if (r.includes('TENANT_ADMIN')) return 'Tenant Admin';
    return null;
  });

  home = computed(() => this.isSysAdmin() ? '/admin/tenants' : '/org');

  nav = computed<NavItem[]>(() => {
    if (this.isSysAdmin()) {
      return [
        { label: 'Tenants', icon: 'pi-building', route: '/admin/tenants' },
        { label: 'Onboard', icon: 'pi-plus-circle', route: '/admin/tenants/new' },
        { label: 'Roles', icon: 'pi-shield', route: '/admin/roles' },
        { label: 'Users', icon: 'pi-users', route: '/admin/users' },
        { label: 'Invitations', icon: 'pi-send', route: '/admin/invitations' },
        { label: 'Audit log', icon: 'pi-history', route: '/admin/audit' }
      ];
    }
    const items: NavItem[] = [
      { label: 'Dashboard', icon: 'pi-th-large', route: '/org', disabled: true },
      { label: 'Organization', icon: 'pi-sitemap', route: '/org' }
    ];
    if (this.isTenantAdmin()) {
      items.push(
        { label: 'Roles', icon: 'pi-shield', route: '/admin/roles' },
        { label: 'Users', icon: 'pi-users', route: '/admin/users' },
        { label: 'Invitations', icon: 'pi-send', route: '/admin/invitations' },
        { label: 'Audit log', icon: 'pi-history', route: '/admin/audit' }
      );
    }
    items.push(
      { label: 'Assets', icon: 'pi-box', route: '/assets' },
      { label: 'Inbox', icon: 'pi-inbox', route: '/inbox' },
      { label: 'Map', icon: 'pi-map', route: '/map' },
      { label: 'Depreciation', icon: 'pi-chart-line', route: '/depreciation' },
      { label: 'Audits', icon: 'pi-history', route: '/org', disabled: true },
      { label: 'Reports', icon: 'pi-chart-bar', route: '/org', disabled: true }
    );
    return items;
  });

  toggleNav(): void { this.collapsed.update(v => !v); }

  signOut(): void {
    this.auth.logout().subscribe({
      next: () => this.router.navigate(['/login']),
      error: () => this.router.navigate(['/login'])
    });
  }
}
