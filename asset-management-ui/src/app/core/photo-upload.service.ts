import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, from, switchMap, of } from 'rxjs';

export type MediaBucket = 'asset-pictures' | 'custody-proofs';

export interface PresignedUpload {
  url: string;
  key: string;
  contentType: string;
  expiresAt: string;
}

@Injectable({ providedIn: 'root' })
export class PhotoUploadService {
  private http = inject(HttpClient);
  private base = '/api/media';

  /** Request a presigned PUT URL, then upload the file directly to MinIO. Resolves with the stored object key. */
  upload(bucket: MediaBucket, file: File): Observable<string> {
    return this.http.post<PresignedUpload>(`${this.base}/${bucket}/presigned-upload`, {
      filename: file.name,
      contentType: file.type || 'application/octet-stream',
      contentLength: file.size,
    }).pipe(
      switchMap(presigned => from(
        fetch(presigned.url, {
          method: 'PUT',
          headers: { 'Content-Type': presigned.contentType },
          body: file,
        }).then(res => {
          if (!res.ok) throw new Error(`Upload failed: ${res.status}`);
          return presigned.key;
        })
      ))
    );
  }

  uploadMany(bucket: MediaBucket, files: File[]): Observable<string[]> {
    if (files.length === 0) return of([]);
    return from(Promise.all(files.map(f =>
      new Promise<string>((resolve, reject) => {
        this.upload(bucket, f).subscribe({ next: resolve, error: reject });
      })
    )));
  }

  presignedGetUrl(bucket: MediaBucket, key: string): Observable<string> {
    return this.http.get<{ url: string; expiresAt: string }>(
      `${this.base}/${bucket}/presigned/${key}`
    ).pipe(switchMap(r => of(r.url)));
  }
}
