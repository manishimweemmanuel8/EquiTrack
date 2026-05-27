import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { PERMISSION_CATALOG, RoleResponse, RoleService } from '../../../core/role.service';

@Component({
  selector: 'app-role-edit',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <section class="grid gap-4 max-w-3xl">
      <header>
        <a routerLink="/admin/roles" class="text-xs text-deep_twilight-300">&larr; Back to roles</a>
        <h1 class="text-2xl font-bold text-deep_twilight-500">{{ isNew() ? 'New role' : 'Edit role' }}</h1>
      </header>

      <form (submit)="submit($event)" class="card grid gap-4">
        <label class="field">
          <span>Code</span>
          <input name="code" [(ngModel)]="code" [disabled]="!isNew()" required
                 pattern="^[A-Z][A-Z0-9_]*$" placeholder="OPERATIONS_MANAGER" />
          <small class="text-deep_twilight-300">UPPER_SNAKE_CASE; cannot change after creation.</small>
        </label>
        <label class="field">
          <span>Label</span>
          <input name="label" [(ngModel)]="label" required maxlength="255" />
        </label>

        <fieldset class="grid gap-2">
          <legend class="text-sm font-semibold text-deep_twilight-500">Permissions</legend>
          @for (g of grouped(); track g.group) {
            <div class="border rounded p-2">
              <div class="text-xs uppercase tracking-wide text-deep_twilight-300 mb-1">{{ g.group }}</div>
              <div class="grid grid-cols-2 gap-1">
                @for (p of g.items; track p.key) {
                  <label class="inline-flex items-center gap-2 text-sm">
                    <input type="checkbox" [checked]="permissions().includes(p.key)" (change)="toggle(p.key, $event)" />
                    <span><code class="text-xs">{{ p.key }}</code> — {{ p.label }}</span>
                  </label>
                }
              </div>
            </div>
          }
        </fieldset>

        @if (error()) {
          <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
        }

        <div class="flex gap-2 justify-end">
          @if (!isNew() && role()?.grantCount === 0 && !isProtected()) {
            <button type="button" class="btn btn-danger" (click)="remove()">Delete</button>
          }
          <button type="submit" class="btn btn-primary" [disabled]="saving()">
            {{ saving() ? 'Saving…' : 'Save' }}
          </button>
        </div>
      </form>
    </section>
  `
})
export class RoleEditComponent implements OnInit {
  private svc = inject(RoleService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  id = this.route.snapshot.paramMap.get('id');
  isNew = computed(() => !this.id);
  role = signal<RoleResponse | null>(null);

  code = '';
  label = '';
  permissions = signal<string[]>([]);
  saving = signal(false);
  error = signal<string | null>(null);

  grouped = computed(() => {
    const map = new Map<string, { group: string; items: typeof PERMISSION_CATALOG }>();
    for (const p of PERMISSION_CATALOG) {
      const g = map.get(p.group) ?? { group: p.group, items: [] };
      g.items.push(p);
      map.set(p.group, g);
    }
    return [...map.values()];
  });

  isProtected = computed(() => ['SYS_ADMIN', 'TENANT_ADMIN'].includes(this.role()?.code ?? ''));

  ngOnInit(): void {
    if (this.id) {
      this.svc.get(this.id).subscribe({
        next: r => {
          this.role.set(r);
          this.code = r.code;
          this.label = r.label;
          this.permissions.set([...r.permissions]);
        },
        error: e => this.error.set(e?.error?.message ?? 'Failed to load')
      });
    }
  }

  toggle(key: string, ev: Event): void {
    const checked = (ev.target as HTMLInputElement).checked;
    this.permissions.update(list => checked ? [...list, key] : list.filter(k => k !== key));
  }

  submit(ev: Event): void {
    ev.preventDefault();
    this.saving.set(true);
    this.error.set(null);
    const obs = this.isNew()
      ? this.svc.create({ code: this.code, label: this.label, permissions: this.permissions() })
      : this.svc.update(this.id!, { label: this.label, permissions: this.permissions() });
    obs.subscribe({
      next: () => { this.saving.set(false); this.router.navigate(['/admin/roles']); },
      error: e => { this.saving.set(false); this.error.set(e?.error?.message ?? 'Save failed'); }
    });
  }

  remove(): void {
    if (!this.id) return;
    if (!confirm('Delete this role?')) return;
    this.svc.delete(this.id).subscribe({
      next: () => this.router.navigate(['/admin/roles']),
      error: e => this.error.set(e?.error?.message ?? 'Delete failed')
    });
  }
}
