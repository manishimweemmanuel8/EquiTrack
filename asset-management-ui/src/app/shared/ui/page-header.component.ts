import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-page-header',
  standalone: true,
  template: `
    <header class="flex items-start justify-between gap-4 mb-6 pb-4 border-b border-pale_aqua-700">
      <div>
        <h1 class="text-xl font-bold text-deep_twilight-500">{{ title }}</h1>
        @if (subtitle) { <p class="mt-1 text-sm text-deep_twilight-300">{{ subtitle }}</p> }
      </div>
      <div class="flex gap-2 flex-shrink-0"><ng-content /></div>
    </header>
  `
})
export class PageHeaderComponent {
  @Input() title = '';
  @Input() subtitle?: string;
}
