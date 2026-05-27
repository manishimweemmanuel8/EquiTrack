import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface RoleResponse {
  id: string;
  tenantId: string;
  code: string;
  label: string;
  permissions: string[];
  grantCount: number;
}

export interface CreateRoleRequest {
  code: string;
  label: string;
  permissions: string[];
}

export interface UpdateRoleRequest {
  label: string;
  permissions: string[];
}

@Injectable({ providedIn: 'root' })
export class RoleService {
  private http = inject(HttpClient);

  list(): Observable<RoleResponse[]> {
    return this.http.get<RoleResponse[]>('/api/auth/admin/roles');
  }

  get(id: string): Observable<RoleResponse> {
    return this.http.get<RoleResponse>(`/api/auth/admin/roles/${id}`);
  }

  create(req: CreateRoleRequest): Observable<RoleResponse> {
    return this.http.post<RoleResponse>('/api/auth/admin/roles', req);
  }

  update(id: string, req: UpdateRoleRequest): Observable<RoleResponse> {
    return this.http.put<RoleResponse>(`/api/auth/admin/roles/${id}`, req);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/auth/admin/roles/${id}`);
  }
}

export const PERMISSION_CATALOG: { key: string; label: string; group: string }[] = [
  { group: 'Organization', key: 'org:read',   label: 'View org hierarchy' },
  { group: 'Organization', key: 'org:write',  label: 'Manage org hierarchy' },
  { group: 'Users',        key: 'user:read',  label: 'View users' },
  { group: 'Users',        key: 'user:write', label: 'Manage users' },
  { group: 'Users',        key: 'user:invite',label: 'Invite users' },
  { group: 'Roles',        key: 'role:read',  label: 'View roles' },
  { group: 'Roles',        key: 'role:write', label: 'Manage roles' },
  { group: 'Assets',       key: 'asset:read', label: 'View assets' },
  { group: 'Assets',       key: 'asset:write',label: 'Manage assets' },
  { group: 'Assets',       key: 'asset:*',    label: 'Full asset access' },
  { group: 'Audit',        key: 'audit:read', label: 'View audit log' }
];
