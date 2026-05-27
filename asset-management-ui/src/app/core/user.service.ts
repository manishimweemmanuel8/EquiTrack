import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface CreateUserRequest {
  email: string;
  password: string;
  displayName: string;
  tenantId: string;
}

export interface UserResponse {
  id: string;
  tenantId: string;
  email: string;
  displayName: string;
  status?: string;
}

export interface GrantResponse {
  id: string;
  userId: string;
  roleId: string;
  scopeRoot: string;
}

export interface UserDetailResponse extends UserResponse {
  emailVerified: boolean;
  mfaEnabled: boolean;
  grants: GrantResponse[];
}

export interface CreateGrantRequest {
  roleId: string;
  scopeRoot: string;
}

@Injectable({ providedIn: 'root' })
export class UserService {
  private http = inject(HttpClient);

  list(): Observable<UserResponse[]> {
    return this.http.get<UserResponse[]>('/api/auth/admin/users');
  }

  get(id: string): Observable<UserDetailResponse> {
    return this.http.get<UserDetailResponse>(`/api/auth/admin/users/${id}`);
  }

  create(req: CreateUserRequest): Observable<UserResponse> {
    return this.http.post<UserResponse>('/api/auth/admin/users', req);
  }

  disable(id: string): Observable<UserResponse> {
    return this.http.post<UserResponse>(`/api/auth/admin/users/${id}/disable`, {});
  }

  enable(id: string): Observable<UserResponse> {
    return this.http.post<UserResponse>(`/api/auth/admin/users/${id}/enable`, {});
  }

  listGrants(id: string): Observable<GrantResponse[]> {
    return this.http.get<GrantResponse[]>(`/api/auth/admin/users/${id}/grants`);
  }

  addGrant(id: string, req: CreateGrantRequest): Observable<GrantResponse> {
    return this.http.post<GrantResponse>(`/api/auth/admin/users/${id}/grants`, req);
  }

  revokeGrant(id: string, grantId: string): Observable<void> {
    return this.http.delete<void>(`/api/auth/admin/users/${id}/grants/${grantId}`);
  }
}
