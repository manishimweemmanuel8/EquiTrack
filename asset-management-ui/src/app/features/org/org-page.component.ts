import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TreeModule } from 'primeng/tree';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { DialogModule } from 'primeng/dialog';
import { TagModule } from 'primeng/tag';
import { TreeNode as PTreeNode } from 'primeng/api';
import { CreateNodeRequest, OrgNode, OrgService, OrgTier } from '../../core/org.service';
import { CreateUserRequest, UserResponse, UserService } from '../../core/user.service';
import { AuthService } from '../../core/auth.service';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';

interface OrgTreeData { node: OrgNode; }

@Component({
  selector: 'app-org-page',
  standalone: true,
  imports: [
    FormsModule, RouterLink, TreeModule, ButtonModule, InputTextModule,
    DialogModule, TagModule, PageHeaderComponent, EmptyStateComponent
  ],
  template: `
    <div class="p-6 max-w-7xl mx-auto">
      <app-page-header
        title="Organization"
        subtitle="Browse the org hierarchy and provision users into specific nodes.">
        <input pInputText [(ngModel)]="root" (change)="reload()"
               placeholder="root" class="!w-36" />
        <button pButton type="button" icon="pi pi-refresh" label="Reload"
                severity="secondary" (click)="reload()"></button>
        @if (canManage()) {
          <button pButton type="button" icon="pi pi-plus" label="Add root"
                  severity="secondary" (click)="openCreate(true)"></button>
        }
        <button pButton type="button" icon="pi pi-user-plus" label="Create user"
                [disabled]="!selected()" (click)="openProvision()"></button>
      </app-page-header>

      @if (error()) {
        <div class="mb-4 px-3 py-2 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{{ error() }}</div>
      }

      <div class="grid gap-4 grid-cols-1 lg:grid-cols-[360px_1fr] items-start">
        <div class="card !p-0">
          <div class="flex justify-between items-center gap-3 px-4 py-3 border-b border-pale_aqua-700">
            <h2 class="font-semibold text-deep_twilight-500 text-sm">Org tree</h2>
            <span class="text-deep_twilight-300 text-xs">Root: <code>{{ root }}</code></span>
          </div>
          @if (loading()) {
            <div class="p-4 text-deep_twilight-300"><i class="pi pi-spin pi-spinner mr-2"></i>Loading…</div>
          } @else if (treeNodes().length === 0) {
            <app-empty-state icon="pi-sitemap"
              title="No nodes under this root"
              body="Try changing the subtree root above." />
          } @else {
            <p-tree
              class="block p-2"
              [value]="treeNodes()"
              selectionMode="single"
              [(selection)]="selectedTree"
              (onNodeSelect)="onNodeSelect($event)" />
          }
        </div>

        <div class="flex flex-col gap-4">
          @if (!selected()) {
            <div class="card">
              <app-empty-state icon="pi-arrow-left"
                title="Select a node"
                body="Pick a node in the tree to view details and provision users." />
            </div>
          } @else {
            <div class="card">
              <div class="flex justify-between items-center gap-3 mb-4">
                <div>
                  <h2 class="font-semibold text-deep_twilight-500">{{ selected()!.name }}</h2>
                  <span class="text-deep_twilight-300 text-xs">{{ selected()!.path }}</span>
                </div>
                <p-tag severity="info" [value]="selected()!.code" />
              </div>
              <dl class="grid gap-3 m-0 mb-4" style="grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));">
                <div><dt class="text-[11px] uppercase tracking-wider text-deep_twilight-300 mb-0.5">Code</dt><dd class="m-0 text-sm"><code>{{ selected()!.code }}</code></dd></div>
                <div><dt class="text-[11px] uppercase tracking-wider text-deep_twilight-300 mb-0.5">ID</dt><dd class="m-0 text-sm"><code class="block truncate">{{ selected()!.id }}</code></dd></div>
                <div><dt class="text-[11px] uppercase tracking-wider text-deep_twilight-300 mb-0.5">Parent</dt><dd class="m-0 text-sm"><code class="block truncate">{{ selected()!.parentId || '—' }}</code></dd></div>
              </dl>
              <div class="flex flex-wrap gap-2">
                @if (canManage()) {
                  <button pButton type="button" icon="pi pi-plus" label="Add child"
                          severity="secondary" (click)="openCreate(false)"></button>
                  <button pButton type="button" icon="pi pi-arrows-alt" label="Move"
                          severity="secondary" (click)="openMove()"></button>
                }
                <a pButton [routerLink]="['/org/nodes', selected()!.id]"
                   icon="pi pi-external-link" label="Open details"></a>
              </div>
            </div>

            <div class="card !p-0">
              <div class="flex justify-between items-center gap-3 px-4 py-3 border-b border-pale_aqua-700">
                <h2 class="font-semibold text-deep_twilight-500 text-sm">Provisioned users</h2>
                <span class="text-deep_twilight-300 text-xs">{{ provisioned().length }} this session</span>
              </div>
              @if (provisioned().length === 0) {
                <app-empty-state icon="pi-users"
                  title="No users provisioned yet"
                  body="Use the Create user action to provision a user under this node." />
              } @else {
                <table class="w-full text-sm">
                  <thead class="bg-light_cyan-800 text-deep_twilight-300 text-left">
                    <tr><th class="px-4 py-2">Email</th><th class="px-4 py-2">Display name</th><th class="px-4 py-2">ID</th></tr>
                  </thead>
                  <tbody>
                    @for (u of provisioned(); track u.id) {
                      <tr class="border-t border-pale_aqua-700">
                        <td class="px-4 py-2">{{ u.email }}</td>
                        <td class="px-4 py-2">{{ u.displayName }}</td>
                        <td class="px-4 py-2"><code class="truncate inline-block max-w-[180px] align-bottom">{{ u.id }}</code></td>
                      </tr>
                    }
                  </tbody>
                </table>
              }
            </div>
          }
        </div>
      </div>
    </div>

    <p-dialog header="Provision user" [(visible)]="provisionOpen" [modal]="true"
              [style]="{ width: '440px' }" [draggable]="false" [resizable]="false">
      @if (selected()) {
        <p class="text-deep_twilight-300 text-sm mb-3">Under node <strong>{{ selected()!.name }}</strong> ({{ selected()!.path }})</p>
      }
      <form (submit)="addUser($event)" class="grid gap-3">
        <label class="field">
          <span>Email</span>
          <input [(ngModel)]="newEmail" name="email" type="email" required />
        </label>
        <label class="field">
          <span>Display name</span>
          <input [(ngModel)]="newName" name="name" required />
        </label>
        <label class="field">
          <span>Temporary password</span>
          <input [(ngModel)]="newPassword" name="password" type="password" minlength="8" required />
        </label>
        <div class="flex gap-2 justify-end mt-2">
          <button type="button" class="btn btn-secondary" (click)="provisionOpen = false">Cancel</button>
          <button type="submit" class="btn btn-primary">Provision</button>
        </div>
      </form>
    </p-dialog>

    <p-dialog [header]="createAsRoot ? 'Add root node' : 'Add child node'"
              [(visible)]="createOpen" [modal]="true"
              [style]="{ width: '460px' }" [draggable]="false" [resizable]="false">
      @if (!createAsRoot && selected()) {
        <p class="text-deep_twilight-300 text-sm mb-3">Parent <strong>{{ selected()!.name }}</strong> ({{ selected()!.path }})</p>
      }
      <form (submit)="createNode($event)" class="grid gap-3">
        <label class="field">
          <span>Code</span>
          <input [(ngModel)]="newCode" name="code" required maxlength="64" pattern="[a-zA-Z0-9_]+" />
        </label>
        <label class="field">
          <span>Name</span>
          <input [(ngModel)]="newNodeName" name="nname" required maxlength="255" />
        </label>
        <label class="field">
          <span>Tier</span>
          <select [(ngModel)]="newTierId" name="tier" required>
            <option value="">Select…</option>
            @for (t of tiers(); track t.id) {
              <option [value]="t.id">{{ t.label }} (depth {{ t.depth }})</option>
            }
          </select>
        </label>
        <div class="flex gap-2 justify-end mt-2">
          <button type="button" class="btn btn-secondary" (click)="createOpen = false">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="creating()">Create</button>
        </div>
      </form>
    </p-dialog>

    <p-dialog header="Move node" [(visible)]="moveOpen" [modal]="true"
              [style]="{ width: '460px' }" [draggable]="false" [resizable]="false">
      @if (selected()) {
        <p class="text-deep_twilight-300 text-sm mb-3">Move <strong>{{ selected()!.name }}</strong> under:</p>
      }
      <p-tree
        class="block max-h-72 overflow-auto"
        [value]="moveCandidates()"
        selectionMode="single"
        [(selection)]="moveTarget" />
      <div class="flex gap-2 justify-end mt-3">
        <button type="button" class="btn btn-secondary" (click)="moveOpen = false">Cancel</button>
        <button type="button" class="btn btn-primary" [disabled]="!moveTarget || moving()" (click)="moveNode()">Move</button>
      </div>
    </p-dialog>
  `
})
export class OrgPageComponent implements OnInit {
  private org = inject(OrgService);
  private users = inject(UserService);
  private auth = inject(AuthService);

  root = 'root';
  loading = signal(false);
  error = signal<string | null>(null);
  forest = signal<OrgNode[]>([]);
  selected = signal<OrgNode | null>(null);
  provisioned = signal<UserResponse[]>([]);
  tiers = signal<OrgTier[]>([]);
  selectedTree: PTreeNode | null = null;

  canManage = computed(() => this.auth.hasPermission('org:write'));

  provisionOpen = false;
  newEmail = '';
  newName = '';
  newPassword = '';

  createOpen = false;
  createAsRoot = false;
  creating = signal(false);
  newCode = '';
  newNodeName = '';
  newTierId = '';

  moveOpen = false;
  moving = signal(false);
  moveTarget: PTreeNode<OrgTreeData> | null = null;

  treeNodes = computed<PTreeNode<OrgTreeData>[]>(() => this.toTree(this.forest()));

  moveCandidates = computed<PTreeNode<OrgTreeData>[]>(() => {
    const sel = this.selected();
    if (!sel) return this.treeNodes();
    const prefix = sel.path;
    const allowed = this.forest().filter(n =>
      n.id !== sel.id && !n.path.startsWith(prefix + '.'));
    return this.toTree(allowed);
  });

  ngOnInit(): void {
    const t = this.auth.currentUser()?.scopeRoots?.[0];
    if (t && t !== 'root') this.root = t;
    this.reload();
    this.loadTiers();
  }

  reload(): void {
    this.loading.set(true);
    this.error.set(null);
    this.selected.set(null);
    this.selectedTree = null;
    this.org.list(this.root).subscribe({
      next: nodes => {
        this.forest.set(nodes);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message ?? 'Failed to load tree');
        this.loading.set(false);
      }
    });
  }

  private loadTiers(): void {
    const tenantId = this.auth.currentUser()?.tenantId;
    if (!tenantId) return;
    this.org.listTiers(tenantId).subscribe({
      next: ts => this.tiers.set(ts.sort((a, b) => a.depth - b.depth)),
      error: () => {}
    });
  }

  onNodeSelect(event: { node: PTreeNode<OrgTreeData> }): void {
    const data = event.node.data?.node;
    if (data) this.selected.set(data);
  }

  openProvision(): void {
    if (!this.selected()) return;
    this.newEmail = this.newName = this.newPassword = '';
    this.provisionOpen = true;
  }

  openCreate(asRoot: boolean): void {
    this.createAsRoot = asRoot;
    this.newCode = '';
    this.newNodeName = '';
    this.newTierId = this.tiers()[0]?.id ?? '';
    this.createOpen = true;
  }

  createNode(ev: Event): void {
    ev.preventDefault();
    const parent = this.createAsRoot ? null : this.selected();
    if (!this.createAsRoot && !parent) return;
    const req: CreateNodeRequest = {
      parentId: parent ? parent.id : null,
      tierId: this.newTierId,
      code: this.newCode,
      name: this.newNodeName
    };
    this.creating.set(true);
    this.org.create(req).subscribe({
      next: () => {
        this.creating.set(false);
        this.createOpen = false;
        this.reload();
      },
      error: err => {
        this.creating.set(false);
        this.error.set(err?.error?.message ?? 'Failed to create node');
      }
    });
  }

  openMove(): void {
    if (!this.selected()) return;
    this.moveTarget = null;
    this.moveOpen = true;
  }

  moveNode(): void {
    const sel = this.selected();
    const target = this.moveTarget?.data?.node;
    if (!sel || !target) return;
    this.moving.set(true);
    this.org.move(sel.id, target.id).subscribe({
      next: () => {
        this.moving.set(false);
        this.moveOpen = false;
        this.reload();
      },
      error: err => {
        this.moving.set(false);
        this.error.set(err?.error?.message ?? 'Failed to move node');
      }
    });
  }

  addUser(ev: Event): void {
    ev.preventDefault();
    const node = this.selected();
    if (!node) return;
    const req: CreateUserRequest = {
      email: this.newEmail,
      password: this.newPassword,
      displayName: this.newName,
      tenantId: this.tenantIdFromToken()
    };
    this.users.create(req).subscribe({
      next: u => {
        this.provisioned.update(list => [...list, u]);
        this.provisionOpen = false;
      },
      error: err => this.error.set(err?.error?.message ?? 'Failed to provision user')
    });
  }

  private tenantIdFromToken(): string {
    const token = this.auth.accessToken();
    if (!token) return '';
    const parts = token.split('.');
    if (parts.length < 2) return '';
    try {
      const payload = JSON.parse(atob(parts[1]));
      return payload.tenant_id ?? '';
    } catch {
      return '';
    }
  }

  private toTree(nodes: OrgNode[]): PTreeNode<OrgTreeData>[] {
    const byId = new Map<string, PTreeNode<OrgTreeData>>();
    for (const n of nodes) {
      byId.set(n.id, {
        key: n.id,
        label: `${n.code} — ${n.name}`,
        icon: 'pi pi-folder',
        data: { node: n },
        children: []
      });
    }
    const roots: PTreeNode<OrgTreeData>[] = [];
    for (const n of nodes) {
      const tn = byId.get(n.id)!;
      if (n.parentId && byId.has(n.parentId)) {
        byId.get(n.parentId)!.children!.push(tn);
      } else {
        tn.expanded = true;
        roots.push(tn);
      }
    }
    return roots;
  }
}
