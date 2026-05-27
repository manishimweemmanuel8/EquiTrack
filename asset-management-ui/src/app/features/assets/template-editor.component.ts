import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AssetService, AssetTemplate } from '../../core/asset.service';

@Component({
  selector: 'app-template-editor',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="p-6 max-w-5xl mx-auto">
      <h1 class="text-2xl font-bold mb-4">Asset templates</h1>
      <p class="text-sm text-deep_twilight-300 mb-6">
        Publish a versioned JSON Schema (Draft 2020-12). Each publish bumps the version;
        previously registered assets stay pinned to the version they were created against.
      </p>

      <div class="card mb-6">
        <label class="block text-sm font-semibold mb-1">Template code</label>
        <input type="text" class="input mb-3" [(ngModel)]="code" placeholder="vehicle" />

        <label class="block text-sm font-semibold mb-1">JSON Schema</label>
        <textarea class="input font-mono text-xs h-72" [(ngModel)]="schemaText"></textarea>

        @if (error()) {
          <div class="mt-3 px-3 py-2 rounded bg-red-50 border border-red-200 text-red-700 text-sm">{{ error() }}</div>
        }
        @if (success()) {
          <div class="mt-3 px-3 py-2 rounded bg-green-50 border border-green-200 text-green-700 text-sm">{{ success() }}</div>
        }

        <button type="button" class="btn btn-primary mt-4"
                [disabled]="busy()"
                (click)="publish()">
          <i class="pi pi-cloud-upload"></i><span>Publish</span>
        </button>
      </div>

      <h2 class="text-lg font-semibold mb-2">Published versions</h2>
      @if (templates().length === 0) {
        <div class="text-sm text-deep_twilight-300">No templates yet.</div>
      } @else {
        <table class="w-full text-sm card !p-0 overflow-hidden">
          <thead class="bg-light_cyan-800 text-left">
            <tr><th class="px-4 py-2">Code</th><th class="px-4 py-2">Version</th><th class="px-4 py-2">Published</th></tr>
          </thead>
          <tbody>
            @for (t of templates(); track t.id) {
              <tr class="border-t border-pale_aqua-700">
                <td class="px-4 py-2 font-semibold">{{ t.code }}</td>
                <td class="px-4 py-2">v{{ t.version }}</td>
                <td class="px-4 py-2">{{ t.publishedAt }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `
})
export class TemplateEditorComponent implements OnInit {
  private svc = inject(AssetService);
  code = '';
  schemaText = `{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "required": ["plate", "vin"],
  "properties": {
    "plate":      { "type": "string", "title": "Plate" },
    "vin":        { "type": "string", "title": "VIN" },
    "odometerKm": { "type": "number", "title": "Odometer (km)" }
  },
  "additionalProperties": false
}`;
  templates = signal<AssetTemplate[]>([]);
  error = signal<string | null>(null);
  success = signal<string | null>(null);
  busy = signal(false);

  ngOnInit(): void { this.reload(); }

  reload(): void {
    this.svc.listTemplates().subscribe({ next: ts => this.templates.set(ts) });
  }

  publish(): void {
    this.error.set(null);
    this.success.set(null);
    if (!this.code.trim()) { this.error.set('Code is required'); return; }
    let parsed: Record<string, unknown>;
    try { parsed = JSON.parse(this.schemaText); }
    catch (e) { this.error.set('Invalid JSON: ' + (e as Error).message); return; }
    this.busy.set(true);
    this.svc.publishTemplate({ code: this.code.trim(), jsonSchema: parsed }).subscribe({
      next: t => {
        this.success.set(`Published ${t.code} v${t.version}`);
        this.busy.set(false);
        this.reload();
      },
      error: err => {
        this.error.set(err?.error?.message ?? 'Publish failed');
        this.busy.set(false);
      }
    });
  }
}
