import { useEffect, useRef } from 'react';

let activeModalLocks = 0;
let previousBodyOverflow = '';

/**
 * Locks background page scrolling while a modal/dialog is mounted (reference-counted
 * so nested modals do not prematurely restore scroll) and binds Escape to close.
 */
export function useModalLock(onClose?: () => void, active: boolean = true): void {
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  useEffect(() => {
    if (!active || typeof document === 'undefined') return;

    if (activeModalLocks === 0) {
      previousBodyOverflow = document.body.style.overflow;
      document.body.style.overflow = 'hidden';
    }
    activeModalLocks += 1;

    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onCloseRef.current?.();
      }
    };
    document.addEventListener('keydown', onKeyDown);

    return () => {
      document.removeEventListener('keydown', onKeyDown);
      activeModalLocks = Math.max(0, activeModalLocks - 1);
      if (activeModalLocks === 0) {
        document.body.style.overflow = previousBodyOverflow;
      }
    };
  }, [active]);
}
