import { Download, PlusSquare, Share, Smartphone, X } from 'lucide-react';
import { useState } from 'react';
import { useModalLock } from '../../hooks/useModalLock.ts';
import type { PwaInstallState } from '../../hooks/usePwaInstall.ts';

const DISMISS_KEY = 'cv_diario_install_banner_dismissed';
const LEGACY_IOS_DISMISS_KEY = 'cv_diario_ios_install_dismissed';

export function isInstallBannerDismissed(): boolean {
  try {
    return (
      window.localStorage.getItem(DISMISS_KEY) === '1' ||
      window.localStorage.getItem(LEGACY_IOS_DISMISS_KEY) === '1'
    );
  } catch {
    return false;
  }
}

export function dismissInstallBanner(): void {
  try {
    window.localStorage.setItem(DISMISS_KEY, '1');
  } catch {
  }
}

export function IosInstallGuideModal({
  open,
  isSafari,
  onClose,
}: {
  open: boolean;
  isSafari: boolean;
  onClose: () => void;
}) {
  useModalLock(onClose, open);
  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/60 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Installa su iPhone o iPad (Safari)"
        className="w-full max-w-md max-h-[85dvh] overflow-y-auto overscroll-contain rounded-t-3xl sm:rounded-2xl p-5 safe-bottom-modal border space-y-4"
        style={{
          backgroundColor: 'var(--cv-surface)',
          borderColor: 'var(--cv-border)',
          color: 'var(--cv-on-surface)',
        }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold">Installa su iPhone / iPad (Safari)</h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Chiudi guida"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
          >
            <X size={16} />
          </button>
        </div>

        {!isSafari && (
          <p
            className="text-xs rounded-xl p-3 font-medium"
            style={{
              backgroundColor: 'rgba(249, 168, 37, 0.15)',
              color: 'var(--cv-on-surface)',
            }}
          >
            Su iOS e iPadOS l&apos;installazione PWA a schermo intero richiede <strong>Safari</strong>.
            Copia l&apos;indirizzo e aprilo in Safari.
          </p>
        )}

        <ol className="space-y-3 text-xs leading-relaxed">
          <li className="flex items-start gap-2.5">
            <span
              className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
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
              className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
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
              className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 font-bold"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              3
            </span>
            <div>
              <p className="font-semibold">Conferma toccando Aggiungi</p>
              <p style={{ color: 'var(--cv-on-surface-variant)' }}>
                Avrai l&apos;icona in Home per aprirla anche offline.
              </p>
            </div>
          </li>
        </ol>

        <button
          type="button"
          onClick={onClose}
          className="w-full py-2.5 rounded-xl text-xs font-bold"
          style={{
            backgroundColor: 'var(--cv-selected)',
            color: 'var(--cv-on-selected)',
          }}
        >
          Ho capito
        </button>
      </div>
    </div>
  );
}

export function InstallAppBanner({
  install,
  onDismiss,
}: {
  install: PwaInstallState;
  onDismiss: () => void;
}) {
  const [showIosGuide, setShowIosGuide] = useState(false);
  const [busy, setBusy] = useState(false);

  const handleDismiss = () => {
    dismissInstallBanner();
    onDismiss();
  };

  if (install.canNativeInstall) {
    const handleNativeInstall = async () => {
      if (busy) return;
      setBusy(true);
      try {
        const outcome = await install.triggerNativeInstall();
        if (outcome === 'accepted') {
          onDismiss();
        }
      } finally {
        setBusy(false);
      }
    };

    return (
      <section
        className="rounded-2xl p-3.5 border flex items-start gap-2.5"
        style={{
          backgroundColor: 'var(--cv-surface)',
          borderColor: 'color-mix(in srgb, var(--cv-primary) 40%, transparent)',
        }}
      >
        <Download size={18} style={{ color: 'var(--cv-primary)' }} className="shrink-0 mt-0.5" />
        <div className="flex-1 min-w-0 space-y-2">
          <p className="text-xs font-semibold leading-snug">
            {install.isAndroid
              ? 'Installa il diario sul telefono per usarlo come app offline a schermo intero.'
              : 'Installa il diario come app offline sul dispositivo.'}
          </p>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={busy}
              onClick={() => void handleNativeInstall()}
              className="px-3 py-1.5 rounded-lg text-xs font-bold disabled:opacity-60"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              {busy ? 'Installazione...' : 'Installa app'}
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
          aria-label="Chiudi banner installazione"
          style={{ color: 'var(--cv-on-surface-variant)' }}
        >
          <X size={16} />
        </button>
      </section>
    );
  }

  if (install.isIosInstallable) {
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
              {install.isIosSafari
                ? 'Installa il diario su iPhone per usarlo come app offline a schermo intero.'
                : 'Apri questa pagina in Safari per aggiungerla alla schermata Home di iPhone.'}
            </p>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setShowIosGuide(true)}
                className="px-3 py-1.5 rounded-lg text-xs font-bold"
                style={{
                  backgroundColor: 'var(--cv-selected)',
                  color: 'var(--cv-on-selected)',
                }}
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

        <IosInstallGuideModal
          open={showIosGuide}
          isSafari={install.isIosSafari}
          onClose={() => setShowIosGuide(false)}
        />
      </>
    );
  }

  return null;
}
