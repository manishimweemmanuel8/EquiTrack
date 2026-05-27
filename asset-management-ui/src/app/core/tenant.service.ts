import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Tenant {
  id: string;
  code: string;
  displayName: string;
  status: string;
}

export interface TierSpec {
  depth: number;
  code: string;
  label: string;
  allowSkip: boolean;
}

export interface RootNodeSpec {
  tierCode: string;
  code: string;
  name: string;
}

export interface OnboardTenantRequest {
  code: string;
  displayName: string;
  tiers: TierSpec[];
  rootNode: RootNodeSpec;
}

export interface OnboardTenantResponse {
  tenantId: string;
  tenantCode: string;
  rootNodeId: string;
  rootNodePath: string;
  tierIds: string[];
}

export interface BootstrapAdminRequest {
  tenantId: string;
  rootNodePath: string;
  adminEmail: string;
  adminPassword: string;
  adminDisplayName: string;
}

export interface BootstrapAdminResponse {
  tenantId: string;
  adminUserId: string;
  tenantAdminRoleId: string;
  adminEmail: string;
}

@Injectable({ providedIn: 'root' })
export class TenantService {
  private http = inject(HttpClient);

  list(): Observable<Tenant[]> {
    return this.http.get<Tenant[]>('/api/org/tenants');
  }

  onboard(req: OnboardTenantRequest): Observable<OnboardTenantResponse> {
    return this.http.post<OnboardTenantResponse>('/api/org/tenants/onboard', req);
  }

  deactivate(id: string): Observable<Tenant> {
    return this.http.patch<Tenant>(`/api/org/tenants/${id}/deactivate`, {});
  }

  activate(id: string): Observable<Tenant> {
    return this.http.patch<Tenant>(`/api/org/tenants/${id}/activate`, {});
  }

  bootstrapAdmin(req: BootstrapAdminRequest): Observable<BootstrapAdminResponse> {
    return this.http.post<BootstrapAdminResponse>('/api/auth/admin/tenants/bootstrap', req);
  }
}
