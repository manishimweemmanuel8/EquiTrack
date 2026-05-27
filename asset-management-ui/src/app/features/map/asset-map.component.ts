import { AfterViewInit, Component, ElementRef, OnDestroy, ViewChild, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import * as L from 'leaflet';
import { OrgGeoFeature, OrgService } from '../../core/org.service';
import { AssetService } from '../../core/asset.service';

@Component({
  selector: 'app-asset-map',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="p-6 max-w-6xl mx-auto">
      <div class="flex items-center justify-between mb-4">
        <h1 class="text-2xl font-bold">Map</h1>
        <div class="flex gap-2 items-end">
          <div>
            <label class="block text-sm font-semibold mb-1">Root path (optional)</label>
            <input class="input" [(ngModel)]="root" placeholder="e.g. acme" />
          </div>
          <button type="button" class="btn btn-secondary" (click)="reload()">
            <i class="pi pi-refresh"></i><span>Reload</span>
          </button>
        </div>
      </div>
      <div #mapEl class="card !p-0" style="height: 600px; width: 100%;"></div>
      <div class="text-sm mt-3 text-deep_twilight-300">
        Click a boundary to list assets within. {{ selectedNode() ? 'Selected: ' + selectedNode() : '' }}
        @if (withinCount() !== null) { · {{ withinCount() }} assets inside }
      </div>
    </div>
  `
})
export class AssetMapComponent implements AfterViewInit, OnDestroy {
  @ViewChild('mapEl', { static: true }) mapEl!: ElementRef<HTMLDivElement>;
  private orgs = inject(OrgService);
  private assetSvc = inject(AssetService);

  root = '';
  selectedNode = signal<string | null>(null);
  withinCount = signal<number | null>(null);

  private map?: L.Map;
  private boundaryLayer?: L.GeoJSON;
  private assetLayer = L.layerGroup();

  ngAfterViewInit(): void {
    this.map = L.map(this.mapEl.nativeElement).setView([0, 0], 2);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '© OpenStreetMap contributors',
      maxZoom: 19
    }).addTo(this.map);
    this.assetLayer.addTo(this.map);
    this.reload();
  }

  ngOnDestroy(): void {
    this.map?.remove();
  }

  reload(): void {
    if (!this.map) return;
    this.orgs.geojson(this.root || undefined).subscribe(fc => {
      if (this.boundaryLayer) this.map!.removeLayer(this.boundaryLayer);
      this.boundaryLayer = L.geoJSON(fc as any, {
        style: () => ({ color: '#2563eb', weight: 2, fillOpacity: 0.1 }),
        onEachFeature: (feature, layer) => {
          const f = feature as unknown as OrgGeoFeature;
          layer.bindTooltip(f.properties.name);
          layer.on('click', () => this.onBoundaryClick(f));
        }
      }).addTo(this.map!);
      const bounds = this.boundaryLayer.getBounds();
      if (bounds.isValid()) this.map!.fitBounds(bounds, { padding: [20, 20] });
    });
  }

  private onBoundaryClick(f: OrgGeoFeature): void {
    this.selectedNode.set(`${f.properties.code} (${f.properties.name})`);
    this.assetLayer.clearLayers();
    this.assetSvc.findWithinBoundary(f.properties.id).subscribe(assets => {
      this.withinCount.set(assets.length);
      for (const a of assets) {
        const pt = (a as any).locationPoint as { coordinates?: [number, number] } | undefined;
        if (pt?.coordinates) {
          const [lng, lat] = pt.coordinates;
          L.marker([lat, lng]).bindPopup(`<code>${a.id}</code>`).addTo(this.assetLayer);
        }
      }
    });
  }
}
