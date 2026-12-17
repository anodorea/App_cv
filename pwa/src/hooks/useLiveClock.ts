import { useEffect, useState } from 'react';
import { todayIsoDate, type IsoDate } from '../data/schedule/dateUtils.ts';

export interface LiveClockState {
  nowMs: number;
  todayIso: IsoDate;
}

export function useLiveClock(intervalMs: number = 30_000): LiveClockState {
  const safeIntervalMs = Number.isFinite(intervalMs) ? Math.max(1000, Math.trunc(intervalMs)) : 30_000;
  const [clock, setClock] = useState<LiveClockState>(() => {
    const now = new Date();
    return { nowMs: now.getTime(), todayIso: todayIsoDate(now) };
  });

  useEffect(() => {
    let timerId: number | null = null;

    const refresh = () => {
      const now = new Date();
      const nextMs = now.getTime();
      const nextToday = todayIsoDate(now);
      setClock((prev) => {
        if (
          Math.floor(prev.nowMs / 60_000) === Math.floor(nextMs / 60_000) &&
          prev.todayIso === nextToday
        ) {
          return prev;
        }
        return { nowMs: nextMs, todayIso: nextToday };
      });
    };

    const startTimer = () => {
      if (timerId !== null) return;
      if (typeof document !== 'undefined' && document.visibilityState !== 'visible') return;
      timerId = window.setInterval(refresh, safeIntervalMs);
    };

    const stopTimer = () => {
      if (timerId !== null) {
        window.clearInterval(timerId);
        timerId = null;
      }
    };

    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        refresh();
        startTimer();
      } else {
        stopTimer();
      }
    };

    startTimer();
    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('pageshow', refresh);
    window.addEventListener('focus', refresh);
    return () => {
      stopTimer();
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('pageshow', refresh);
      window.removeEventListener('focus', refresh);
    };
  }, [safeIntervalMs]);

  return clock;
}
