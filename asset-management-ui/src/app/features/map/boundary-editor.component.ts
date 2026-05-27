import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { AfterViewInit, Component, ElementRef, OnDestroy, ViewChild, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import * as L from 'leaflet';
import 'leaflet-draw';

/**
 * Drop-in editor for an org-node boundary. Initializes Leaflet with the
 * Leaflet.draw control, loads the current GeoJSON polygon if any, and PUTs
 * the edited geometry back to org-service. Requires `leaflet-draw` package +
 * `leaflet-draw/dist/leaflet.draw.css` imported in styles.css.
 */
@Component({
  selector: 'app-boundary-editor',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="p-4 max-w-5xl mx-auto">
      <h1 class="text-2xl font-semibold mb-2">Edit boundary</h1>
      <p class="text-sm text-gray-600 mb-3">Draw or edit the polygon, then click save.</p>
      <div #map class="h-[600px] w-full border rounded"></div>
      <div class="mt-3 flex gap-2">
        <button class="px-3 py-1 bg-blue-600 text-white rounded"
                (click)="save()" [disabled]="saving()">
          {{ saving() ? 'Saving…' : 'Save boundary' }}
        </button>
        @if (status()) {
          <span class="text-sm text-gray-700 self-center">{{ status() }}</span>
        }
      </div>
    </div>
  `
})
export class BoundaryEditorComponent implements AfterViewInit, OnDestroy {
  private http = inject(HttpClient);
  private route = inject(ActivatedRoute);

  @ViewChild('map', { static: true }) mapEl!: ElementRef<HTMLDivElement>;

  saving = signal(false);
  status = signal<string | null>(null);

  private map?: L.Map;
  private drawn?: L.FeatureGroup;
  private nodeId!: string;

  ngAfterViewInit() {
    this.nodeId = this.route.snapshot.paramMap.get('id') ?? '';
    this.map = L.map(this.mapEl.nativeElement).setView([-1.95, 30.06], 8);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '© OpenStreetMap'
    }).addTo(this.map);

    this.drawn = new L.FeatureGroup();
    this.map.addLayer(this.drawn);

    const draw = new (L as any).Control.Draw({
      edit: { featureGroup: this.drawn },
      draw: { polygon: true, polyline: false, rectangle: false, circle: false, marker: false, circlemarker: false }
    });
    this.map.addControl(draw);

    this.map.on((L as any).Draw.Event.CREATED, (e: any) => {
      this.drawn!.clearLayers();
      this.drawn!.addLayer(e.layer);
    });

    this.http.get<GeoJSON.Feature | null>(`/api/org/org-nodes/${this.nodeId}/boundary`).subscribe(feature => {
      if (feature?.geometry) {
        const layer = L.geoJSON(feature).getLayers()[0];
        if (layer) this.drawn!.addLayer(layer);
      }
    });
  }

  save() {
    if (!this.drawn || this.drawn.getLayers().length === 0) {
      this.status.set('Draw a polygon first.');
      return;
    }
    const geo = (this.drawn.getLayers()[0] as L.Polygon).toGeoJSON();
    this.saving.set(true);
    this.http.put(`/api/org/org-nodes/${this.nodeId}/boundary`, geo).subscribe({
      next: () => { this.saving.set(false); this.status.set('Saved.'); },
      error: e => { this.saving.set(false); this.status.set(`Failed: ${e?.error?.message ?? e.message}`); }
    });
  }

  ngOnDestroy() {
    this.map?.remove();
  }
}
