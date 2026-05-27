import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AssetService, AssetTemplate } from '../../core/asset.service';
import { PhotoUploadService } from '../../core/photo-upload.service';

interface FieldSpec {
  name: string;
  title: string;
  type: 'string' | 'number' | 'boolean' | 'enum';
  required: boolean;
  enumValues?: string[];
}

@Component({
  selector: 'app-asset-register',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="p-6 max-w-3xl mx-auto">
      <h1 class="text-2xl font-bold mb-4">Register asset</h1>

      <div class="card mb-6 space-y-3">
        <div>
          <label class="block text-sm font-semibold mb-1">Org node ID</label>
          <input class="input" [(ngModel)]="orgNodeId" placeholder="UUID of target org_node" />
        </div>
        <div>
          <label class="block text-sm font-semibold mb-1">Template code</label>
          <div class="flex gap-2">
            <input class="input flex-1" [(ngModel)]="templateCode" placeholder="vehicle" />
            <button type="button" class="btn btn-secondary" (click)="loadTemplate()">Load</button>
          </div>
        </div>
      </div>

      @if (template()) {
        <div class="card">
          <h2 class="text-lg font-semibold mb-3">{{ template()!.code }} v{{ template()!.version }}</h2>

          @for (f of fields(); track f.name) {
            <div class="mb-3">
              <label class="block text-sm font-semibold mb-1">
                {{ f.title }} @if (f.required) { <span class="text-red-600">*</span> }
              </label>

              @if (f.type === 'enum') {
                <select class="input" [(ngModel)]="values[f.name]">
                  <option [ngValue]="undefined">—</option>
                  @for (v of f.enumValues!; track v) { <option [ngValue]="v">{{ v }}</option> }
                </select>
              } @else if (f.type === 'boolean') {
                <input type="checkbox" [(ngModel)]="values[f.name]" />
              } @else if (f.type === 'number') {
                <input type="number" class="input" [(ngModel)]="values[f.name]" />
              } @else {
                <input type="text" class="input" [(ngModel)]="values[f.name]" />
              }

              @if (fieldErrors()[f.name]) {
                <div class="text-xs text-red-600 mt-1">{{ fieldErrors()[f.name] }}</div>
              }
            </div>
          }

          <div class="mb-3">
            <label class="block text-sm font-semibold mb-1">
              Pictures <span class="text-red-600">*</span>
              <span class="text-xs text-deep_twilight-300 font-normal">(at least one, image/* up to 10MB each)</span>
            </label>
            <input type="file" multiple accept="image/*" (change)="onFiles($event)" />
            @if (pictures().length > 0) {
              <div class="flex flex-wrap gap-2 mt-2">
                @for (p of pictureUrls(); track p.name) {
                  <img [src]="p.url" [alt]="p.name" class="h-20 w-20 object-cover rounded border" />
                }
              </div>
            }
          </div>

          @if (error()) {
            <div class="mt-3 px-3 py-2 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{{ error() }}</div>
          }

          <button type="button" class="btn btn-primary mt-2" [disabled]="busy() || pictures().length === 0" (click)="submit()">
            <i class="pi pi-check"></i><span>Register</span>
          </button>
        </div>
      }
    </div>
  `
})
export class AssetRegisterComponent implements OnInit {
  private svc = inject(AssetService);
  private uploader = inject(PhotoUploadService);
  private router = inject(Router);

  orgNodeId = '';
  templateCode = '';
  template = signal<AssetTemplate | null>(null);
  fields = signal<FieldSpec[]>([]);
  values: Record<string, unknown> = {};
  error = signal<string | null>(null);
  fieldErrors = signal<Record<string, string>>({});
  busy = signal(false);
  pictures = signal<File[]>([]);
  pictureUrls = signal<{ name: string; url: string }[]>([]);

  ngOnInit(): void {}

  onFiles(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const files = input.files ? Array.from(input.files) : [];
    this.pictures.set(files);
    this.pictureUrls.set(files.map(f => ({ name: f.name, url: URL.createObjectURL(f) })));
  }

  loadTemplate(): void {
    this.error.set(null);
    if (!this.templateCode.trim()) return;
    this.svc.latestTemplate(this.templateCode.trim()).subscribe({
      next: t => {
        this.template.set(t);
        this.fields.set(this.buildFields(t.jsonSchema));
        this.values = {};
        this.fieldErrors.set({});
      },
      error: err => this.error.set(err?.error?.message ?? 'Failed to load template')
    });
  }

  private buildFields(schema: any): FieldSpec[] {
    const required: string[] = schema?.required ?? [];
    const props = schema?.properties ?? {};
    return Object.keys(props).map(name => {
      const p = props[name] ?? {};
      let type: FieldSpec['type'] = 'string';
      let enumValues: string[] | undefined;
      if (Array.isArray(p.enum)) { type = 'enum'; enumValues = p.enum; }
      else if (p.type === 'number' || p.type === 'integer') type = 'number';
      else if (p.type === 'boolean') type = 'boolean';
      return { name, title: p.title ?? name, type, required: required.includes(name), enumValues };
    });
  }

  submit(): void {
    const t = this.template();
    if (!t) return;
    this.error.set(null);
    this.fieldErrors.set({});
    const attributes: Record<string, unknown> = {};
    for (const f of this.fields()) {
      const v = this.values[f.name];
      if (v !== undefined && v !== null && v !== '') attributes[f.name] = v;
    }
    if (this.pictures().length === 0) {
      this.error.set('At least one picture is required');
      return;
    }
    this.busy.set(true);
    this.uploader.uploadMany('asset-pictures', this.pictures()).subscribe({
      next: keys => this.svc.createAssetWithKeys({
        orgNodeId: this.orgNodeId.trim(),
        templateCode: t.code,
        attributes
      }, keys).subscribe({
        next: a => {
          this.busy.set(false);
          this.router.navigate(['/assets'], { queryParams: { orgNodeId: a.orgNodeId } });
        },
        error: err => this.handleError(err)
      }),
      error: err => {
        this.busy.set(false);
        this.error.set(err?.message ?? 'Photo upload failed');
      }
    });
  }

  private handleError(err: any): void {
    this.busy.set(false);
    if (err?.status === 422 && Array.isArray(err.error?.violations)) {
      const map: Record<string, string> = {};
      for (const v of err.error.violations as string[]) {
        const m = v.match(/\$\.(\w+)/);
        if (m) map[m[1]] = v; else map['__'] = (map['__'] ?? '') + ' ' + v;
      }
      this.fieldErrors.set(map);
      this.error.set('Validation failed');
    } else {
      this.error.set(err?.error?.message ?? 'Registration failed');
    }
  }
}
