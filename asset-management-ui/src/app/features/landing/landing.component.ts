import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="min-h-screen bg-light_cyan-700 text-deep_twilight-200 font-sans">
      <header class="h-14 bg-deep_twilight-500 text-white flex items-center justify-between px-8">
        <div class="inline-flex items-center gap-2 font-bold">
          <span class="w-7 h-7 rounded bg-electric_blue-500 text-white inline-flex items-center justify-center font-extrabold">E</span>
          <span class="tracking-wide">EquiTrack</span>
        </div>
        <nav class="flex gap-6 items-center text-sm">
          <a href="#features" class="text-white/80 hover:text-white">Features</a>
          <a href="#how" class="text-white/80 hover:text-white">How it works</a>
          <a routerLink="/login" class="px-4 py-1.5 border border-white/30 rounded text-white hover:bg-white/10">Sign in</a>
        </nav>
      </header>

      <section class="relative overflow-hidden py-24 px-8 bg-gradient-to-b from-deep_twilight-200 via-deep_twilight-300 to-french_blue-500 text-white">
        <div class="max-w-5xl mx-auto relative z-10">
          <span class="inline-block text-xs tracking-widest uppercase text-turquoise_surf-500 font-bold mb-4">Multi-tenant asset platform</span>
          <h1 class="text-4xl md:text-6xl font-extrabold leading-tight max-w-3xl mb-5">
            Asset management built for hierarchical organizations.
          </h1>
          <p class="text-lg max-w-2xl text-white/85 mb-8">
            Track equipment, enforce hierarchical access, and audit every change across every tier
            of your organization — with the security and scale of a modern cloud control plane.
          </p>
          <div class="inline-flex gap-3 flex-wrap mb-10">
            <a routerLink="/login" class="btn btn-primary">Get started <i class="pi pi-arrow-right"></i></a>
            <a href="#features" class="btn btn-ghost">Explore features</a>
          </div>
          <div class="flex gap-6 flex-wrap text-white/70 text-sm">
            <span><i class="pi pi-shield text-turquoise_surf-500 mr-2"></i>Tenant-scoped RBAC</span>
            <span><i class="pi pi-bolt text-turquoise_surf-500 mr-2"></i>Real-time audit trail</span>
            <span><i class="pi pi-cloud text-turquoise_surf-500 mr-2"></i>Cloud-native</span>
          </div>
        </div>
      </section>

      <section class="py-20 px-8 bg-white" id="features">
        <div class="max-w-6xl mx-auto">
          <h2 class="text-3xl font-bold text-deep_twilight-500 mb-2">Designed for the platforms you trust</h2>
          <p class="text-deep_twilight-300 mb-10 max-w-xl">A modern operations console — applied to physical and digital asset tracking.</p>
          <div class="grid gap-4" style="grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));">
            @for (f of features; track f.title) {
              <article class="card hover:-translate-y-0.5 hover:shadow-md transition">
                <i class="pi {{ f.icon }} text-2xl text-electric_blue-500 w-10 h-10 rounded bg-light_cyan-700 inline-flex items-center justify-center mb-4"></i>
                <h3 class="font-semibold text-deep_twilight-500 mb-1">{{ f.title }}</h3>
                <p class="text-sm text-deep_twilight-300 m-0">{{ f.body }}</p>
              </article>
            }
          </div>
        </div>
      </section>

      <footer class="py-6 px-8 border-t border-pale_aqua-700 flex justify-between flex-wrap gap-2 text-deep_twilight-300 text-xs">
        <span>© EquiTrack · Sprint 1 · multi-tenant org hierarchy</span>
        <span>Built with Angular 21</span>
      </footer>
    </div>
  `
})
export class LandingComponent {
  features = [
    { icon: 'pi-sitemap', title: 'Hierarchical organizations', body: 'Model regions, branches and teams with arbitrary depth. Permissions inherit down the tree.' },
    { icon: 'pi-lock', title: 'Scoped RBAC', body: 'Roles bind to nodes in the org tree. A regional admin sees only their subtree.' },
    { icon: 'pi-history', title: 'Immutable audit', body: 'Every change captured with actor, tenant and node context — ready for compliance review.' },
    { icon: 'pi-bolt', title: 'Event-driven', body: 'Kafka-backed pipeline streams asset events to depreciation and reporting services.' },
    { icon: 'pi-box', title: 'Asset lifecycle', body: 'From provisioning through disposal, with depreciation curves and custodianship tracking.' },
    { icon: 'pi-chart-bar', title: 'Operational metrics', body: 'Dashboards over utilization, audit lag and outstanding actions across every node.' }
  ];
}
