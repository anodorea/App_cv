import { useLiveQuery } from 'dexie-react-hooks';
import { useEffect, useMemo, useRef, useState } from 'react';
import { exportFullBackupJson, importFullBackupJson } from './data/backup/backupManager.ts';
import {
  addPresetStation,
  addSecondaryTrip,
  clearSkippedShift,
  completeOnboarding,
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
  markScheduledNightSkipped,
  openOrCreateScheduledShift,
  saveIntervention,
  saveWalletCard,
  syncThemeToLocalStorage,
  toggleStationChecklist,
  updateAssistenzaStation,
  updateShift,
  updateThemeMode,
} from './data/db/cvRepository.ts';
import { triggerBlobDownload } from './data/export/reportShareIO.ts';
import { defaultGearState } from './data/gear/gearTracker.ts';
import {
  type InterventionEntity,
  type ShiftWithDetails,
  type StatsPeriod,
  type WalletCardEntity,
} from './data/models.ts';
import { parseIsoDate } from './data/schedule/dateUtils.ts';
import { resolveCurrentOrNextShift } from './data/schedule/nextShiftResolver.ts';
import {
  computeNextAssistenza,
  computeStatsForHomePeriod,
  computeTppProgress,
} from './data/stats/statsEngine.ts';
import { useLiveClock } from './hooks/useLiveClock.ts';
import {
  BackupReminderBanner,
  shouldShowBackupReminder,
} from './ui/components/BackupReminderBanner.tsx';
import { CvBottomBar, CvCompactTopBar, type MainTabKey } from './ui/components/CvComponents.tsx';
import {
  IosInstallBanner,
  shouldShowIosInstallBanner,
} from './ui/components/IosInstallBanner.tsx';
import { CalendarScreen } from './ui/screens/CalendarScreen.tsx';
import { CodiciReferenceScreen } from './ui/screens/CodiciReferenceScreen.tsx';
import { GearTrackerScreen } from './ui/screens/GearTrackerScreen.tsx';
import { HomeScreen } from './ui/screens/HomeScreen.tsx';
import { InfoScreen } from './ui/screens/InfoScreen.tsx';
import { InterventionFormScreen } from './ui/screens/InterventionFormScreen.tsx';
import { OnboardingScreen } from './ui/screens/OnboardingScreen.tsx';
import { SettingsScreen } from './ui/screens/SettingsScreen.tsx';
import { ShiftDetailScreen } from './ui/screens/ShiftDetailScreen.tsx';
import { StatsScreen } from './ui/screens/StatsScreen.tsx';
import { WalletScreen } from './ui/screens/WalletScreen.tsx';

type AppRoute =
  | { name: 'tabs'; tab: MainTabKey }
  | { name: 'codici' }
  | { name: 'settings' }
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

  // Lifted tab filter/selection state preserved across shift detail navigation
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
  const [returnTab, setReturnTab] = useState<MainTabKey>(() => {
    const initial = parseHashToRoute(window.location.hash);
    return initial.name === 'tabs' ? initial.tab : 'home';
  });
  const routeStackRef = useRef<string[]>([routeToHash(parseHashToRoute(window.location.hash))]);
  const skipHashSyncRef = useRef(false);
  const inFlightActionRef = useRef(false);

  const [backupBannerDismissed, setBackupBannerDismissed] = useState(false);
  const [iosBannerDismissed, setIosBannerDismissed] = useState(
    () => !shouldShowIosInstallBanner()
  );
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
    syncThemeToLocalStorage(settings.themeMode);
  }, [isSettingsLoaded, settings.themeMode, systemDark]);

  useEffect(() => {
    const onHashChange = () => {
      const next = parseHashToRoute(window.location.hash);
      const nextHash = routeToHash(next);
      if (next.name === 'tabs') {
        setReturnTab(next.tab);
      }
      if (skipHashSyncRef.current) {
        skipHashSyncRef.current = false;
      } else {
        const stack = routeStackRef.current;
        if (stack.length >= 2 && stack[stack.length - 2] === nextHash) {
          stack.pop();
        } else if (stack[stack.length - 1] !== nextHash) {
          stack.push(nextHash);
        }
      }
      setRoute(next);
    };
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);

  const navigateTo = (next: AppRoute) => {
    if (next.name === 'tabs') {
      setReturnTab(next.tab);
    }
    const targetHash = routeToHash(next);
    if (window.location.hash !== targetHash) {
      const stack = routeStackRef.current;
      if (stack[stack.length - 1] !== targetHash) {
        stack.push(targetHash);
      }
      skipHashSyncRef.current = true;
      window.location.hash = targetHash;
    }
    setRoute(next);
    window.scrollTo({ top: 0 });
  };

  const goBack = (fallback: AppRoute) => {
    if (routeStackRef.current.length > 1) {
      routeStackRef.current.pop();
      skipHashSyncRef.current = true;
      window.history.back();
      return;
    }
    navigateTo(fallback);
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

  const tppProgress = useMemo(
    () =>
      computeTppProgress(
        shifts,
        settings.tppExtraHours,
        settings.tppStartDateIso,
        nowMs,
        todayIso
      ),
    [shifts, settings.tppExtraHours, settings.tppStartDateIso, nowMs, todayIso]
  );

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
        onComplete={async (name, squad) => {
          await completeOnboarding(name, squad);
          navigateTo({ name: 'tabs', tab: 'home' });
        }}
        onImportBackup={importFullBackupJson}
        onImportedSuccess={() => navigateTo({ name: 'tabs', tab: 'home' })}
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
      .finally(() => {
        inFlightActionRef.current = false;
      });
  };

  if (route.name === 'codici') {
    return (
      <CodiciReferenceScreen onBack={() => goBack({ name: 'tabs', tab: 'home' })} />
    );
  }

  if (route.name === 'settings') {
    return (
      <SettingsScreen
        settings={settings}
        allShifts={shifts}
        customEquipment={customEq}
        walletCards={walletCards}
        gearState={gearState}
        tppProgress={tppProgress}
        backupMeta={backupMeta}
        todayIso={todayIso}
        isDarkTheme={isDarkTheme}
        onBack={() => goBack({ name: 'tabs', tab: 'home' })}
        onOpenWallet={() => navigateTo({ name: 'wallet' })}
        onOpenGearTracker={() => navigateTo({ name: 'gear' })}
        onOpenInfo={() => navigateTo({ name: 'info' })}
      />
    );
  }

  if (route.name === 'wallet') {
    return (
      <WalletScreen
        cards={walletCards}
        expiryLeadDays={settings.expiryNotifyDays}
        todayIso={todayIso}
        onBack={() => goBack({ name: 'settings' })}
        onSaveCard={(card) => void saveWalletCard(card)}
        onDeleteCard={(id) => void deleteWalletCard(id)}
      />
    );
  }

  if (route.name === 'gear') {
    return (
      <GearTrackerScreen
        state={gearState}
        onBack={() => goBack({ name: 'settings' })}
        onToggleChecklistItem={(id) => void gearActions.toggleChecklistItem(id)}
        onResetChecklist={(mark) => void gearActions.resetChecklist(mark)}
        onSaveChecklistItem={(id, label, linked) =>
          void gearActions.saveChecklistItem(id, label, linked)
        }
        onDeleteChecklistItem={(id) => void gearActions.deleteChecklistItem(id)}
        onIncrementDpiWash={(id) => void gearActions.incrementDpiWash(id)}
        onDecrementDpiWash={(id) => void gearActions.decrementDpiWash(id)}
        onToggleDpiNeedsMaintenance={(id) => void gearActions.toggleDpiNeedsMaintenance(id)}
        onSaveDpiItem={(p) => void gearActions.saveDpiItem(p)}
        onDeleteDpiItem={(id) => void gearActions.deleteDpiItem(id)}
      />
    );
  }

  if (route.name === 'info') {
    return <InfoScreen onBack={() => goBack({ name: 'settings' })} />;
  }

  if (route.name === 'shift') {
    return (
      <ShiftDetailScreen
        bundle={activeShiftBundle}
        settings={settings}
        tppProgress={tppProgress}
        customEquipment={customEq}
        todayIso={todayIso}
        isDarkTheme={isDarkTheme}
        isLoading={!isShiftsLoaded}
        onBack={() => goBack({ name: 'tabs', tab: returnTab })}
        onUpdateShift={(s) => void updateShift(s)}
        onUpdateAssistenza={(shift, existingStation, postazione, eventName, location) =>
          void updateAssistenzaStation({
            shift,
            existingStation,
            postazione,
            eventName,
            location,
          })
        }
        onDeleteShift={(shiftId) => {
          void deleteShift(shiftId).then(() => {
            goBack({ name: 'tabs', tab: returnTab });
          });
        }}
        onAddPresetStation={(preset) =>
          void addPresetStation({
            shiftId: route.shiftId,
            preset,
            startTime: '',
            endTime: '',
            checklistDone: false,
          })
        }
        onToggleStationChecklist={(st) => void toggleStationChecklist(st)}
        onDeleteStation={(st) => void deleteStation(st)}
        onNewIntervention={() =>
          navigateTo({ name: 'intervention', shiftId: route.shiftId, interventionId: null })
        }
        onAddSecondaryTrip={() => void addSecondaryTrip(route.shiftId)}
        onEditIntervention={(ivId) =>
          navigateTo({ name: 'intervention', shiftId: route.shiftId, interventionId: ivId })
        }
        onDeleteIntervention={(ivId) => void deleteIntervention(ivId)}
      />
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
        <div className="min-h-dvh max-w-lg mx-auto">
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
      <InterventionFormScreen
        key={`${route.shiftId}-${route.interventionId ?? 'new'}`}
        shiftId={route.shiftId}
        existingIntervention={editingIntervention}
        shiftBundle={activeShiftBundle}
        customEquipment={customEq}
        onBack={() => goBack({ name: 'shift', shiftId: route.shiftId })}
        onSave={(iv) => {
          void saveIntervention(iv).then(() => {
            goBack({ name: 'shift', shiftId: route.shiftId });
          });
        }}
      />
    );
  }

  const activeTab = route.tab;
  const showBackupReminder =
    !backupBannerDismissed && shouldShowBackupReminder(shifts.length, backupMeta, todayIso);
  const showIosInstall = !iosBannerDismissed;

  const handleQuickBackupDownload = () => {
    void exportFullBackupJson()
      .then((raw) => {
        const blob = new Blob([raw], { type: 'application/json' });
        triggerBlobDownload(blob, `diario_cv_torino_${todayIso}.json`);
      })
      .catch(() => {
        // Backup export errors are handled interactively inside Settings
      });
  };

  const homeTopNotice =
    showIosInstall || showBackupReminder ? (
      <div className="space-y-2.5">
        {showIosInstall && <IosInstallBanner onDismiss={() => setIosBannerDismissed(true)} />}
        {showBackupReminder && (
          <BackupReminderBanner
            shiftsSinceLastBackup={backupMeta.shiftsSinceLastBackup}
            onDownloadNow={handleQuickBackupDownload}
            onDismiss={() => setBackupBannerDismissed(true)}
          />
        )}
      </div>
    ) : null;

  return (
    <div
      className="min-h-dvh"
      style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
    >
      {activeTab === 'home' && (
        <HomeScreen
          settings={settings}
          shiftsByDate={shiftsByDate}
          todayIso={todayIso}
          nextShift={nextShift}
          nextAssistenza={nextAssistenza}
          stats={homeStats}
          isDarkTheme={isDarkTheme}
          topNotice={homeTopNotice}
          onToggleDarkTheme={() => void updateThemeMode(isDarkTheme ? 'LIGHT' : 'DARK')}
          onOpenSavedShift={(id) => navigateTo({ name: 'shift', shiftId: id })}
          onQuickAddIntervention={(shiftId) =>
            navigateTo({ name: 'intervention', shiftId, interventionId: null })
          }
          onQuickAddSecondaryTrip={(shiftId) => void addSecondaryTrip(shiftId)}
          onOpenOrCreateScheduled={handleOpenOrCreateScheduled}
          onOpenCodiciReference={() => navigateTo({ name: 'codici' })}
          onOpenStats={() => navigateTo({ name: 'tabs', tab: 'stats' })}
          onOpenSettings={() => navigateTo({ name: 'settings' })}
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
          onCreateExtraShift={(dateIso, kind, startTime, endTime, supportSquad) => {
            if (inFlightActionRef.current) return;
            inFlightActionRef.current = true;
            void createShift({ dateIso, kind, startTime, endTime, supportSquad })
              .then((id) => {
                navigateTo({ name: 'shift', shiftId: id });
              })
              .finally(() => {
                inFlightActionRef.current = false;
              });
          }}
          onCreateAssistenza={(dateIso, eventName, location, postazione, startTime, endTime) => {
            if (inFlightActionRef.current) return;
            inFlightActionRef.current = true;
            void createAssistenza({
              dateIso,
              eventName,
              location,
              postazione,
              startTime,
              endTime,
            })
              .then((id) => {
                navigateTo({ name: 'shift', shiftId: id });
              })
              .finally(() => {
                inFlightActionRef.current = false;
              });
          }}
          onMarkNightSkipped={(dateIso, kind, startTime, endTime) =>
            void markScheduledNightSkipped({ dateIso, kind, startTime, endTime })
          }
          onClearSkippedShift={(shift, hasDetails) =>
            void clearSkippedShift(shift, hasDetails)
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

      <CvBottomBar
        activeTab={activeTab}
        onSelectTab={(tab) => navigateTo({ name: 'tabs', tab })}
      />
    </div>
  );
}
