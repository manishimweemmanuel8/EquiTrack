import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { OnboardTenantRequest, TenantService, TierSpec } from '../../core/tenant.service';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';

interface WizardTier extends TierSpec { id: number; }

@Component({
  selector: 'app-tenant-onboard',
  standalone: true,
  imports: [FormsModule, RouterLink, PageHeaderComponent],
  template: `
    <div class="p-6 max-w-3xl mx-auto">
      <app-page-header
        title="Onboard new organization"
        subtitle="Create a tenant, define its hierarchy, and provision its first administrator.">
        <a routerLink="/admin/tenants" class="btn btn-secondary"><i class="pi pi-arrow-left"></i><span>Back</span></a>
      </app-page-header>

      <ol class="flex gap-1 mb-6 border-b border-ink-200">
        @for (s of steps; track s.n) {
          <li class="stepper-tab"
              [class.stepper-tab-active]="step() === s.n"
              [class.stepper-tab-done]="step() > s.n">
            <i class="pi {{ s.icon }}"></i>
            <span>{{ s.title }}</span>
          </li>
        }
      </ol>

      @if (error()) {
        <div class="mb-4 px-3 py-2 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{{ error() }}</div>
      }

      <div class="card">
        @switch (step()) {
          @case (1) {
            <h2 class="font-semibold text-deep_twilight-500 mb-4">Tenant identity</h2>
            <div class="grid gap-4">
              <label class="field">
                <span>Tenant code <span class="text-electric_blue-500">*</span></span>
                <input [(ngModel)]="code" name="code" placeholder="e.g. ACME" required />
                <span class="text-[11px] font-normal text-deep_twilight-300">Short uppercase identifier (max 64 chars).</span>
              </label>
              <label class="field">
                <span>Display name <span class="text-electric_blue-500">*</span></span>
                <input [(ngModel)]="displayName" name="displayName" placeholder="Acme Corporation" required />
              </label>
            </div>
          }
          @case (2) {
            <div class="flex justify-between items-center mb-4">
              <h2 class="font-semibold text-deep_twilight-500">Hierarchy tiers</h2>
              <button type="button" class="btn btn-secondary text-xs !py-1.5" (click)="addTier()">
                <i class="pi pi-plus"></i><span>Add tier</span>
              </button>
            </div>
            <p class="text-xs text-deep_twilight-300 mb-4">Define the org-tree levels from top (depth 1) to leaf. Example: Country → Region → Site.</p>
            <div class="grid gap-3">
              @for (t of tiers(); track t.id; let i = $index) {
                <div class="grid grid-cols-[60px_1fr_2fr_auto_auto] gap-2 items-center px-3 py-2 border border-pale_aqua-700 rounded">
                  <input type="number" min="1" max="12" [(ngModel)]="t.depth" name="depth-{{i}}" class="!px-2" />
                  <input [(ngModel)]="t.code" name="code-{{i}}" placeholder="CODE" />
                  <input [(ngModel)]="t.label" name="label-{{i}}" placeholder="Label" />
                  <label class="inline-flex items-center gap-1.5 text-xs text-deep_twilight-300">
                    <input type="checkbox" [(ngModel)]="t.allowSkip" name="skip-{{i}}" />Skip
                  </label>
                  <button type="button" class="text-red-500 hover:text-red-700" (click)="removeTier(t.id)">
                    <i class="pi pi-trash"></i>
                  </button>
                </div>
              }
              @if (tiers().length === 0) {
                <p class="text-sm text-deep_twilight-300 italic">No tiers yet — add at least one.</p>
              }
            </div>
          }
          @case (3) {
            <h2 class="font-semibold text-deep_twilight-500 mb-4">Root organization node</h2>
            <p class="text-xs text-deep_twilight-300 mb-4">The top of the tree. Must reference one of the tiers above (typically depth 1).</p>
            <div class="grid gap-4">
              <label class="field">
                <span>Tier <span class="text-electric_blue-500">*</span></span>
                <select [(ngModel)]="rootTierCode" name="rootTier" required>
                  <option value="">— Select tier —</option>
                  @for (t of tiers(); track t.id) {
                    <option [value]="t.code">{{ t.code }} — {{ t.label }} (depth {{ t.depth }})</option>
                  }
                </select>
              </label>
              <label class="field">
                <span>Node code <span class="text-electric_blue-500">*</span></span>
                <input [(ngModel)]="rootCode" name="rootCode" placeholder="e.g. RW" required />
              </label>
              <label class="field">
                <span>Node name <span class="text-electric_blue-500">*</span></span>
                <input [(ngModel)]="rootName" name="rootName" placeholder="Rwanda" required />
              </label>
            </div>
          }
          @case (4) {
            <h2 class="font-semibold text-deep_twilight-500 mb-4">First tenant administrator</h2>
            <p class="text-xs text-deep_twilight-300 mb-4">This user receives TENANT_ADMIN scoped to the root node above.</p>
            <div class="grid gap-4">
              <label class="field">
                <span>Email <span class="text-electric_blue-500">*</span></span>
                <input type="email" [(ngModel)]="adminEmail" name="adminEmail" placeholder="admin@acme.test" required />
              </label>
              <label class="field">
                <span>Display name <span class="text-electric_blue-500">*</span></span>
                <input [(ngModel)]="adminDisplayName" name="adminDisplayName" placeholder="Alice Admin" required />
              </label>
              <label class="field">
                <span>Password <span class="text-electric_blue-500">*</span></span>
                <input type="password" [(ngModel)]="adminPassword" name="adminPassword" minlength="8" required />
                <span class="text-[11px] font-normal text-deep_twilight-300">At least 8 characters.</span>
              </label>
            </div>

            <div class="mt-6 p-4 bg-light_cyan-800 rounded border border-pale_aqua-700">
              <h3 class="text-xs font-bold uppercase tracking-wider text-deep_twilight-300 mb-2">Review</h3>
              <dl class="grid grid-cols-2 gap-y-1.5 text-sm">
                <dt class="text-deep_twilight-300">Tenant</dt><dd><strong>{{ code }}</strong> · {{ displayName }}</dd>
                <dt class="text-deep_twilight-300">Tiers</dt><dd>{{ tiers().length }} ({{ tierSummary() }})</dd>
                <dt class="text-deep_twilight-300">Root node</dt><dd>{{ rootCode }} — {{ rootName }}</dd>
                <dt class="text-deep_twilight-300">Admin</dt><dd>{{ adminEmail }}</dd>
              </dl>
            </div>
          }
        }
      </div>

      <div class="flex justify-between gap-2 mt-6">
        <button type="button" class="btn btn-secondary"
                [disabled]="step() === 1 || submitting()" (click)="back()">
          <i class="pi pi-arrow-left"></i><span>Back</span>
        </button>
        @if (step() < 4) {
          <button type="button" class="btn btn-primary"
                  [disabled]="!canAdvance()" (click)="next()">
            <span>Next</span><i class="pi pi-arrow-right"></i>
          </button>
        } @else {
          <button type="button" class="btn btn-primary"
                  [disabled]="!canSubmit() || submitting()" (click)="submit()">
            <i class="pi pi-check"></i>
            <span>{{ submitting() ? 'Onboarding…' : 'Onboard tenant' }}</span>
          </button>
        }
      </div>
    </div>
  `
})
export class TenantOnboardComponent {
  private svc = inject(TenantService);
  private router = inject(Router);

  step = signal(1);
  submitting = signal(false);
  error = signal<string | null>(null);

  steps = [
    { n: 1, title: 'Identity',      icon: 'pi-id-card' },
    { n: 2, title: 'Tiers',         icon: 'pi-sitemap' },
    { n: 3, title: 'Root node',     icon: 'pi-folder' },
    { n: 4, title: 'Administrator', icon: 'pi-user' }
  ];

  code = '';
  displayName = '';
  tiers = signal<WizardTier[]>([
    { id: 1, depth: 1, code: 'COUNTRY', label: 'Country', allowSkip: false },
    { id: 2, depth: 2, code: 'REGION', label: 'Region', allowSkip: false },
    { id: 3, depth: 3, code: 'SITE', label: 'Site', allowSkip: false }
  ]);
  private nextTierId = 4;

  rootTierCode = 'COUNTRY';
  rootCode = '';
  rootName = '';

  adminEmail = '';
  adminDisplayName = '';
  adminPassword = '';

  tierSummary = computed(() => this.tiers().map(t => t.code).join(' → '));

  canAdvance(): boolean {
    switch (this.step()) {
      case 1: return this.code.trim().length > 0 && this.displayName.trim().length > 0;
      case 2: return this.tiers().length > 0 && this.tiers().every(t => t.code && t.label && t.depth);
      case 3: return !!this.rootTierCode && this.rootCode.trim().length > 0 && this.rootName.trim().length > 0;
      default: return true;
    }
  }

  canSubmit(): boolean {
    return this.canAdvance() &&
      this.adminEmail.trim().length > 0 &&
      this.adminDisplayName.trim().length > 0 &&
      this.adminPassword.length >= 8;
  }

  next(): void { if (this.canAdvance()) this.step.update(s => Math.min(4, s + 1)); }
  back(): void { this.step.update(s => Math.max(1, s - 1)); }

  addTier(): void {
    const nextDepth = (Math.max(0, ...this.tiers().map(t => t.depth)) + 1) as number;
    this.tiers.update(list => [...list, { id: this.nextTierId++, depth: nextDepth, code: '', label: '', allowSkip: false }]);
  }
  removeTier(id: number): void {
    this.tiers.update(list => list.filter(t => t.id !== id));
  }

  submit(): void {
    this.error.set(null);
    this.submitting.set(true);
    const req: OnboardTenantRequest = {
      code: this.code.trim().toUpperCase(),
      displayName: this.displayName.trim(),
      tiers: this.tiers().map(t => ({ depth: Number(t.depth), code: t.code.trim().toUpperCase(), label: t.label.trim(), allowSkip: t.allowSkip })),
      rootNode: { tierCode: this.rootTierCode.trim().toUpperCase(), code: this.rootCode.trim().toLowerCase(), name: this.rootName.trim() }
    };
    this.svc.onboard(req).subscribe({
      next: tenant => {
        this.svc.bootstrapAdmin({
          tenantId: tenant.tenantId,
          rootNodePath: tenant.rootNodePath,
          adminEmail: this.adminEmail.trim(),
          adminPassword: this.adminPassword,
          adminDisplayName: this.adminDisplayName.trim()
        }).subscribe({
          next: () => {
            this.submitting.set(false);
            this.router.navigate(['/admin/tenants']);
          },
          error: err => {
            this.submitting.set(false);
            this.error.set('Tenant created but admin bootstrap failed: ' + (err?.error?.message ?? err?.statusText ?? 'unknown error'));
          }
        });
      },
      error: err => {
        this.submitting.set(false);
        this.error.set(err?.error?.message ?? err?.statusText ?? 'Failed to create tenant');
      }
    });
  }
}
