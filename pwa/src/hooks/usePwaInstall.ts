import { useCallback, useEffect, useState } from 'react';

export interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

export interface PwaInstallState {
  isStandalone: boolean;
  isIos: boolean;
  isIosSafari: boolean;
  isAndroid: boolean;
  canNativeInstall: boolean;
  isIosInstallable: boolean;
  canOfferInstall: boolean;
  triggerNativeInstall: () => Promise<'accepted' | 'dismissed' | 'unavailable'>;
}

function detectPlatformFlags() {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') {
    return { isStandalone: false, isIos: false, isIosSafari: false, isAndroid: false };
  }
  const ua = navigator.userAgent || '';
  const isIos =
    /iPad|iPhone|iPod/i.test(ua) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const isIosSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS|DuckDuckGo/i.test(ua);
  const isAndroid = /Android/i.test(ua);
  const navStandalone = (navigator as { standalone?: boolean }).standalone === true;
  const displayStandalone = window.matchMedia?.('(display-mode: standalone)').matches ?? false;
  return {
    isStandalone: navStandalone || displayStandalone,
    isIos,
    isIosSafari,
    isAndroid,
  };
}

export function usePwaInstall(): PwaInstallState {
  const [platform] = useState(detectPlatformFlags);
  const [isStandalone, setIsStandalone] = useState(platform.isStandalone);
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);

  useEffect(() => {
    if (typeof window === 'undefined') return;

    const onBeforeInstallPrompt = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };

    const onAppInstalled = () => {
      setDeferredPrompt(null);
      setIsStandalone(true);
    };

    const mq = window.matchMedia?.('(display-mode: standalone)');
    const onDisplayModeChange = (e: MediaQueryListEvent) => {
      if (e.matches) {
        setDeferredPrompt(null);
        setIsStandalone(true);
      }
    };

    window.addEventListener('beforeinstallprompt', onBeforeInstallPrompt);
    window.addEventListener('appinstalled', onAppInstalled);
    mq?.addEventListener('change', onDisplayModeChange);

    return () => {
      window.removeEventListener('beforeinstallprompt', onBeforeInstallPrompt);
      window.removeEventListener('appinstalled', onAppInstalled);
      mq?.removeEventListener('change', onDisplayModeChange);
    };
  }, []);

  const triggerNativeInstall = useCallback(async (): Promise<
    'accepted' | 'dismissed' | 'unavailable'
  > => {
    if (!deferredPrompt) return 'unavailable';
    try {
      await deferredPrompt.prompt();
      const { outcome } = await deferredPrompt.userChoice;
      setDeferredPrompt(null);
      if (outcome === 'accepted') {
        setIsStandalone(true);
      }
      return outcome;
    } catch {
      setDeferredPrompt(null);
      return 'unavailable';
    }
  }, [deferredPrompt]);

  const canNativeInstall = !isStandalone && deferredPrompt !== null;
  const isIosInstallable = !isStandalone && platform.isIos;

  return {
    isStandalone,
    isIos: platform.isIos,
    isIosSafari: platform.isIosSafari,
    isAndroid: platform.isAndroid,
    canNativeInstall,
    isIosInstallable,
    canOfferInstall: canNativeInstall || isIosInstallable,
    triggerNativeInstall,
  };
}
