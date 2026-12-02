import { Client } from '@stomp/stompjs';
import { getAccessToken } from './api';

const WS_URL = import.meta.env.VITE_WS_URL || 
  (window.location.protocol === 'https:' ? 'wss://' : 'ws://') + 
  window.location.host + '/ws';

export const createRealtimeClient = (onMessage, onConnect, onDisconnect) => {
  const client = new Client({
    brokerURL: WS_URL,
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    
    beforeConnect: () => {
      const token = getAccessToken();
      if (token) {
        client.connectHeaders = { Authorization: `Bearer ${token}` };
      }
    },

    onConnect: () => {
      client.subscribe('/user/queue/alerts', (message) => {
        try {
          const event = JSON.parse(message.body);
          onMessage(event);
        } catch (err) {
          if (import.meta.env.DEV) console.error('Failed to parse WebSocket message:', err);
        }
      });
      onConnect();
    },

    onDisconnect: () => {
      onDisconnect();
    },

    onStompError: (frame) => {
      if (import.meta.env.DEV) console.error('STOMP error:', frame);
      if (frame.headers.message?.includes('token') || frame.headers.message?.includes('auth')) {
        setTimeout(() => {
          if (client.connected) client.deactivate();
          setTimeout(() => client.activate(), 1000);
        }, 1000);
      }
    }
  });

  return client;
};