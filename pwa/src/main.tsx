import { Component, StrictMode, type ErrorInfo, type ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import { registerSW } from 'virtual:pwa-register';
import App from './App.tsx';
import { hasOpenModals } from './hooks/useModalLock.ts';
import './index.css';

const SW_UPDATE_THROTTLE_MS = 15 * 60 * 1000;
let lastSwCheckAt = 0;
let pendingSwUpdate = false;

function isEditingSensitiveRoute(): boolean {
  if (typeof window === 'undefined') return false;
  const h = window.location.hash;
  return (
    h.startsWith('#intervention') ||
    h.startsWith('#shift') ||
    h.startsWith('#wallet') ||
    h.startsWith('#gear')
  );
}

if (typeof navigator !== 'undefined') {
  void navigator.storage?.persist?.().catch(() => {
    // Best-effort iOS persistent storage request
  });
}

const updateSW = registerSW({
  immediate: true,
  onNeedRefresh() {
    pendingSwUpdate = true;
    if (!isEditingSensitiveRoute() && !hasOpenModals()) {
      pendingSwUpdate = false;
      void updateSW(true);
    }
  },
  onRegisteredSW(_swUrl, registration) {
    if (!registration || typeof document === 'undefined') return;
    const applyPendingIfSafe = () => {
      if (pendingSwUpdate && !isEditingSensitiveRoute() && !hasOpenModals()) {
        pendingSwUpdate = false;
        void updateSW(true);
      }
    };
    const checkUpdate = () => {
      if (document.visibilityState !== 'visible') return;
      if (isEditingSensitiveRoute() || hasOpenModals()) return;
      if (pendingSwUpdate) {
        applyPendingIfSafe();
        return;
      }
      const now = Date.now();
      if (now - lastSwCheckAt < SW_UPDATE_THROTTLE_MS) return;
      lastSwCheckAt = now;
      void registration.update().catch(() => {
        // Ignore transient offline errors
      });
    };
    document.addEventListener('visibilitychange', checkUpdate);
    window.addEventListener('hashchange', applyPendingIfSafe);
    window.addEventListener('cv-modals-empty', applyPendingIfSafe);
  },
  onRegisterError() {
    // App works without SW in unsupported/private browsing modes
  },
});

interface ErrorBoundaryState {
  hasError: boolean;
  message: string;
}

class AppErrorBoundary extends Component<{ children: ReactNode }, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false, message: '' };

  static getDerivedStateFromError(error: unknown): ErrorBoundaryState {
    return {
      hasError: true,
      message: error instanceof Error ? error.message : 'Errore imprevisto di archiviazione locale.',
    };
  }

  componentDidCatch(_error: unknown, _info: ErrorInfo) {
    // Keep all diagnostics strictly local
  }

  render() {
    if (this.state.hasError) {
      return (
        <div
          className="min-h-dvh flex items-center justify-center p-6"
          style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
        >
          <div
            className="w-full max-w-sm rounded-2xl p-5 border space-y-3 text-center"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <h1 className="text-base font-bold">Impossibile avviare l&apos;archivio locale</h1>
            <p className="text-xs leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Verifica che la navigazione privata non blocchi IndexedDB o prova a ricaricare
              l&apos;applicazione.
            </p>
            {this.state.message && (
              <p
                className="text-[11px] rounded-xl p-2 break-words"
                style={{ backgroundColor: 'var(--cv-surface-variant)', color: 'var(--cv-error)' }}
              >
                {this.state.message}
              </p>
            )}
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="w-full py-2.5 rounded-xl text-xs font-bold"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              Ricarica app
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AppErrorBoundary>
      <App />
    </AppErrorBoundary>
  </StrictMode>
);
