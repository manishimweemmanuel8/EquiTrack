import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  template: `
    <div class="text-center py-12 px-4 text-deep_twilight-300">
      @if (icon) { <i class="pi {{ icon }} text-3xl text-electric_blue-500 mb-3 block" aria-hidden="true"></i> }
      <h3 class="text-deep_twilight-500 font-semibold mb-1">{{ title }}</h3>
      @if (body) { <p class="m-0 mb-4 text-sm">{{ body }}</p> }
      <div class="inline-flex gap-2"><ng-content /></div>
    </div>
  `
})
export class EmptyStateComponent {
  @Input() title = '';
  @Input() body?: string;
  @Input() icon?: string;
}
