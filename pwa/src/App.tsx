import { useLiveQuery } from 'dexie-react-hooks';
import { useEffect, useMemo, useRef, useState } from 'react';
import { exportFullBackupJson, importFullBackupJson } from './data/backup/backupManager.ts';
import {
  addPresetStation,
  addSecondaryTrip,
  clearSkippedShift,
  completeOnboarding,
  completeTutorial,
  createAssistenza,
  createShift,
  defaultAppSettings,
  defaultBackupReminderMeta,
  deleteIntervention,
  deleteShift,
  deleteStation,
  deleteWalletCard,
  gearActions,
  getAllCustomEquipmentSorted,
  getAllShiftsWithDetails,
  getAllWalletCardsSorted,
  getBackupReminderMeta,
  getGearTrackerState,
  getSettings,
  markBackupCompletedNow,
  markScheduledNightSkipped,
  openOrCreateScheduledShift,
  saveIntervention,
  saveShiftTppEvaluation,
  saveWalletCard,
  syncThemeToLocalStorage,
  toggleStationChecklist,
  updateAssistenzaStation,
  updateShift,
  updateThemeMode,
  updateTppConfig,
} from './data/db/cvRepository.ts';
import { shareOrDownloadBlob } from './data/export/reportShareIO.ts';
import { getEffectiveScrollY } from './hooks/useModalLock.ts';
import { defaultGearState } from './data/gear/gearTracker.ts';
import {
  type InterventionEntity,
  type ShiftWithDetails,
  type StatsPeriod,
  type WalletCardEntity,
} from './data/models.ts';
import { parseIsoDate } from './data/schedule/dateUtils.ts';
import { resolveCurrentOrNextShift } from './data/schedule/nextShiftResolver.ts';
import { DEFAULT_ORGANIZATION_NAME } from './data/theme/orgTheme.ts';
import {
  computeNextAssistenza,
  computeStatsForHomePeriod,
  computeTppProgress,
} from './data/stats/statsEngine.ts';
import { useLiveClock } from './hooks/useLiveClock.ts';
import { usePwaInstall } from './hooks/usePwaInstall.ts';
import {
  BackupReminderBanner,
  clearBackupReminderSnooze,
  shouldShowBackupReminder,
  snoozeBackupReminder,
} from './ui/components/BackupReminderBanner.tsx';
import { CvBottomBar, CvCompactTopBar, type MainTabKey } from './ui/components/CvComponents.tsx';
import {
  InstallAppBanner,
  isInstallBannerDismissed,
} from './ui/components/InstallAppBanner.tsx';
import { CalendarScreen } from './ui/screens/CalendarScreen.tsx';
import { CodiciReferenceScreen } from './ui/screens/CodiciReferenceScreen.tsx';
import { GearTrackerScreen } from './ui/screens/GearTrackerScreen.tsx';
import { HomeScreen } from './ui/screens/HomeScreen.tsx';
import { InfoScreen } from './ui/screens/InfoScreen.tsx';
import { InterventionFormScreen } from './ui/screens/InterventionFormScreen.tsx';
import { OnboardingScreen } from './ui/screens/OnboardingScreen.tsx';
import { ProfileScreen } from './ui/screens/ProfileScreen.tsx';
import { SettingsScreen } from './ui/screens/SettingsScreen.tsx';
import { ShiftDetailScreen } from './ui/screens/ShiftDetailScreen.tsx';
import { StatsScreen } from './ui/screens/StatsScreen.tsx';
import { TppScreen } from './ui/screens/TppScreen.tsx';
import { TutorialScreen } from './ui/screens/TutorialScreen.tsx';
import { WalletScreen } from './ui/screens/WalletScreen.tsx';

type NavAnimKind = 'none' | 'push' | 'pop' | 'tab-right' | 'tab-left';

const TAB_ORDER: Record<MainTabKey, number> = {
  home: 0,
  calendar: 1,
  stats: 2,
};

function navAnimClass(anim: NavAnimKind): string {
  switch (anim) {
    case 'push':
      return 'cv-anim-push';
    case 'pop':
      return 'cv-anim-pop';
    case 'tab-right':
      return 'cv-anim-tab-right';
    case 'tab-left':
      return 'cv-anim-tab-left';
    case 'none':
      return '';
  }
}

type AppRoute =
  | { name: 'tabs'; tab: MainTabKey }
  | { name: 'codici' }
  | { name: 'settings' }
  | { name: 'profile' }
  | { name: 'tpp' }
  | { name: 'wallet' }
  | { name: 'gear' }
  | { name: 'info' }
  | { name: 'shift'; shiftId: number }
  | { name: 'intervention'; shiftId: number; interventionId: number | null };

function routeToHash(route: AppRoute): string {
  switch (route.name) {
    case 'tabs':
      return `#${route.tab}`;
    case 'codici':
      return '#codici';
    case 'settings':
      return '#settings';
    case 'profile':
      return '#profile';
    case 'tpp':
      return '#tpp';
    case 'wallet':
      return '#wallet';
    case 'gear':
      return '#gear';
    case 'info':
      return '#info';
    case 'shift':
      return `#shift/${route.shiftId}`;
    case 'intervention':
      return route.interventionId !== null
        ? `#intervention/${route.shiftId}/${route.interventionId}`
        : `#intervention/${route.shiftId}`;
  }
}

function parseHashToRoute(hash: string): AppRoute {
  const clean = hash.replace(/^#\/?/, '').trim();
  if (!clean || clean === 'home') return { name: 'tabs', tab: 'home' };
  if (clean === 'calendar') return { name: 'tabs', tab: 'calendar' };
  if (clean === 'stats') return { name: 'tabs', tab: 'stats' };
  if (clean === 'codici') return { name: 'codici' };
  if (clean === 'settings') return { name: 'settings' };
  if (clean === 'profile') return { name: 'profile' };
  if (clean === 'tpp') return { name: 'tpp' };
  if (clean === 'wallet') return { name: 'wallet' };
  if (clean === 'gear') return { name: 'gear' };
  if (clean === 'info') return { name: 'info' };
  const parts = clean.split('/');
  if (parts[0] === 'shift' && parts[1]) {
    const id = Number(parts[1]);
    if (Number.isFinite(id) && id > 0) return { name: 'shift', shiftId: id };
  }
  if (parts[0] === 'intervention' && parts[1]) {
    const shiftId = Number(parts[1]);
    const ivId = parts[2] ? Number(parts[2]) : null;
    if (Number.isFinite(shiftId) && shiftId > 0) {
      return {
        name: 'intervention',
        shiftId,
        interventionId: ivId !== null && Number.isFinite(ivId) && ivId > 0 ? ivId : null,
      };
    }
  }
  return { name: 'tabs', tab: 'home' };
}

export default function App() {
  const settingsQuery = useLiveQuery(getSettings, []);
  const settings = settingsQuery ?? defaultAppSettings();
  const isSettingsLoaded = settingsQuery !== undefined;

  const shiftsQuery = useLiveQuery(getAllShiftsWithDetails, []);
  const isShiftsLoaded = shiftsQuery !== undefined;
  const shifts = shiftsQuery ?? ([] as ShiftWithDetails[]);

  const customEq = useLiveQuery(getAllCustomEquipmentSorted, [], []);
  const walletCards = useLiveQuery(
    getAllWalletCardsSorted,
    [],
    [] as WalletCardEntity[]
  );
  const gearState = useLiveQuery(getGearTrackerState, [], defaultGearState());
  const backupMeta = useLiveQuery(getBackupReminderMeta, [], defaultBackupReminderMeta());

  const { nowMs, todayIso } = useLiveClock(30_000);
  const todayParts = useMemo(
    () =>
      parseIsoDate(todayIso) ?? {
        year: new Date().getFullYear(),
        month: new Date().getMonth() + 1,
        day: new Date().getDate(),
      },
    [todayIso]
  );

  const [calendarMonth, setCalendarMonth] = useState<{ year: number; month: number }>(() => ({
    year: todayParts.year,
    month: todayParts.month,
  }));
  const [calendarSelectedDate, setCalendarSelectedDate] = useState<string>(() => todayIso);
  const [statsPeriod, setStatsPeriod] = useState<StatsPeriod>('TOTAL');
  const [statsYear, setStatsYear] = useState<number>(() => todayParts.year);
  const [statsMonth, setStatsMonth] = useState<{ year: number; month: number }>(() => ({
    year: todayParts.year,
    month: todayParts.month,
  }));

  const [route, setRoute] = useState<AppRoute>(() => parseHashToRoute(window.location.hash));
  const [navAnim, setNavAnim] = useState<NavAnimKind>('none');
  const [returnTab, setReturnTab] = useState<MainTabKey>(() => {
    const initial = parseHashToRoute(window.location.hash);
    return initial.name === 'tabs' ? initial.tab : 'home';
  });
  const routeStackRef = useRef<string[]>([routeToHash(parseHashToRoute(window.location.hash))]);
  const pendingSkipHashRef = useRef(0);
  const pendingNavDirectionRef = useRef<'forward' | 'back' | null>(null);
  const navigatingBackRef = useRef(false);
  const backUnlockTimerRef = useRef<number | null>(null);
  const scrollPositionsRef = useRef<Map<string, number>>(new Map());
  const prevTodayIsoRef = useRef(todayIso);
  const inFlightActionRef = useRef(false);
  const secondaryTripInFlightRef = useRef(false);
  const backupDownloadingRef = useRef(false);

  useEffect(() => {
    if (typeof window !== 'undefined' && !window.location.hash) {
      window.history.replaceState(null, '', '#home');
    }
  }, []);

  const safeFire = (p: Promise<unknown>) => {
    void p.catch(() => {
    });
  };

  const pwaInstall = usePwaInstall();
  const [, setBackupSnoozeTick] = useState(0);
  const [backupDownloading, setBackupDownloading] = useState(false);
  const [installBannerDismissed, setInstallBannerDismissed] = useState(isInstallBannerDismissed);
  const [systemDark, setSystemDark] = useState<boolean>(() =>
    typeof window !== 'undefined' && window.matchMedia
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : true
  );

  useEffect(() => {
    if (!window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = (e: MediaQueryListEvent) => setSystemDark(e.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  useEffect(() => {
    if (!isSettingsLoaded) return;
    syncThemeToLocalStorage(settings.themeMode, settings.organizationName);
    if (typeof document !== 'undefined') {
      document.title =
        settings.organizationName === DEFAULT_ORGANIZATION_NAME
          ? 'Diario CV Torino'
          : `Diario ${settings.organizationName}`;
    }
  }, [isSettingsLoaded, settings.themeMode, settings.organizationName, systemDark]);

  useEffect(() => {
    const prevToday = prevTodayIsoRef.current;
    if (todayIso === prevToday) return;
    prevTodayIsoRef.current = todayIso;

    setCalendarSelectedDate((cur) => (cur === prevToday ? todayIso : cur));

    const prevParts = parseIsoDate(prevToday);
    const nextParts = parseIsoDate(todayIso);
    if (prevParts && nextParts) {
      setCalendarMonth((cur) =>
        cur.year === prevParts.year && cur.month === prevParts.month
          ? { year: nextParts.year, month: nextParts.month }
          : cur
      );
      setStatsYear((cur) => (cur === prevParts.year ? nextParts.year : cur));
      setStatsMonth((cur) =>
        cur.year === prevParts.year && cur.month === prevParts.month
          ? { year: nextParts.year, month: nextParts.month }
          : cur
      );
    }
  }, [todayIso]);

  useEffect(() => {
    const onHashChange = () => {
      if (backUnlockTimerRef.current !== null) {
        window.clearTimeout(backUnlockTimerRef.current);
        backUnlockTimerRef.current = null;
      }
      navigatingBackRef.current = false;

      const next = parseHashToRoute(window.location.hash);
      const nextHash = routeToHash(next);
      const navDirection = pendingNavDirectionRef.current;
      pendingNavDirectionRef.current = null;
      if (next.name === 'tabs') {
        setReturnTab(next.tab);
      }
      if (pendingSkipHashRef.current > 0) {
        pendingSkipHashRef.current -= 1;
        if (navDirection === 'back') {
          setNavAnim('pop');
        }
      } else {
        const stack = routeStackRef.current;
        if (stack.length >= 2 && stack[stack.length - 2] === nextHash) {
          stack.pop();
          setNavAnim('pop');
        } else if (stack[stack.length - 1] !== nextHash) {
          stack.push(nextHash);
          setNavAnim('push');
        }
      }
      setRoute(next);
      const targetScrollY = navDirection === 'forward' ? 0 : (scrollPositionsRef.current.get(nextHash) ?? 0);
      window.requestAnimationFrame(() => {
        window.scrollTo({ top: targetScrollY });
      });
    };
    window.addEventListener('hashchange', onHashChange);
    return () => {
      window.removeEventListener('hashchange', onHashChange);
      if (backUnlockTimerRef.current !== null) {
        window.clearTimeout(backUnlockTimerRef.current);
      }
    };
  }, []);

  const navigateTo = (next: AppRoute, direction: 'push' | 'pop' = 'push') => {
    if (route.name === 'tabs' && next.name === 'tabs' && route.tab === next.tab) {
      return;
    }
    const currentHash = routeToHash(route);
    scrollPositionsRef.current.set(currentHash, getEffectiveScrollY());
    if (next.name === 'tabs') {
      setReturnTab(next.tab);
    }
    const targetHash = routeToHash(next);
    const isTabSwitch = route.name === 'tabs' && next.name === 'tabs';
    if (isTabSwitch) {
      scrollPositionsRef.current.delete(targetHash);
      if (window.location.hash !== targetHash) {
        window.history.replaceState(null, '', targetHash);
      }
      const stack = routeStackRef.current;
      if (stack.length > 0) {
        stack[stack.length - 1] = targetHash;
      } else {
        stack.push(targetHash);
      }
      setNavAnim(TAB_ORDER[next.tab] > TAB_ORDER[route.tab] ? 'tab-right' : 'tab-left');
      setRoute(next);
      window.scrollTo({ top: 0 });
      window.dispatchEvent(new CustomEvent('cv-route-change'));
      return;
    }

    scrollPositionsRef.current.delete(targetHash);
    if (direction === 'pop') {
      if (window.location.hash !== targetHash) {
        window.history.replaceState(null, '', targetHash);
      }
      routeStackRef.current = [targetHash];
      setNavAnim('pop');
      setRoute(next);
      window.scrollTo({ top: 0 });
      window.dispatchEvent(new CustomEvent('cv-route-change'));
      return;
    }

    if (window.location.hash !== targetHash) {
      const stack = routeStackRef.current;
      if (stack[stack.length - 1] !== targetHash) {
        stack.push(targetHash);
      }
      pendingNavDirectionRef.current = 'forward';
      pendingSkipHashRef.current += 1;
      window.location.hash = targetHash;
    }
    setNavAnim(direction);
    setRoute(next);
    window.scrollTo({ top: 0 });
  };

  const goBack = (fallback: AppRoute) => {
    if (navigatingBackRef.current) return;
    if (routeStackRef.current.length > 1) {
      navigatingBackRef.current = true;
      pendingNavDirectionRef.current = 'back';
      routeStackRef.current.pop();
      pendingSkipHashRef.current += 1;
      if (backUnlockTimerRef.current !== null) {
        window.clearTimeout(backUnlockTimerRef.current);
      }
      backUnlockTimerRef.current = window.setTimeout(() => {
        navigatingBackRef.current = false;
        backUnlockTimerRef.current = null;
      }, 300);
      window.history.back();
      return;
    }
    navigateTo(fallback, 'pop');
  };

  const isDarkTheme =
    settings.themeMode === 'SYSTEM' ? systemDark : settings.themeMode !== 'LIGHT';

  const shiftsByDate = useMemo(() => {
    const map = new Map<string, ShiftWithDetails[]>();
    for (const s of shifts) {
      const list = map.get(s.shift.dateIso);
      if (list) list.push(s);
      else map.set(s.shift.dateIso, [s]);
    }
    return map;
  }, [shifts]);

  const nextShift = useMemo(
    () => resolveCurrentOrNextShift(nowMs, todayIso, settings.squadNumber, shiftsByDate),
    [nowMs, todayIso, settings.squadNumber, shiftsByDate]
  );

  const nextAssistenza = useMemo(
    () => computeNextAssistenza(nowMs, shifts),
    [nowMs, shifts]
  );

  const homeStats = useMemo(
    () => computeStatsForHomePeriod(shifts, customEq, settings.homeSummaryPeriod, todayIso),
    [shifts, customEq, settings.homeSummaryPeriod, todayIso]
  );

  const tppProgress = useMemo(() => {
    return computeTppProgress(
      shifts,
      settings.tppExtraHours,
      settings.tppStartDateIso,
      nowMs,
      todayIso
    );
  }, [
    shifts,
    settings.tppExtraHours,
    settings.tppStartDateIso,
    nowMs,
    todayIso,
  ]);

  const activeShiftBundle = useMemo(() => {
    if (route.name !== 'shift' && route.name !== 'intervention') return null;
    return shifts.find((s) => s.shift.id === route.shiftId) ?? null;
  }, [route, shifts]);

  const editingIntervention = useMemo<InterventionEntity | null>(() => {
    if (route.name !== 'intervention' || route.interventionId === null || !activeShiftBundle) {
      return null;
    }
    return activeShiftBundle.interventions.find((iv) => iv.id === route.interventionId) ?? null;
  }, [route, activeShiftBundle]);

  if (!isSettingsLoaded) {
    return (
      <div
        className="min-h-dvh flex items-center justify-center"
        style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-surface-variant)' }}
      >
        <span className="text-sm font-medium">Caricamento...</span>
      </div>
    );
  }

  if (!settings.onboardingCompleted) {
    return (
      <OnboardingScreen
        todayIso={todayIso}
        isDarkTheme={isDarkTheme}
        onComplete={async (name, squad, role, organizationName) => {
          await completeOnboarding(name, squad, role, organizationName);
          window.scrollTo({ top: 0 });
        }}
        onImportBackup={importFullBackupJson}
        onImportedSuccess={() => navigateTo({ name: 'tabs', tab: 'home' }, 'pop')}
      />
    );
  }

  if (!settings.tutorialCompleted) {
    return (
      <TutorialScreen
        settings={settings}
        isDarkTheme={isDarkTheme}
        onComplete={async () => {
          await completeTutorial();
          navigateTo({ name: 'tabs', tab: 'home' }, 'pop');
        }}
      />
    );
  }

  const handleOpenOrCreateScheduled = (
    dateIso: string,
    kind: Parameters<typeof openOrCreateScheduledShift>[0]['kind'],
    startTime: string,
    endTime: string
  ) => {
    if (inFlightActionRef.current) return;
    inFlightActionRef.current = true;
    void openOrCreateScheduledShift({ dateIso, kind, startTime, endTime })
      .then((id) => {
        navigateTo({ name: 'shift', shiftId: id });
      })
      .catch(() => {})
      .finally(() => {
        inFlightActionRef.current = false;
      });
  };

  const routeAnimClass = navAnimClass(navAnim);
  const routeKey = routeToHash(route);

  if (route.name === 'codici') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <CodiciReferenceScreen onBack={() => goBack({ name: 'tabs', tab: 'home' })} />
      </div>
    );
  }

  if (route.name === 'settings') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <SettingsScreen
          settings={settings}
          allShifts={shifts}
          walletCards={walletCards}
          gearState={gearState}
          backupMeta={backupMeta}
          pwaInstall={pwaInstall}
          todayIso={todayIso}
          isDarkTheme={isDarkTheme}
          onBack={() => goBack({ name: 'tabs', tab: 'home' })}
          onOpenProfile={() => navigateTo({ name: 'profile' })}
          onOpenWallet={() => navigateTo({ name: 'wallet' })}
          onOpenGearTracker={() => navigateTo({ name: 'gear' })}
          onOpenInfo={() => navigateTo({ name: 'info' })}
        />
      </div>
    );
  }

  if (route.name === 'profile') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <ProfileScreen
          settings={settings}
          allShifts={shifts}
          tppProgress={tppProgress}
          onBack={() => goBack({ name: 'settings' })}
          onOpenTpp={() => navigateTo({ name: 'tpp' })}
        />
      </div>
    );
  }

  if (route.name === 'tpp') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <TppScreen
          allShifts={shifts}
          customEquipment={customEq}
          settings={settings}
          tppProgress={tppProgress}
          todayIso={todayIso}
          nowMs={nowMs}
          isDarkTheme={isDarkTheme}
          onBack={() => goBack({ name: 'tabs', tab: 'home' })}
          onOpenShift={(shiftId) => navigateTo({ name: 'shift', shiftId })}
          onUpdateTppConfig={async (extraHours, startDateIso) => {
            await updateTppConfig(extraHours, startDateIso);
          }}
          onSaveTppEvaluation={async (shiftId, evaluation, photoDataUrl) => {
            await saveShiftTppEvaluation(shiftId, evaluation, photoDataUrl);
          }}
        />
      </div>
    );
  }

  if (route.name === 'wallet') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <WalletScreen
          cards={walletCards}
          expiryLeadDays={settings.expiryNotifyDays}
          todayIso={todayIso}
          onBack={() => goBack({ name: 'settings' })}
          onSaveCard={async (card) => {
            await saveWalletCard(card);
          }}
          onDeleteCard={(id) => safeFire(deleteWalletCard(id))}
        />
      </div>
    );
  }

  if (route.name === 'gear') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <GearTrackerScreen
          state={gearState}
          onBack={() => goBack({ name: 'settings' })}
          onToggleChecklistItem={(id) => safeFire(gearActions.toggleChecklistItem(id))}
          onResetChecklist={(mark) => safeFire(gearActions.resetChecklist(mark))}
          onSaveChecklistItem={(id, label, linked) =>
            safeFire(gearActions.saveChecklistItem(id, label, linked))
          }
          onDeleteChecklistItem={(id) => safeFire(gearActions.deleteChecklistItem(id))}
          onIncrementDpiWash={(id) => safeFire(gearActions.incrementDpiWash(id))}
          onDecrementDpiWash={(id) => safeFire(gearActions.decrementDpiWash(id))}
          onToggleDpiNeedsMaintenance={(id) => safeFire(gearActions.toggleDpiNeedsMaintenance(id))}
          onSaveDpiItem={(p) => safeFire(gearActions.saveDpiItem(p))}
          onDeleteDpiItem={(id) => safeFire(gearActions.deleteDpiItem(id))}
        />
      </div>
    );
  }

  if (route.name === 'info') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <InfoScreen onBack={() => goBack({ name: 'settings' })} />
      </div>
    );
  }

  if (route.name === 'shift') {
    return (
      <div key={routeKey} className={routeAnimClass}>
        <ShiftDetailScreen
          key={route.shiftId}
          bundle={activeShiftBundle}
          settings={settings}
          tppProgress={tppProgress}
          customEquipment={customEq}
          todayIso={todayIso}
          isDarkTheme={isDarkTheme}
          isLoading={!isShiftsLoaded}
          onBack={() => goBack({ name: 'tabs', tab: returnTab })}
          onUpdateShift={(s) => safeFire(updateShift(s))}
          onUpdateAssistenza={async (shift, existingStation, postazione, eventName, location) => {
            await updateAssistenzaStation({
              shift,
              existingStation,
              postazione,
              eventName,
              location,
            });
          }}
          onDeleteShift={async (shiftId) => {
            await deleteShift(shiftId);
            goBack({ name: 'tabs', tab: returnTab });
          }}
          onAddPresetStation={(preset) =>
            safeFire(
              addPresetStation({
                shiftId: route.shiftId,
                preset,
                startTime: '',
                endTime: '',
                checklistDone: false,
              })
            )
          }
          onToggleStationChecklist={(st) => safeFire(toggleStationChecklist(st))}
          onDeleteStation={(st) => safeFire(deleteStation(st))}
          onNewIntervention={() =>
            navigateTo({ name: 'intervention', shiftId: route.shiftId, interventionId: null })
          }
          onAddSecondaryTrip={() => {
            if (secondaryTripInFlightRef.current) return;
            secondaryTripInFlightRef.current = true;
            void addSecondaryTrip(route.shiftId)
              .catch(() => {})
              .finally(() => {
                secondaryTripInFlightRef.current = false;
              });
          }}
          onEditIntervention={(ivId) =>
            navigateTo({ name: 'intervention', shiftId: route.shiftId, interventionId: ivId })
          }
          onDeleteIntervention={(ivId) => safeFire(deleteIntervention(ivId))}
          onSaveTppEvaluation={async (shiftId, evaluation, photoDataUrl) => {
            await saveShiftTppEvaluation(shiftId, evaluation, photoDataUrl);
          }}
        />
      </div>
    );
  }

  if (route.name === 'intervention') {
    if (!isShiftsLoaded) {
      return (
        <div
          className="min-h-dvh flex items-center justify-center"
          style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-surface-variant)' }}
        >
          <span className="text-sm font-medium">Caricamento intervento...</span>
        </div>
      );
    }

    const missingShift = activeShiftBundle === null;
    const missingIntervention = route.interventionId !== null && editingIntervention === null;
    if (missingShift || missingIntervention) {
      return (
        <div key={routeKey} className={`min-h-dvh max-w-lg mx-auto ${routeAnimClass}`}>
          <CvCompactTopBar
            backLabel="Indietro"
            title="Intervento"
            onBack={() => goBack({ name: 'tabs', tab: returnTab })}
          />
          <div className="p-4 space-y-3">
            <p className="text-sm" style={{ color: 'var(--cv-on-surface-variant)' }}>
              {missingShift ? 'Guardia non trovata.' : 'Intervento non trovato.'}
            </p>
            <button
              type="button"
              onClick={() =>
                goBack(
                  missingShift
                    ? { name: 'tabs', tab: returnTab }
                    : { name: 'shift', shiftId: route.shiftId }
                )
              }
              className="px-4 py-2 rounded-xl text-xs font-semibold"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              Torna indietro
            </button>
          </div>
        </div>
      );
    }

    return (
      <div key={routeKey} className={routeAnimClass}>
        <InterventionFormScreen
          key={`${route.shiftId}-${route.interventionId ?? 'new'}`}
          shiftId={route.shiftId}
          existingIntervention={editingIntervention}
          shiftBundle={activeShiftBundle}
          customEquipment={customEq}
          onBack={() => goBack({ name: 'shift', shiftId: route.shiftId })}
          onSave={async (iv) => {
            await saveIntervention(iv);
            goBack({ name: 'shift', shiftId: route.shiftId });
          }}
        />
      </div>
    );
  }

  const activeTab = route.tab;
  const showBackupReminder = shouldShowBackupReminder(
    shifts.length,
    walletCards.length,
    backupMeta,
    todayIso
  );
  const showInstallBanner = !installBannerDismissed && pwaInstall.canOfferInstall;

  const handleQuickBackupDownload = () => {
    if (backupDownloadingRef.current) return;
    backupDownloadingRef.current = true;
    setBackupDownloading(true);
    void exportFullBackupJson()
      .then(async (raw) => {
        const blob = new Blob([raw], { type: 'application/json' });
        const status = await shareOrDownloadBlob({
          blob,
          filename: `diario_cv_torino_${todayIso}.json`,
          mimeType: 'application/json',
          title: `Backup Diario ${settings.organizationName}`,
        });
        if (status === 'shared' || status === 'downloaded') {
          await markBackupCompletedNow();
          clearBackupReminderSnooze();
          setBackupSnoozeTick((n) => n + 1);
        }
      })
      .catch(() => {
      })
      .finally(() => {
        backupDownloadingRef.current = false;
        setBackupDownloading(false);
      });
  };

  const homeTopNotice =
    showInstallBanner || showBackupReminder ? (
      <div className="space-y-2.5">
        {showInstallBanner && (
          <InstallAppBanner
            install={pwaInstall}
            onDismiss={() => setInstallBannerDismissed(true)}
          />
        )}
        {showBackupReminder && (
          <BackupReminderBanner
            shiftsSinceLastBackup={backupMeta.shiftsSinceLastBackup}
            hasPreviousBackup={Boolean(backupMeta.lastBackupAtIso)}
            busy={backupDownloading}
            onDownloadNow={handleQuickBackupDownload}
            onDismiss={() => {
              snoozeBackupReminder(todayIso);
              setBackupSnoozeTick((n) => n + 1);
            }}
          />
        )}
      </div>
    ) : null;

  return (
    <div
      className="min-h-dvh"
      style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
    >
      <div key={activeTab} className={routeAnimClass}>
        {activeTab === 'home' && (
          <HomeScreen
            settings={settings}
            shiftsByDate={shiftsByDate}
            todayIso={todayIso}
            nextShift={nextShift}
            nextAssistenza={nextAssistenza}
            stats={homeStats}
            tppProgress={tppProgress}
            isDarkTheme={isDarkTheme}
            topNotice={homeTopNotice}
            onToggleDarkTheme={() => safeFire(updateThemeMode(isDarkTheme ? 'LIGHT' : 'DARK'))}
            onOpenSavedShift={(id) => navigateTo({ name: 'shift', shiftId: id })}
            onQuickAddIntervention={(shiftId) =>
              navigateTo({ name: 'intervention', shiftId, interventionId: null })
            }
            onQuickAddSecondaryTrip={(shiftId) => {
              if (secondaryTripInFlightRef.current) return;
              secondaryTripInFlightRef.current = true;
              void addSecondaryTrip(shiftId)
                .catch(() => {})
                .finally(() => {
                  secondaryTripInFlightRef.current = false;
                });
            }}
            onOpenOrCreateScheduled={handleOpenOrCreateScheduled}
            onOpenCodiciReference={() => navigateTo({ name: 'codici' })}
            onOpenStats={() => navigateTo({ name: 'tabs', tab: 'stats' })}
            onOpenSettings={() => navigateTo({ name: 'settings' })}
            onOpenTpp={() => navigateTo({ name: 'tpp' })}
          />
        )}

        {activeTab === 'calendar' && (
          <CalendarScreen
            squadNumber={settings.squadNumber}
            shiftsByDate={shiftsByDate}
            todayIso={todayIso}
            isDarkTheme={isDarkTheme}
            currentMonth={calendarMonth}
            onChangeMonth={setCalendarMonth}
            selectedDate={calendarSelectedDate}
            onChangeSelectedDate={setCalendarSelectedDate}
            onOpenSavedShift={(id) => navigateTo({ name: 'shift', shiftId: id })}
            onOpenOrCreateScheduled={handleOpenOrCreateScheduled}
            onCreateExtraShift={async (dateIso, kind, startTime, endTime, supportSquad) => {
              if (inFlightActionRef.current) {
                throw new Error('Operazione già in corso.');
              }
              inFlightActionRef.current = true;
              try {
                const id = await createShift({ dateIso, kind, startTime, endTime, supportSquad });
                navigateTo({ name: 'shift', shiftId: id });
              } finally {
                inFlightActionRef.current = false;
              }
            }}
            onCreateAssistenza={async (
              dateIso,
              eventName,
              location,
              postazione,
              startTime,
              endTime
            ) => {
              if (inFlightActionRef.current) {
                throw new Error('Operazione già in corso.');
              }
              inFlightActionRef.current = true;
              try {
                const id = await createAssistenza({
                  dateIso,
                  eventName,
                  location,
                  postazione,
                  startTime,
                  endTime,
                });
                navigateTo({ name: 'shift', shiftId: id });
              } finally {
                inFlightActionRef.current = false;
              }
            }}
            onMarkNightSkipped={(dateIso, kind, startTime, endTime) =>
              safeFire(markScheduledNightSkipped({ dateIso, kind, startTime, endTime }))
            }
            onClearSkippedShift={(shift, hasDetails) =>
              safeFire(clearSkippedShift(shift, hasDetails))
            }
          />
        )}

        {activeTab === 'stats' && (
          <StatsScreen
            allShifts={shifts}
            customEquipment={customEq}
            settings={settings}
            tppProgress={tppProgress}
            todayIso={todayIso}
            isDarkTheme={isDarkTheme}
            selectedPeriod={statsPeriod}
            onChangePeriod={setStatsPeriod}
            selectedYear={statsYear}
            onChangeYear={setStatsYear}
            selectedMonth={statsMonth}
            onChangeMonth={setStatsMonth}
          />
        )}
      </div>

      <CvBottomBar
        activeTab={activeTab}
        onSelectTab={(tab) => navigateTo({ name: 'tabs', tab })}
      />
    </div>
  );
}
