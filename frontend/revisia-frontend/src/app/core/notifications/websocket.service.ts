import { Injectable, DestroyRef, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { TokenStore } from '../auth/token-store.service';
import type { GenerationStatus } from '../api/api.models';

export interface QuizNotification {
  type: string;
  jobId: string;
  quizId: string;
  status: GenerationStatus;
  message: string;
  timestamp: string;
}

@Injectable({ providedIn: 'root' })
export class WebsocketService {
  private readonly tokenStore = inject(TokenStore);
  private readonly destroyRef = inject(DestroyRef);
  private readonly messageSubject = new Subject<QuizNotification>();
  private socket: WebSocket | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private intentionalClose = false;

  readonly messages$ = this.messageSubject.asObservable();
  readonly connected = signal(false);

  constructor() {
    this.destroyRef.onDestroy(() => this.disconnect());
  }

  connect(): void {
    const token = this.tokenStore.token();
    if (!token || this.socket) {
      return;
    }
    this.intentionalClose = false;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${protocol}//${window.location.host}/ws/notifications?token=${encodeURIComponent(token)}`;
    const socket = new WebSocket(url);
    this.socket = socket;

    socket.addEventListener('open', () => this.connected.set(true));
    socket.addEventListener('message', (event) => {
      if (typeof event.data !== 'string') {
        return;
      }
      try {
        const notification = JSON.parse(event.data) as QuizNotification;
        if (notification && notification.type) {
          this.messageSubject.next(notification);
        }
      } catch {
        // Ignore non-JSON keep-alive frames such as "pong".
      }
    });
    socket.addEventListener('close', () => {
      this.connected.set(false);
      if (this.socket === socket) {
        this.socket = null;
      }
      if (!this.intentionalClose && this.tokenStore.token()) {
        this.scheduleReconnect();
      }
    });
    socket.addEventListener('error', () => {
      socket.close();
    });
  }

  disconnect(): void {
    this.intentionalClose = true;
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.socket?.close();
    this.socket = null;
    this.connected.set(false);
  }

  private scheduleReconnect(): void {
    if (this.reconnectTimer) {
      return;
    }
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null;
      this.connect();
    }, 3000);
  }
}
