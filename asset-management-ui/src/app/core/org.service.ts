import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface OrgNode {
  id: string;
  parentId: string | null;
  tierId: string;
  code: string;
  name: string;
  path: string;
  archivedAt?: string | null;
}

export interface CreateNodeRequest {
  parentId?: string | null;
  tierId: string;
  code: string;
  name: string;
}

export interface UpdateNodeRequest {
  name: string;
}

export interface OrgTier {
  id: string;
  depth: number;
  code: string;
  label: string;
  allowSkip: boolean;
  kind: 'GENERIC' | 'DEPARTMENT' | 'LOCATION' | 'BRANCH';
}

export interface CreateTierRequest {
  depth: number;
  code: string;
  label: string;
  allowSkip: boolean;
  kind?: OrgTier['kind'];
}

export interface UpdateTierRequest {
  label: string;
  allowSkip: boolean;
  kind?: OrgTier['kind'];
}

export interface OrgMember {
  id: string;
  nodeId: string;
  userId: string;
  roleId?: string | null;
  assignedAt: string;
  assignedBy?: string | null;
}

export interface AssignMemberRequest {
  userId: string;
  roleId?: string | null;
}

@Injectable({ providedIn: 'root' })
export class OrgService {
  private http = inject(HttpClient);

  list(root: string): Observable<OrgNode[]> {
    return this.http.get<OrgNode[]>('/api/org/org-nodes', { params: new HttpParams().set('root', root) });
  }

  findByPath(path: string): Observable<OrgNode[]> {
    return this.http.get<OrgNode[]>('/api/org/org-nodes', { params: new HttpParams().set('path', path) });
  }

  get(id: string): Observable<OrgNode> {
    return this.http.get<OrgNode>(`/api/org/org-nodes/${id}`);
  }

  create(req: CreateNodeRequest): Observable<OrgNode> {
    return this.http.post<OrgNode>('/api/org/org-nodes', req);
  }

  update(id: string, req: UpdateNodeRequest): Observable<OrgNode> {
    return this.http.put<OrgNode>(`/api/org/org-nodes/${id}`, req);
  }

  move(id: string, newParentId: string): Observable<OrgNode> {
    return this.http.patch<OrgNode>(`/api/org/org-nodes/${id}/move`, { newParentId });
  }

  archive(id: string): Observable<OrgNode> {
    return this.http.post<OrgNode>(`/api/org/org-nodes/${id}/archive`, {});
  }

  remove(id: string): Observable<void> {
    return this.http.delete<void>(`/api/org/org-nodes/${id}`);
  }

  // Tiers
  listTiers(tenantId: string): Observable<OrgTier[]> {
    return this.http.get<OrgTier[]>(`/api/org/tenants/${tenantId}/tiers`);
  }

  createTier(tenantId: string, req: CreateTierRequest): Observable<OrgTier> {
    return this.http.post<OrgTier>(`/api/org/tenants/${tenantId}/tiers`, req);
  }

  updateTier(tenantId: string, id: string, req: UpdateTierRequest): Observable<OrgTier> {
    return this.http.put<OrgTier>(`/api/org/tenants/${tenantId}/tiers/${id}`, req);
  }

  deleteTier(tenantId: string, id: string): Observable<void> {
    return this.http.delete<void>(`/api/org/tenants/${tenantId}/tiers/${id}`);
  }

  // Members
  listMembers(nodeId: string): Observable<OrgMember[]> {
    return this.http.get<OrgMember[]>(`/api/org/org-nodes/${nodeId}/members`);
  }

  assignMember(nodeId: string, req: AssignMemberRequest): Observable<OrgMember> {
    return this.http.post<OrgMember>(`/api/org/org-nodes/${nodeId}/members`, req);
  }

  removeMember(nodeId: string, memberId: string): Observable<void> {
    return this.http.delete<void>(`/api/org/org-nodes/${nodeId}/members/${memberId}`);
  }

  geojson(root?: string): Observable<OrgGeoJson> {
    let params = new HttpParams();
    if (root) params = params.set('root', root);
    return this.http.get<OrgGeoJson>('/api/org/org-nodes/geojson', { params });
  }
}

export interface OrgGeoFeature {
  type: 'Feature';
  properties: { id: string; code: string; name: string; path: string };
  geometry: GeoJSON.MultiPolygon | GeoJSON.Polygon | null;
}

export interface OrgGeoJson {
  type: 'FeatureCollection';
  features: OrgGeoFeature[];
}
