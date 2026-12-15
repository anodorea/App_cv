import { PlusSquare, Share, Smartphone, X } from 'lucide-react';
import { useState } from 'react';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CV_GREEN_SELECTED } from '../themeColors.ts';

const DISMISS_KEY = 'cv_diario_ios_install_dismissed';

export interface IosBrowserContext {
  isIos: boolean;
  isStandalone: boolean;
  isSafari: boolean;
}

export function detectIosBrowserContext(): IosBrowserContext {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') {
    return { isIos: false, isStandalone: false, isSafari: false };
  }
  const ua = navigator.userAgent || '';
  const isIosDevice =
    /iPad|iPhone|iPod/i.test(ua) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const navStandalone = (navigator as { standalone?: boolean }).standalone === true;
  const displayStandalone =
    window.matchMedia?.('(display-mode: standalone)').matches ?? false;
  const isStandalone = navStandalone || displayStandalone;
  const isSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS|DuckDuckGo/i.test(ua);
  return { isIos: isIosDevice, isStandalone, isSafari };
}

export function shouldShowIosInstallBanner(): boolean {
  const ctx = detectIosBrowserContext();
  if (!ctx.isIos || ctx.isStandalone) return false;
  try {
    return window.localStorage.getItem(DISMISS_KEY) !== '1';
  } catch {
    return true;
  }
}

export function IosInstallBanner({ onDismiss }: { onDismiss: () => void }) {
  const [showGuide, setShowGuide] = useState(false);
  const ctx = detectIosBrowserContext();
  useModalLock(() => setShowGuide(false), showGuide);

  const handleDismiss = () => {
    try {
      window.localStorage.setItem(DISMISS_KEY, '1');
    } catch {
      // ignore storage errors
    }
    onDismiss();
  };

  return (
    <>
      <section
        className="rounded-2xl p-3.5 border flex items-start gap-2.5"
        style={{
          backgroundColor: 'var(--cv-surface)',
          borderColor: 'color-mix(in srgb, var(--cv-primary) 40%, transparent)',
        }}
      >
        <Smartphone size={18} style={{ color: 'var(--cv-primary)' }} className="shrink-0 mt-0.5" />
        <div className="flex-1 min-w-0 space-y-2">
          <p className="text-xs font-semibold leading-snug">
            {ctx.isSafari
              ? 'Installa Diario CV su iPhone per usarlo come app offline a schermo intero.'
              : 'Apri questa pagina in Safari per aggiungerla alla schermata Home di iPhone.'}
          </p>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setShowGuide(true)}
              className="px-3 py-1.5 rounded-lg text-xs font-bold text-white"
              style={{ backgroundColor: CV_GREEN_SELECTED }}
            >
              Come fare
            </button>
            <button
              type="button"
              onClick={handleDismiss}
              className="px-2.5 py-1.5 rounded-lg text-xs font-medium"
              style={{ color: 'var(--cv-on-surface-variant)' }}
            >
              Nascondi
            </button>
          </div>
        </div>
        <button
          type="button"
          onClick={handleDismiss}
          className="min-w-[40px] min-h-[40px] -m-1.5 flex items-center justify-center rounded-full"
          aria-label="Chiudi guida installazione"
          style={{ color: 'var(--cv-on-surface-variant)' }}
        >
          <X size={16} />
        </button>
      </section>

      {showGuide && (
        <div
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/60 backdrop-blur-[2px]"
          onClick={() => setShowGuide(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Installa su iPhone (Safari)"
            className="w-full max-w-md max-h-[85dvh] overflow-y-auto overscroll-contain rounded-t-3xl sm:rounded-2xl p-5 safe-bottom-modal border space-y-4"
            style={{
              backgroundColor: 'var(--cv-surface)',
              borderColor: 'var(--cv-border)',
              color: 'var(--cv-on-surface)',
            }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold">Installa su iPhone (Safari)</h3>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                aria-label="Chiudi guida"
                className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
                style={{ backgroundColor: 'var(--cv-surface-variant)' }}
              >
                <X size={16} />
              </button>
            </div>

            {!ctx.isSafari && (
              <p
                className="text-xs rounded-xl p-3 font-medium"
                style={{
                  backgroundColor: 'rgba(249, 168, 37, 0.15)',
                  color: 'var(--cv-on-surface)',
                }}
              >
                Su iOS l&apos;installazione PWA a schermo intero richiede <strong>Safari</strong>.
                Copia l&apos;indirizzo e aprilo in Safari.
              </p>
            )}

            <ol className="space-y-3 text-xs leading-relaxed">
              <li className="flex items-start gap-2.5">
                <span
                  className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold text-white"
                  style={{ backgroundColor: CV_GREEN_SELECTED }}
                >
                  1
                </span>
                <div>
                  <p className="font-semibold flex items-center gap-1.5">
                    Tocca <Share size={14} style={{ color: 'var(--cv-primary)' }} /> Condividi
                  </p>
                  <p style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Nella barra in basso (o in alto su iPad) di Safari.
                  </p>
                </div>
              </li>
              <li className="flex items-start gap-2.5">
                <span
                  className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold text-white"
                  style={{ backgroundColor: CV_GREEN_SELECTED }}
                >
                  2
                </span>
                <div>
                  <p className="font-semibold flex items-center gap-1.5">
                    Seleziona <PlusSquare size={14} style={{ color: 'var(--cv-primary)' }} />{' '}
                    Aggiungi alla schermata Home
                  </p>
                  <p style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Scorri il menu verso il basso fino alla voce con il simbolo +.
                  </p>
                </div>
              </li>
              <li className="flex items-start gap-2.5">
                <span
                  className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold text-white"
                  style={{ backgroundColor: CV_GREEN_SELECTED }}
                >
                  3
                </span>
                <div>
                  <p className="font-semibold">Conferma toccando Aggiungi</p>
                  <p style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Avrai l&apos;icona Croce Verde Torino in Home, pronta al 100% offline.
                  </p>
                </div>
              </li>
            </ol>

            <button
              type="button"
              onClick={() => setShowGuide(false)}
              className="w-full py-2.5 rounded-xl text-xs font-bold text-white"
              style={{ backgroundColor: CV_GREEN_SELECTED }}
            >
              Ho capito
            </button>
          </div>
        </div>
      )}
    </>
  );
}
