import { useEffect, useRef } from 'react';

const defaultUrl = 'http://localhost:8080/ws';
const defaultTopic = '/topic/results';

export const useWebSocket = (onMessageReceived) => {
  const clientRef = useRef(null);

  useEffect(() => {
    let active = true;
    let client;

    const start = async () => {
      try {
        const stompMod = await import('@stomp/stompjs');
        const sockjsMod = await import('sockjs-client');
        const Client = stompMod.Client;
        const SockJS = sockjsMod.default || sockjsMod;

        if (!active) return;

        const wsUrl = import.meta.env.VITE_WS_URL || defaultUrl;
        const topic = import.meta.env.VITE_WS_TOPIC || defaultTopic;

        client = new Client({
          webSocketFactory: () => new SockJS(wsUrl),
          reconnectDelay: 4000,
          onConnect: () => {
            client.subscribe(topic, (message) => {
              try {
                const parsed = JSON.parse(message.body);
                onMessageReceived(parsed);
              } catch {
                onMessageReceived(null);
              }
            });
          }
        });

        client.activate();
        clientRef.current = client;
      } catch (error) {
        console.error('WebSocket init failed', error);
      }
    };

    start();

    return () => {
      active = false;
      if (clientRef.current) {
        clientRef.current.deactivate();
      }
    };
  }, [onMessageReceived]);
};
