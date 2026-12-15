import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { registerSW } from 'virtual:pwa-register';
import App from './App.tsx';
import './index.css';

const SW_UPDATE_THROTTLE_MS = 15 * 60 * 1000;
let lastSwCheckAt = 0;

registerSW({
  immediate: true,
  onRegisteredSW(_swUrl, registration) {
    if (!registration || typeof document === 'undefined') return;
    const checkUpdate = () => {
      if (document.visibilityState !== 'visible') return;
      const now = Date.now();
      if (now - lastSwCheckAt < SW_UPDATE_THROTTLE_MS) return;
      lastSwCheckAt = now;
      void registration.update().catch(() => {
        // Ignore transient offline errors
      });
    };
    document.addEventListener('visibilitychange', checkUpdate);
  },
  onRegisterError() {
    // App works without SW in unsupported/private browsing modes
  },
});

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>
);
