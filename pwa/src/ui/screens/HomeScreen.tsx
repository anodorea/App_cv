import {
  BookOpen,
  CalendarPlus,
  CheckCircle2,
  Clock,
  MapPin,
  Moon,
  Plus,
  Settings,
  Sun,
} from 'lucide-react';
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { SEVERITY_CODES, severityFromCode } from '../../data/catalog/codici118Catalog.ts';
import { volontarioRoleFromCode } from '../../data/catalog/cvTorinoCatalog.ts';
import { tryExportShiftIcs } from '../../data/export/icsExport.ts';
import {
  getEmergencyInterventions,
  getOrderedStations,
  getSecondaryTrips,
  HOME_SUMMARY_PERIOD_OPTIONS,
  isOnlySecondari,
  resolveDayServiceBuckets,
  type AppSettings,
  type DetailedStatsUi,
  type NextAssistenzaUi,
  type NextShiftUi,
  type ShiftKindCode,
  type ShiftWithDetails,
  type TppProgressUi,
} from '../../data/models.ts';
import { diffDays, parseIsoDate, type HmTime, type IsoDate } from '../../data/schedule/dateUtils.ts';
import { formatDurationMinutes, formatRemainingMinutes } from '../../data/schedule/nextShiftResolver.ts';
import { SHIFT_KIND_LABELS } from '../../data/schedule/shiftScheduleEngine.ts';
import {
  tppFormattedTotal,
  tppOverTargetMinutes,
  tppProgressFraction,
  tppRemainingMinutes,
} from '../../data/stats/statsEngine.ts';
import { ContributionGridCard } from '../components/ContributionGridCard.tsx';
import { ShiftColorBox } from '../components/CvComponents.tsx';
import {
  COLOR_ASSISTENZA_VIOLET,
  COLOR_ASSISTENZA_VIOLET_DARK,
  COLOR_AVANZATA_RED,
  COLOR_BASE_BLUE,
  COLOR_GRAY_SHIFT,
  COLOR_GRAY_SHIFT_DARK,
  COLOR_SECONDARI_GREEN,
  CV_GREEN_SELECTED,
  serviceBucketColor,
  severityColors,
  vehicleColorFromCode,
  VIOLET_BADGE_DARK,
  VIOLET_CONTAINER_DARK,
  VIOLET_CONTAINER_LIGHT,
  VIOLET_ON_BADGE_DARK,
  VIOLET_ON_CONTAINER_DARK,
  VIOLET_ON_CONTAINER_LIGHT,
} from '../themeColors.ts';

const WEEKDAYS_FULL_IT = [
  'Lunedì',
  'Martedì',
  'Mercoledì',
  'Giovedì',
  'Venerdì',
  'Sabato',
  'Domenica',
];

const MONTHS_FULL_IT = [
  'Gennaio',
  'Febbraio',
  'Marzo',
  'Aprile',
  'Maggio',
  'Giugno',
  'Luglio',
  'Agosto',
  'Settembre',
  'Ottobre',
  'Novembre',
  'Dicembre',
];

function formatLongDateIt(dateIso: IsoDate): string {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  const d = new Date(Date.UTC(p.year, p.month - 1, p.day));
  const wd = d.getUTCDay() === 0 ? 7 : d.getUTCDay();
  const wdName = WEEKDAYS_FULL_IT[wd - 1] ?? '';
  const monName = MONTHS_FULL_IT[p.month - 1] ?? '';
  const dayPad = p.day < 10 ? `0${p.day}` : `${p.day}`;
  return `${wdName} ${dayPad} ${monName} ${p.year}`;
}

export function HomeScreen({
  settings,
  shiftsByDate,
  todayIso,
  nextShift,
  nextAssistenza,
  stats,
  tppProgress,
  isDarkTheme,
  topNotice,
  onToggleDarkTheme,
  onOpenSavedShift,
  onQuickAddIntervention,
  onQuickAddSecondaryTrip,
  onOpenOrCreateScheduled,
  onOpenCodiciReference,
  onOpenStats,
  onOpenSettings,
  onOpenTpp,
}: {
  settings: AppSettings;
  shiftsByDate: Map<IsoDate, ShiftWithDetails[]>;
  todayIso: IsoDate;
  nextShift: NextShiftUi | null;
  nextAssistenza: NextAssistenzaUi | null;
  stats: DetailedStatsUi;
  tppProgress: TppProgressUi;
  isDarkTheme: boolean;
  topNotice?: ReactNode;
  onToggleDarkTheme: () => void;
  onOpenSavedShift: (shiftId: number) => void;
  onQuickAddIntervention: (shiftId: number) => void;
  onQuickAddSecondaryTrip: (shiftId: number) => void;
  onOpenOrCreateScheduled: (
    dateIso: IsoDate,
    kind: ShiftKindCode,
    startTime: HmTime,
    endTime: HmTime
  ) => void;
  onOpenCodiciReference: () => void;
  onOpenStats: () => void;
  onOpenSettings: () => void;
  onOpenTpp: () => void;
}) {
  const carouselRef = useRef<HTMLDivElement | null>(null);
  const [activeSlide, setActiveSlide] = useState(0);

  useEffect(() => {
    if (!nextAssistenza && activeSlide !== 0) {
      setActiveSlide(0);
    }
  }, [nextAssistenza, activeSlide]);

  const greeting = settings.userName.trim() ? `Ciao ${settings.userName.trim()}` : 'Ciao';
  const isInGuardiaNow = nextShift?.isInProgress === true;

  const exportNextShiftIcs = () => {
    if (!nextShift) return;
    const bundle: ShiftWithDetails = nextShift.savedShift ?? {
      shift: {
        dateIso: nextShift.dateIso,
        kind: nextShift.kind,
        startTime: nextShift.startTime,
        endTime: nextShift.endTime,
        role: settings.defaultRole,
        status: 'PROGRAMMATA',
        supportSquad: '',
        notes: '',
      },
      stations: [],
      interventions: [],
    };
    tryExportShiftIcs(bundle, settings.preShiftNotifyMinutes, `guardia_${nextShift.dateIso}.ics`);
  };

  const exportNextAssistenzaIcs = () => {
    if (!nextAssistenza) return;
    const saved =
      (shiftsByDate.get(nextAssistenza.dateIso) ?? []).find(
        (s) => s.shift.id === nextAssistenza.shiftId
      ) ?? null;
    const bundle: ShiftWithDetails = saved ?? {
      shift: {
        id: nextAssistenza.shiftId,
        dateIso: nextAssistenza.dateIso,
        kind: 'ASSISTENZA',
        startTime: nextAssistenza.startTime,
        endTime: nextAssistenza.endTime,
        role: settings.defaultRole,
        status: 'PROGRAMMATA',
        supportSquad: nextAssistenza.eventName,
        notes: '',
      },
      stations: nextAssistenza.stationCode
        ? [
            {
              shiftId: nextAssistenza.shiftId,
              stationCode: nextAssistenza.stationCode,
              vehicleType: 'ASSISTENZA',
              location: nextAssistenza.location,
              startTime: '',
              endTime: '',
              checklistDone: false,
              sortOrder: 0,
            },
          ]
        : [],
      interventions: [],
    };
    tryExportShiftIcs(
      bundle,
      settings.preShiftNotifyMinutes,
      `assistenza_${nextAssistenza.dateIso}.ics`
    );
  };

  const handleOpenNextShift = () => {
    if (!nextShift) return;
    if (nextShift.savedShift?.shift.id !== undefined) {
      onOpenSavedShift(nextShift.savedShift.shift.id);
    } else {
      onOpenOrCreateScheduled(
        nextShift.dateIso,
        nextShift.kind,
        nextShift.startTime,
        nextShift.endTime
      );
    }
  };

  const scrollToSlide = (idx: number) => {
    const el = carouselRef.current;
    if (!el) return;
    const children = Array.from(el.children) as HTMLElement[];
    const origin = children[0]?.offsetLeft ?? 0;
    const child = children[idx];
    const targetLeft = child ? child.offsetLeft - origin : idx * el.clientWidth;
    el.scrollTo({ left: targetLeft, behavior: 'smooth' });
    setActiveSlide(idx);
  };

  const summaryPeriodLabel =
    HOME_SUMMARY_PERIOD_OPTIONS.find((o) => o.code === settings.homeSummaryPeriod)?.label ??
    'Totale';

  const summarySection = (
    <div className="space-y-4">
      <ContributionGridCard
        shiftsByDate={shiftsByDate}
        squadNumber={settings.squadNumber}
        period={settings.homeSummaryPeriod}
        isDarkTheme={isDarkTheme}
        todayIso={todayIso}
        onOpenSavedShift={onOpenSavedShift}
        onOpenOrCreateScheduled={onOpenOrCreateScheduled}
      />

      <div className="grid grid-cols-2 gap-2.5">
        <button
          type="button"
          onClick={onOpenStats}
          className="text-left rounded-2xl p-3.5 border transition-transform active:scale-[0.98]"
          style={{
            backgroundColor: 'var(--cv-surface)',
            borderColor: 'var(--cv-border)',
          }}
        >
          <p className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Basi vs Avanzate
          </p>
          <p className="text-2xl font-bold mt-0.5 tabular-nums">
            <span style={{ color: COLOR_BASE_BLUE }}>{stats.baseCount}</span>
            <span className="mx-1">/</span>
            <span style={{ color: COLOR_AVANZATA_RED }}>{stats.avanzataCount}</span>
          </p>
          <p className="text-[11px] mt-0.5" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {stats.secondariCount > 0
              ? `${stats.secondariCount} secondari • ${summaryPeriodLabel}`
              : summaryPeriodLabel}
          </p>
        </button>

        <button
          type="button"
          onClick={onOpenStats}
          className="text-left rounded-2xl p-3.5 border transition-transform active:scale-[0.98]"
          style={{
            backgroundColor: 'var(--cv-surface)',
            borderColor: 'var(--cv-border)',
          }}
        >
          <p className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Interventi 118
          </p>
          <p className="text-2xl font-bold mt-0.5 tabular-nums">{stats.totalInterventions}</p>
          <p className="text-[11px] mt-0.5" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {summaryPeriodLabel}
          </p>
        </button>
      </div>
    </div>
  );

  const codiciTile = (
    <button
      type="button"
      onClick={onOpenCodiciReference}
      className="w-full text-left rounded-2xl p-3.5 border flex items-center gap-3 transition-transform active:scale-[0.99]"
      style={{
        backgroundColor: 'var(--cv-surface)',
        borderColor: 'var(--cv-border)',
      }}
    >
      <BookOpen size={22} style={{ color: 'var(--cv-primary)' }} className="shrink-0" />
      <div className="flex-1 min-w-0">
        <p className="text-sm font-semibold">Tabella Codici &amp; Prestazioni 118</p>
        <p className="text-xs leading-snug mt-0.5" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Patologie (Tab. A/B), prestazioni, dinamiche, località e parametri vitali →
        </p>
      </div>
    </button>
  );

  const isTppRole = volontarioRoleFromCode(settings.defaultRole).code === 'TPP';
  const tppFrac = tppProgressFraction(tppProgress);
  const tppRem = tppRemainingMinutes(tppProgress);
  const tppOver = tppOverTargetMinutes(tppProgress);
  const tppExtraNote = settings.tppExtraHours > 0 ? ` + ${settings.tppExtraHours}h pregresse` : '';
  const tppStatusText =
    tppOver > 0
      ? `Minimo 100h superato (+${formatDurationMinutes(tppOver)})`
      : tppRem === 0
        ? 'Minimo 100h raggiunto ✓'
        : `Mancano ${formatDurationMinutes(tppRem)}`;

  const tppTile = isTppRole ? (
    <button
      type="button"
      onClick={onOpenTpp}
      className="w-full text-left rounded-2xl p-3.5 border space-y-2 transition-transform active:scale-[0.99]"
      style={{
        backgroundColor: 'var(--cv-surface)',
        borderColor: 'var(--cv-border)',
      }}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-sm font-semibold">Tirocinio TPP</span>
        <span className="text-xs font-bold tabular-nums" style={{ color: 'var(--cv-primary)' }}>
          {tppFormattedTotal(tppProgress)} / {tppProgress.targetHours}h
        </span>
      </div>
      <div
        className="w-full h-2 rounded-full overflow-hidden"
        style={{ backgroundColor: 'rgba(128,128,128,0.22)' }}
      >
        <div
          className="h-full rounded-full transition-all"
          style={{ width: `${tppFrac * 100}%`, backgroundColor: CV_GREEN_SELECTED }}
        />
      </div>
      <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
        {tppProgress.countedShifts} guardie{tppExtraNote} • {tppStatusText}
      </p>
    </button>
  ) : null;

  return (
    <div className="max-w-lg mx-auto px-4 safe-top-pad safe-bottom-tabbar space-y-4">
      <header className="flex items-center justify-between gap-2 pt-1">
        <div>
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-primary)' }}>
            Croce Verde Torino
          </p>
          <h1 className="text-2xl font-bold tracking-tight">{greeting}</h1>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onToggleDarkTheme}
            className="w-10 h-10 rounded-full flex items-center justify-center transition-transform active:scale-90"
            style={{
              backgroundColor: 'var(--cv-surface-variant)',
              color: 'var(--cv-on-surface)',
            }}
            aria-label="Cambia tema chiaro/scuro"
          >
            {isDarkTheme ? <Sun size={19} /> : <Moon size={19} />}
          </button>
          <button
            type="button"
            onClick={onOpenSettings}
            className={
              settings.profilePhotoDataUrl
                ? 'w-10 h-10 rounded-full overflow-hidden border transition-transform active:scale-90'
                : 'w-10 h-10 rounded-full flex items-center justify-center transition-transform active:scale-90'
            }
            style={{
              backgroundColor: 'var(--cv-surface-variant)',
              color: 'var(--cv-on-surface)',
              borderColor: 'var(--cv-border)',
            }}
            aria-label="Impostazioni"
          >
            {settings.profilePhotoDataUrl ? (
              <img
                src={settings.profilePhotoDataUrl}
                alt="Impostazioni"
                className="w-full h-full object-cover"
              />
            ) : (
              <Settings size={19} />
            )}
          </button>
        </div>
      </header>

      {topNotice}

      {nextShift && nextAssistenza ? (
        <div className="space-y-2">
          <div
            ref={carouselRef}
            onScroll={() => {
              const el = carouselRef.current;
              if (!el) return;
              const children = Array.from(el.children) as HTMLElement[];
              if (children.length < 2) return;
              const origin = children[0].offsetLeft;
              let closest = 0;
              let minDist = Math.abs(el.scrollLeft - (children[0].offsetLeft - origin));
              for (let i = 1; i < children.length; i++) {
                const dist = Math.abs(el.scrollLeft - (children[i].offsetLeft - origin));
                if (dist < minDist) {
                  minDist = dist;
                  closest = i;
                }
              }
              if (closest !== activeSlide) setActiveSlide(closest);
            }}
            className="relative flex gap-3 overflow-x-auto snap-x snap-mandatory scrollbar-none overscroll-x-contain items-stretch"
          >
            <div className="w-full shrink-0 snap-center flex">
              <NextShiftCard
                nextShift={nextShift}
                todayIso={todayIso}
                onClickOpen={handleOpenNextShift}
                onExportIcs={exportNextShiftIcs}
                onClickQuickAdd={() => {
                  const id = nextShift.savedShift?.shift.id;
                  if (id !== undefined) onQuickAddIntervention(id);
                }}
                onClickQuickAddSecondary={() => {
                  const id = nextShift.savedShift?.shift.id;
                  if (id !== undefined) onQuickAddSecondaryTrip(id);
                }}
              />
            </div>
            <div className="w-full shrink-0 snap-center flex">
              <NextAssistenzaCard
                nextAssistenza={nextAssistenza}
                todayIso={todayIso}
                isDarkTheme={isDarkTheme}
                onClickOpen={() => onOpenSavedShift(nextAssistenza.shiftId)}
                onExportIcs={exportNextAssistenzaIcs}
              />
            </div>
          </div>

          <div className="flex items-center justify-center gap-1">
            {[0, 1].map((idx) => {
              const active = activeSlide === idx;
              const dotColor =
                idx === 0
                  ? 'var(--cv-primary)'
                  : isDarkTheme
                    ? VIOLET_BADGE_DARK
                    : COLOR_ASSISTENZA_VIOLET;
              return (
                <button
                  key={idx}
                  type="button"
                  onClick={() => scrollToSlide(idx)}
                  aria-label={idx === 0 ? 'Prossima guardia' : 'Prossima assistenza'}
                  className="min-w-[36px] min-h-[36px] flex items-center justify-center rounded-full"
                >
                  <span
                    className="rounded-full transition-all block"
                    style={{
                      width: active ? 8 : 6,
                      height: active ? 8 : 6,
                      backgroundColor: active
                        ? dotColor
                        : 'color-mix(in srgb, var(--cv-on-surface-variant) 32%, transparent)',
                    }}
                  />
                </button>
              );
            })}
          </div>
        </div>
      ) : nextShift ? (
        <NextShiftCard
          nextShift={nextShift}
          todayIso={todayIso}
          onClickOpen={handleOpenNextShift}
          onExportIcs={exportNextShiftIcs}
          onClickQuickAdd={() => {
            const id = nextShift.savedShift?.shift.id;
            if (id !== undefined) onQuickAddIntervention(id);
          }}
          onClickQuickAddSecondary={() => {
            const id = nextShift.savedShift?.shift.id;
            if (id !== undefined) onQuickAddSecondaryTrip(id);
          }}
        />
      ) : (
        nextAssistenza && (
          <NextAssistenzaCard
            nextAssistenza={nextAssistenza}
            todayIso={todayIso}
            isDarkTheme={isDarkTheme}
            onClickOpen={() => onOpenSavedShift(nextAssistenza.shiftId)}
            onExportIcs={exportNextAssistenzaIcs}
          />
        )
      )}

      {isInGuardiaNow && nextShift ? (
        <>
          <InGuardiaTilesRow
            nextShift={nextShift}
            isDarkTheme={isDarkTheme}
            onOpenActiveShift={handleOpenNextShift}
          />
          {codiciTile}
          {summarySection}
        </>
      ) : (
        <>
          {summarySection}
          {codiciTile}
        </>
      )}

      {tppTile}
    </div>
  );
}

function NextShiftCard({
  nextShift,
  todayIso,
  onClickOpen,
  onExportIcs,
  onClickQuickAdd,
  onClickQuickAddSecondary,
}: {
  nextShift: NextShiftUi;
  todayIso: IsoDate;
  onClickOpen: () => void;
  onExportIcs: () => void;
  onClickQuickAdd: () => void;
  onClickQuickAddSecondary: () => void;
}) {
  const daysDiff = diffDays(todayIso, nextShift.dateIso);
  const countdownText = nextShift.isInProgress
    ? formatRemainingMinutes(nextShift.remainingMinutes)
    : daysDiff === 0
      ? 'OGGI'
      : daysDiff === 1
        ? 'DOMANI'
        : daysDiff < 0
          ? 'IN CORSO'
          : `TRA ${daysDiff} GIORNI`;

  const saved = nextShift.savedShift;
  const stations = saved ? getOrderedStations(saved) : [];
  const onlySecondari = saved ? isOnlySecondari(saved) : false;
  const squadInfo = saved?.shift.supportSquad.trim() ? ` • ${saved.shift.supportSquad.trim()}` : '';

  return (
    <div
      role="button"
      tabIndex={0}
      onClick={onClickOpen}
      onKeyDown={(e) => {
        if (e.target !== e.currentTarget) return;
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onClickOpen();
        }
      }}
      className="w-full rounded-[18px] p-4 flex flex-col justify-between cursor-pointer transition-transform active:scale-[0.99]"
      style={{
        backgroundColor: 'var(--cv-primary-container)',
        color: 'var(--cv-on-primary-container)',
      }}
    >
      <div>
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-bold tracking-wide">
            {nextShift.isInProgress ? 'IN GUARDIA' : 'PROSSIMA GUARDIA'}
          </span>
          <div className="flex items-center gap-1.5">
            {!nextShift.isInProgress && (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  onExportIcs();
                }}
                className="min-w-[40px] min-h-[40px] -my-2 flex items-center justify-center rounded-full bg-black/10 active:opacity-60"
                title="Aggiungi al Calendario (.ics)"
                aria-label="Aggiungi guardia al Calendario (.ics)"
              >
                <CalendarPlus size={16} />
              </button>
            )}
            <span
              className="px-2.5 py-1 rounded-full text-[11px] font-bold"
              style={{
                backgroundColor: nextShift.isInProgress ? COLOR_SECONDARI_GREEN : 'var(--cv-primary)',
                color: nextShift.isInProgress ? '#FFFFFF' : 'var(--cv-on-primary)',
              }}
            >
              {countdownText}
            </span>
          </div>
        </div>

        <p className="text-xl font-bold mt-2.5 leading-snug">{formatLongDateIt(nextShift.dateIso)}</p>
        <p className="text-sm font-medium opacity-95">
          {SHIFT_KIND_LABELS[nextShift.kind]}
          {squadInfo}
        </p>

        <div className="flex items-center gap-1.5 mt-2 text-sm">
          <Clock size={16} />
          <span>
            {nextShift.isInProgress
              ? `Fine alle ${nextShift.endTime}`
              : `${nextShift.startTime} – ${nextShift.endTime}`}
          </span>
        </div>

        {!nextShift.isInProgress && (
          <div className="mt-2.5">
            {stations.length > 0 ? (
              <div className="flex flex-wrap gap-1.5">
                {stations.map((st, idx) => (
                  <span
                    key={st.id ?? idx}
                    className="inline-flex items-center gap-1 px-2 py-1 rounded-lg text-xs font-medium text-white"
                    style={{ backgroundColor: vehicleColorFromCode(String(st.vehicleType)) }}
                  >
                    {st.stationCode} • {st.vehicleType}
                    {st.location ? ` (${st.location})` : ''}
                    {st.checklistDone && <CheckCircle2 size={13} />}
                  </span>
                ))}
              </div>
            ) : (
              <p className="text-xs opacity-80">Postazione non ancora segnata</p>
            )}
          </div>
        )}
      </div>

      {nextShift.isInProgress ? (
        <div className="mt-3">
          {saved && stations.length > 0 && !onlySecondari ? (
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onClickQuickAdd();
              }}
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold flex items-center justify-center gap-2"
              style={{
                backgroundColor: 'var(--cv-primary)',
                color: 'var(--cv-on-primary)',
              }}
            >
              <Plus size={17} />
              Aggiungi intervento
            </button>
          ) : saved && onlySecondari ? (
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onClickQuickAddSecondary();
              }}
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold flex items-center justify-center gap-2"
              style={{
                backgroundColor: 'var(--cv-primary)',
                color: 'var(--cv-on-primary)',
              }}
            >
              <Plus size={17} />
              Aggiungi uscita
            </button>
          ) : (
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onClickOpen();
              }}
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold"
              style={{
                backgroundColor: 'var(--cv-primary)',
                color: 'var(--cv-on-primary)',
              }}
            >
              Scegli prima la postazione
            </button>
          )}
        </div>
      ) : (
        (!saved || stations.length === 0) && (
          <div className="mt-3">
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onClickOpen();
              }}
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold"
              style={{
                backgroundColor: 'var(--cv-primary)',
                color: 'var(--cv-on-primary)',
              }}
            >
              Apri e segna postazione
            </button>
          </div>
        )
      )}
    </div>
  );
}

function NextAssistenzaCard({
  nextAssistenza,
  todayIso,
  isDarkTheme,
  onClickOpen,
  onExportIcs,
}: {
  nextAssistenza: NextAssistenzaUi;
  todayIso: IsoDate;
  isDarkTheme: boolean;
  onClickOpen: () => void;
  onExportIcs: () => void;
}) {
  const daysDiff = diffDays(todayIso, nextAssistenza.dateIso);
  const countdownText = nextAssistenza.isInProgress
    ? formatRemainingMinutes(nextAssistenza.remainingMinutes)
    : daysDiff === 0
      ? 'OGGI'
      : daysDiff === 1
        ? 'DOMANI'
        : daysDiff < 0
          ? 'IN CORSO'
          : `TRA ${daysDiff} GIORNI`;

  const containerBg = isDarkTheme ? VIOLET_CONTAINER_DARK : VIOLET_CONTAINER_LIGHT;
  const onContainer = isDarkTheme ? VIOLET_ON_CONTAINER_DARK : VIOLET_ON_CONTAINER_LIGHT;
  const badgeBg = nextAssistenza.isInProgress
    ? COLOR_SECONDARI_GREEN
    : isDarkTheme
      ? VIOLET_BADGE_DARK
      : COLOR_ASSISTENZA_VIOLET;
  const badgeFg = nextAssistenza.isInProgress
    ? '#FFFFFF'
    : isDarkTheme
      ? VIOLET_ON_BADGE_DARK
      : '#FFFFFF';
  const chipBg = isDarkTheme ? COLOR_ASSISTENZA_VIOLET_DARK : COLOR_ASSISTENZA_VIOLET;

  return (
    <div
      role="button"
      tabIndex={0}
      onClick={onClickOpen}
      onKeyDown={(e) => {
        if (e.target !== e.currentTarget) return;
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onClickOpen();
        }
      }}
      className="w-full rounded-[18px] p-4 flex flex-col justify-between cursor-pointer transition-transform active:scale-[0.99]"
      style={{ backgroundColor: containerBg, color: onContainer }}
    >
      <div>
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-bold tracking-wide">
            {nextAssistenza.isInProgress ? 'IN ASSISTENZA' : 'PROSSIMA ASSISTENZA'}
          </span>
          <div className="flex items-center gap-1.5">
            {!nextAssistenza.isInProgress && (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  onExportIcs();
                }}
                className="min-w-[40px] min-h-[40px] -my-2 flex items-center justify-center rounded-full bg-black/10 active:opacity-60"
                title="Aggiungi al Calendario (.ics)"
                aria-label="Aggiungi assistenza al Calendario (.ics)"
              >
                <CalendarPlus size={16} />
              </button>
            )}
            <span
              className="px-2.5 py-1 rounded-full text-[11px] font-bold"
              style={{ backgroundColor: badgeBg, color: badgeFg }}
            >
              {countdownText}
            </span>
          </div>
        </div>

        <p className="text-xl font-bold mt-2.5 leading-snug">
          {formatLongDateIt(nextAssistenza.dateIso)}
        </p>
        <p className="text-sm font-medium">{nextAssistenza.eventName}</p>

        <div className="flex items-center gap-1.5 mt-2 text-sm">
          <Clock size={16} />
          <span>
            {nextAssistenza.isInProgress
              ? `Fine alle ${nextAssistenza.endTime}`
              : `${nextAssistenza.startTime} – ${nextAssistenza.endTime}`}
          </span>
        </div>

        {nextAssistenza.location && (
          <div className="flex items-center gap-1.5 mt-1.5 text-sm">
            <MapPin size={16} />
            <span>{nextAssistenza.location}</span>
          </div>
        )}
      </div>

      {nextAssistenza.stationCode && (
        <div className="mt-2.5">
          <span
            className="inline-block px-2 py-1 rounded-lg text-xs font-medium text-white"
            style={{ backgroundColor: chipBg }}
          >
            Postazione {nextAssistenza.stationCode}
          </span>
        </div>
      )}
    </div>
  );
}

function InGuardiaTilesRow({
  nextShift,
  isDarkTheme,
  onOpenActiveShift,
}: {
  nextShift: NextShiftUi;
  isDarkTheme: boolean;
  onOpenActiveShift: () => void;
}) {
  const saved = nextShift.savedShift;
  const onlySecondari = saved ? isOnlySecondari(saved) : false;
  const emergIvs = useMemo(() => (saved ? getEmergencyInterventions(saved) : []), [saved]);
  const secTrips = useMemo(() => (saved ? getSecondaryTrips(saved) : []), [saved]);
  const stations = useMemo(() => (saved ? getOrderedStations(saved) : []), [saved]);

  const nonZeroSevs = useMemo(() => {
    const order = [...SEVERITY_CODES].reverse();
    return order
      .map((sev) => ({
        sev,
        count: emergIvs.filter((iv) => severityFromCode(iv.severity) === sev).length,
      }))
      .filter((x) => x.count > 0);
  }, [emergIvs]);

  const grayColor = isDarkTheme ? COLOR_GRAY_SHIFT_DARK : COLOR_GRAY_SHIFT;
  const buckets = useMemo(() => (saved ? resolveDayServiceBuckets([saved]) : []), [saved]);
  const primaryCol =
    buckets.length === 0 ? grayColor : serviceBucketColor(buckets[0], isDarkTheme);
  const secondaryCol =
    buckets.length > 1 ? serviceBucketColor(buckets[1], isDarkTheme) : null;

  return (
    <div className="grid grid-cols-2 gap-2.5 items-stretch">
      <button
        type="button"
        onClick={onOpenActiveShift}
        className="text-left rounded-2xl p-3.5 border flex flex-col gap-1.5"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
      >
        <span className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Interventi
        </span>
        {onlySecondari ? (
          <>
            <span className="text-2xl font-extrabold" style={{ color: COLOR_SECONDARI_GREEN }}>
              {secTrips.length}
            </span>
            <span className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Trasporti secondari
            </span>
          </>
        ) : (
          <>
            <span className="text-2xl font-extrabold tabular-nums">{emergIvs.length}</span>
            {nonZeroSevs.length > 0 && (
              <div className="flex flex-wrap gap-1.5">
                {nonZeroSevs.map(({ sev, count }) => {
                  const col = severityColors(sev);
                  return (
                    <span
                      key={sev}
                      className="px-1.5 py-0.5 rounded-md text-[11px] font-bold"
                      style={{ backgroundColor: col.bg, color: col.fg }}
                    >
                      {sev[0]} {count}
                    </span>
                  );
                })}
              </div>
            )}
          </>
        )}
      </button>

      {stations.length === 0 ? (
        <button
          type="button"
          onClick={onOpenActiveShift}
          className="text-left rounded-2xl p-3.5 border flex flex-col gap-1.5"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <span className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Postazione
          </span>
          <span className="text-2xl font-extrabold">—</span>
          <span className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Da scegliere
          </span>
        </button>
      ) : (
        <ShiftColorBox
          primaryColor={`color-mix(in srgb, ${primaryCol} ${isDarkTheme ? 24 : 16}%, var(--cv-surface))`}
          secondaryColor={
            secondaryCol
              ? `color-mix(in srgb, ${secondaryCol} ${isDarkTheme ? 24 : 16}%, var(--cv-surface))`
              : null
          }
          onClick={onOpenActiveShift}
          className="text-left rounded-2xl p-3.5 border flex flex-col gap-1.5"
          style={{ borderColor: `color-mix(in srgb, ${primaryCol} 45%, transparent)` }}
        >
          <span className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Postazione
          </span>
          <span className="text-2xl font-extrabold leading-tight">
            {stations.map((s) => s.stationCode).join(' / ')}
          </span>
          <div className="flex items-center gap-1.5 flex-wrap">
            <span
              className="px-2 py-0.5 rounded-md text-[11px] font-bold text-white"
              style={{ backgroundColor: vehicleColorFromCode(String(stations[0].vehicleType)) }}
            >
              {stations[0].vehicleType}
            </span>
            <span className="text-xs font-semibold">
              {stations[0].location}
              {stations[0].checklistDone ? ' ✓' : ''}
            </span>
          </div>
        </ShiftColorBox>
      )}
    </div>
  );
}
