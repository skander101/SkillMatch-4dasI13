import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';

export interface NotificationItem {
  id: number;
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

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/notifications`;

  getMyNotifications() {
    return this.http.get<NotificationItem[]>(this.baseUrl);
  }

  markAsRead(id: number) {
    return this.http.put<NotificationItem>(`${this.baseUrl}/${id}/read`, {});
  }

  markAllAsRead() {
    return this.http.put<void>(`${this.baseUrl}/read-all`, {});
  }
}
