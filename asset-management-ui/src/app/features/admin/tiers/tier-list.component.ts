import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../../core/auth.service';
import { OrgService, OrgTier } from '../../../core/org.service';

const KINDS: OrgTier['kind'][] = ['GENERIC', 'DEPARTMENT', 'LOCATION', 'BRANCH'];

@Component({
  selector: 'app-tier-list',
  standalone: true,
  imports: [FormsModule],
  template: `
    <section class="grid gap-4">
      <header>
        <h1 class="text-2xl font-bold text-deep_twilight-500">Org tiers</h1>
        <p class="text-deep_twilight-300 text-sm">The named levels of your organization hierarchy.</p>
      </header>

      @if (error()) {
        <div class="border border-red-300 text-red-700 text-sm rounded px-3 py-2">{{ error() }}</div>
      }

      <div class="card overflow-auto">
        <table class="w-full text-sm">
          <thead class="text-left text-deep_twilight-300 border-b">
            <tr>
              <th class="py-2 w-12">Depth</th>
              <th>Code</th>
              <th>Label</th>
              <th>Kind</th>
              <th>Allow skip</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (t of tiers(); track t.id) {
              <tr class="border-b last:border-0">
                <td class="py-2 font-mono">{{ t.depth }}</td>
                <td class="font-mono text-xs">{{ t.code }}</td>
                <td><input [(ngModel)]="t.label" class="w-full bg-transparent border-b border-transparent focus:border-electric_blue-500"/></td>
                <td>
                  <select [(ngModel)]="t.kind">
                    @for (k of kinds; track k) { <option [value]="k">{{ k }}</option> }
                  </select>
                </td>
                <td><input type="checkbox" [(ngModel)]="t.allowSkip"/></td>
                <td class="text-right whitespace-nowrap">
                  <button class="btn btn-secondary" (click)="save(t)" [disabled]="saving() === t.id">Save</button>
                  <button class="text-red-700 ml-2" (click)="remove(t)">Delete</button>
                </td>
              </tr>
            } @empty {
              <tr><td colspan="6" class="py-4 text-center text-deep_twilight-300">No tiers configured.</td></tr>
            }
          </tbody>
        </table>
      </div>

      <form (submit)="add($event)" class="card grid sm:grid-cols-5 gap-2 items-end">
        <label class="field">
          <span>Depth (1–12)</span>
          <input type="number" min="1" max="12" [(ngModel)]="newDepth" name="depth" required />
        </label>
        <label class="field">
          <span>Code</span>
          <input [(ngModel)]="newCode" name="code" required maxlength="64" />
        </label>
        <label class="field">
          <span>Label</span>
          <input [(ngModel)]="newLabel" name="label" required maxlength="255" />
        </label>
        <label class="field">
          <span>Kind</span>
          <select [(ngModel)]="newKind" name="kind">
            @for (k of kinds; track k) { <option [value]="k">{{ k }}</option> }
          </select>
        </label>
        <button type="submit" class="btn btn-primary" [disabled]="adding()">Add tier</button>
      </form>
    </section>
  `
})
export class TierListComponent implements OnInit {
  private org = inject(OrgService);
  private auth = inject(AuthService);

  kinds = KINDS;
  tiers = signal<OrgTier[]>([]);
  error = signal<string | null>(null);
  saving = signal<string | null>(null);
  adding = signal(false);

  newDepth = 1;
  newCode = '';
  newLabel = '';
  newKind: OrgTier['kind'] = 'GENERIC';

  ngOnInit(): void { this.reload(); }

  private tenantId(): string {
    return this.auth.currentUser()?.tenantId ?? '';
  }

  reload(): void {
    const t = this.tenantId();
    if (!t) return;
    this.org.listTiers(t).subscribe({
      next: r => this.tiers.set(r),
      error: e => this.error.set(e?.error?.message ?? 'Failed to load')
    });
  }

  save(t: OrgTier): void {
    this.saving.set(t.id);
    this.org.updateTier(this.tenantId(), t.id, { label: t.label, allowSkip: t.allowSkip, kind: t.kind }).subscribe({
      next: () => { this.saving.set(null); this.reload(); },
      error: e => { this.saving.set(null); this.error.set(e?.error?.message ?? 'Save failed'); }
    });
  }

  remove(t: OrgTier): void {
    if (!confirm(`Delete tier ${t.code}?`)) return;
    this.org.deleteTier(this.tenantId(), t.id).subscribe({
      next: () => this.reload(),
      error: e => this.error.set(e?.error?.message ?? 'Delete failed (likely still in use)')
    });
  }

  add(ev: Event): void {
    ev.preventDefault();
    this.adding.set(true);
    this.error.set(null);
    this.org.createTier(this.tenantId(), {
      depth: Number(this.newDepth), code: this.newCode, label: this.newLabel,
      allowSkip: false, kind: this.newKind
    }).subscribe({
      next: () => {
        this.adding.set(false);
        this.newCode = ''; this.newLabel = '';
        this.reload();
      },
      error: e => { this.adding.set(false); this.error.set(e?.error?.message ?? 'Failed'); }
    });
  }
}
