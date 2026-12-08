import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface AdminEventItem {
  eventId: string | null;
  type: string;
  source: string | null;
  recipientId: number | null;
  summary: string | null;
  timestamp: string;
  result: string;
}

@Injectable({ providedIn: 'root' })
export class AdminEventService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/admin/events`;

  getRecent(): Observable<AdminEventItem[]> {
    return this.http.get<AdminEventItem[]>(`${this.baseUrl}/recent`);
  }

  async streamEvents(
    token: string,
    onEvent: (event: AdminEventItem) => void,
    onConnected: () => void,
    signal: AbortSignal
  ): Promise<void> {
    const response = await fetch(`${this.baseUrl}/stream`, {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'text/event-stream'
      },
      cache: 'no-store',
      signal
    });

    if (!response.ok) {
      throw new Error(`Flux des événements indisponible (HTTP ${response.status}).`);
    }
    if (!response.body) {
      throw new Error('Flux des événements indisponible.');
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    while (true) {
      const { done, value } = await reader.read();
      if (done) {
        return;
      }
      buffer += decoder.decode(value, { stream: true });

      let boundary = buffer.indexOf('\n\n');
      while (boundary >= 0) {
        const rawEvent = buffer.slice(0, boundary);
        buffer = buffer.slice(boundary + 2);
        this.handleStreamFrame(rawEvent, onEvent, onConnected);
        boundary = buffer.indexOf('\n\n');
      }
    }
  }

  private handleStreamFrame(
    rawEvent: string,
    onEvent: (event: AdminEventItem) => void,
    onConnected: () => void
  ): void {
    let eventName = 'message';
    const dataLines: string[] = [];
    for (const line of rawEvent.split(/\r?\n/)) {
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim();
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart());
      }
    }
    const data = dataLines.join('\n');
    if (!data) {
      return;
    }
    if (eventName === 'connected') {
      onConnected();
      return;
    }
    if (eventName !== 'event') {
      return;
    }
    try {
      const parsed = JSON.parse(data) as AdminEventItem;
      if (parsed?.type) {
        onEvent(parsed);
      }
    } catch {
      // Événement SSE non JSON (heartbeat/commentaire) : ignoré.
    }
  }
}
