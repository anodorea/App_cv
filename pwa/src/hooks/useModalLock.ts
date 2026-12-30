import { useEffect, useRef } from 'react';

interface SavedScrollStyles {
  htmlOverflow: string;
  bodyPosition: string;
  bodyTop: string;
  bodyLeft: string;
  bodyRight: string;
  bodyWidth: string;
  bodyOverflow: string;
  scrollY: number;
  startHash: string;
}

const modalCloseStack: Array<() => void> = [];
let savedStyles: SavedScrollStyles | null = null;

export function hasOpenModals(): boolean {
  return modalCloseStack.length > 0;
}

export function getEffectiveScrollY(): number {
  if (savedStyles) return savedStyles.scrollY;
  if (typeof window === 'undefined') return 0;
  return window.scrollY || window.pageYOffset || 0;
}

function handleGlobalKeyDown(e: KeyboardEvent): void {
  if (e.key === 'Escape' && modalCloseStack.length > 0) {
    const topClose = modalCloseStack[modalCloseStack.length - 1];
    topClose();
  }
}

// blocca lo scroll di sfondo su iOS (stack LIFO)
export function useModalLock(onClose?: () => void, active: boolean = true): void {
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  useEffect(() => {
    if (!active || typeof document === 'undefined' || typeof window === 'undefined') return;

    const entry = () => {
      onCloseRef.current?.();
    };
    modalCloseStack.push(entry);

    if (modalCloseStack.length === 1) {
      const scrollY = window.scrollY || window.pageYOffset || 0;
      const htmlEl = document.documentElement;
      const bodyEl = document.body;
      savedStyles = {
        htmlOverflow: htmlEl.style.overflow,
        bodyPosition: bodyEl.style.position,
        bodyTop: bodyEl.style.top,
        bodyLeft: bodyEl.style.left,
        bodyRight: bodyEl.style.right,
        bodyWidth: bodyEl.style.width,
        bodyOverflow: bodyEl.style.overflow,
        scrollY,
        startHash: window.location.hash,
      };
      htmlEl.style.overflow = 'hidden';
      bodyEl.style.overflow = 'hidden';
      bodyEl.style.position = 'fixed';
      bodyEl.style.top = `-${scrollY}px`;
      bodyEl.style.left = '0';
      bodyEl.style.right = '0';
      bodyEl.style.width = '100%';
      document.addEventListener('keydown', handleGlobalKeyDown);
    }

    return () => {
      const idx = modalCloseStack.lastIndexOf(entry);
      if (idx !== -1) {
        modalCloseStack.splice(idx, 1);
      }

      if (modalCloseStack.length === 0) {
        document.removeEventListener('keydown', handleGlobalKeyDown);
        if (savedStyles) {
          const prev = savedStyles;
          savedStyles = null;
          const htmlEl = document.documentElement;
          const bodyEl = document.body;
          htmlEl.style.overflow = prev.htmlOverflow;
          bodyEl.style.position = prev.bodyPosition;
          bodyEl.style.top = prev.bodyTop;
          bodyEl.style.left = prev.bodyLeft;
          bodyEl.style.right = prev.bodyRight;
          bodyEl.style.width = prev.bodyWidth;
          bodyEl.style.overflow = prev.bodyOverflow;
          if (typeof window.scrollTo === 'function') {
            if (window.location.hash === prev.startHash) {
              window.scrollTo(0, prev.scrollY);
            } else {
              window.scrollTo(0, 0);
            }
          }
          window.dispatchEvent(new CustomEvent('cv-modals-empty'));
        }
      }
    };
  }, [active]);
}
