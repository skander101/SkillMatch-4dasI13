import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';

export interface NotificationItem {
  id: string;
  userId: number;
  type: string;
  message: string;
  canal: 'IN_APP' | 'EMAIL';
  lu: boolean;
  date: string;
  lien?: string | null;
  titre?: string | null;
  count?: number | null;
  avatarUserId?: number | null;
}

export interface NotificationStreamHandlers {
  onNotification: (notification: NotificationItem) => void;
  onUnreadCount: (count: number) => void;
  onConnected?: () => void;
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/notifications`;

  getMyNotifications() {
    return this.http.get<NotificationItem[]>(this.baseUrl);
  }

  markAsRead(id: string) {
    return this.http.put<NotificationItem>(`${this.baseUrl}/${id}/read`, {});
  }

  markAllAsRead() {
    return this.http.put<void>(`${this.baseUrl}/read-all`, {});
  }

  /**
   * Ouvre le flux SSE des notifications. fetch est utilisé car EventSource
   * ne permet pas d'envoyer le header Authorization.
   */
  async streamNotifications(
    token: string,
    handlers: NotificationStreamHandlers,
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
      throw new Error(`Flux des notifications indisponible (HTTP ${response.status}).`);
    }
    if (!response.body) {
      throw new Error('Flux des notifications indisponible.');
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
        this.handleStreamFrame(rawEvent, handlers);
        boundary = buffer.indexOf('\n\n');
      }
    }
  }

  private handleStreamFrame(rawEvent: string, handlers: NotificationStreamHandlers): void {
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
      handlers.onConnected?.();
      return;
    }
    try {
      if (eventName === 'notification') {
        const parsed = JSON.parse(data) as NotificationItem;
        if (parsed?.id) {
          handlers.onNotification(parsed);
        }
      } else if (eventName === 'unread-count') {
        const parsed = JSON.parse(data) as { count?: number };
        if (typeof parsed.count === 'number') {
          handlers.onUnreadCount(parsed.count);
        }
      }
    } catch {
      // Événement SSE non JSON (heartbeat/commentaire) : ignoré.
    }
  }
}
