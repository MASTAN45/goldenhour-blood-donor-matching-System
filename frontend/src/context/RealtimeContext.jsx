import { createContext, useContext, useState, useEffect } from 'react';
import { createRealtimeClient } from '../lib/realtime';

const RealtimeContext = createContext(null);

export const useRealtime = () => useContext(RealtimeContext);

export const RealtimeProvider = ({ children, onEvent }) => {
  const [connected, setConnected] = useState(false);
  const [client, setClient] = useState(null);

  useEffect(() => {
    const rtClient = createRealtimeClient(
      (event) => onEvent?.(event),
      () => setConnected(true),
      () => setConnected(false)
    );

    rtClient.activate();
    setClient(rtClient);

    return () => {
      if (rtClient.connected) {
        rtClient.deactivate();
      }
    };
  }, [onEvent]);

  return (
    <RealtimeContext.Provider value={{ connected, client }}>
      {children}
    </RealtimeContext.Provider>
  );
};