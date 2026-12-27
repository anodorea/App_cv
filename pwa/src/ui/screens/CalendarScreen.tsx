import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { ASSISTENZA_STATIONS } from '../../data/catalog/cvTorinoCatalog.ts';
import {
  getEmergencyInterventions,
  getEventLocation,
  getEventName,
  getOrderedStations,
  getSecondaryTrips,
  isAssistenzaShift,
  isOnlySecondari,
  resolveDayServiceBuckets,
  type ServiceBucket,
  type ShiftEntity,
  type ShiftKindCode,
  type ShiftWithDetails,
} from '../../data/models.ts';
import {
  addMonths,
  dayOfWeek,
  daysInMonth,
  formatDateIt,
  formatHmTime,
  formatIsoDate,
  formatMonthYearIt,
  parseHmTime,
  parseIsoDate,
  type HmTime,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import {
  ALL_SQUADS,
  calculateNightShiftHours,
  calculateSaturdayShiftHours,
  festiveDaySquadOnDate,
  isFestivo,
  isSaturdaySquad,
  nightSquadOnDate,
  scheduledShiftForDate,
  scheduledShiftsInMonth,
  SHIFT_KIND_LABELS,
  shiftKindFromCode,
  squadLabel,
  squadShortLabel,
} from '../../data/schedule/shiftScheduleEngine.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { ShiftColorBox } from '../components/CvComponents.tsx';
import {
  COLOR_ASSISTENZA_VIOLET,
  COLOR_FUTURE_SHIFT,
  COLOR_FUTURE_SHIFT_DARK,
  COLOR_GRAY_SHIFT,
  COLOR_GRAY_SHIFT_DARK,
  pastelGridBgColor,
  serviceBucketColor,
} from '../themeColors.ts';

const DAY_HEADERS = ['Lun', 'Mar', 'Mer', 'Gio', 'Ven', 'Sab', 'Dom'] as const;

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

function formatSelectedDayIt(dateIso: IsoDate): string {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  const wd = dayOfWeek(dateIso);
  const wdName = WEEKDAYS_FULL_IT[wd - 1] ?? '';
  const monName = MONTHS_FULL_IT[p.month - 1] ?? '';
  const dd = p.day < 10 ? `0${p.day}` : `${p.day}`;
  return `${wdName} ${dd} ${monName} ${p.year}`;
}

interface CalendarCellUi {
  dayNum: number;
  dateIso: IsoDate;
  primaryColor: string;
  secondaryColor: string | null;
  textColor: string;
  dotColor: string | null;
  isToday: boolean;
  isBold: boolean;
}

export function CalendarScreen({
  squadNumber,
  shiftsByDate,
  todayIso,
  isDarkTheme,
  currentMonth: controlledMonth,
  onChangeMonth,
  selectedDate: controlledSelectedDate,
  onChangeSelectedDate,
  onOpenSavedShift,
  onOpenOrCreateScheduled,
  onCreateExtraShift,
  onCreateAssistenza,
  onMarkNightSkipped,
  onClearSkippedShift,
}: {
  squadNumber: number;
  shiftsByDate: Map<IsoDate, ShiftWithDetails[]>;
  todayIso: IsoDate;
  isDarkTheme: boolean;
  currentMonth?: { year: number; month: number };
  onChangeMonth?: (next: { year: number; month: number }) => void;
  selectedDate?: IsoDate;
  onChangeSelectedDate?: (next: IsoDate) => void;
  onOpenSavedShift: (shiftId: number) => void;
  onOpenOrCreateScheduled: (
    dateIso: IsoDate,
    kind: ShiftKindCode,
    startTime: HmTime,
    endTime: HmTime
  ) => void;
  onCreateExtraShift: (
    dateIso: IsoDate,
    kind: ShiftKindCode,
    startTime: HmTime,
    endTime: HmTime,
    supportSquad: string
  ) => Promise<void>;
  onCreateAssistenza: (
    dateIso: IsoDate,
    eventName: string,
    location: string,
    postazione: string,
    startTime: HmTime,
    endTime: HmTime
  ) => Promise<void>;
  onMarkNightSkipped: (
    dateIso: IsoDate,
    kind: ShiftKindCode,
    startTime: HmTime,
    endTime: HmTime
  ) => void;
  onClearSkippedShift: (shift: ShiftEntity, hasDetails: boolean) => void;
}) {
  const initialParts = parseIsoDate(todayIso) ?? { year: 2026, month: 12, day: 1 };
  const [localMonth, setLocalMonth] = useState<{ year: number; month: number }>({
    year: initialParts.year,
    month: initialParts.month,
  });
  const [localSelectedDate, setLocalSelectedDate] = useState<IsoDate>(todayIso);
  const currentMonth = controlledMonth ?? localMonth;
  const setCurrentMonth = (
    updater:
      | { year: number; month: number }
      | ((prev: { year: number; month: number }) => { year: number; month: number })
  ) => {
    const next = typeof updater === 'function' ? updater(currentMonth) : updater;
    if (onChangeMonth) onChangeMonth(next);
    else setLocalMonth(next);
  };
  const selectedDate = controlledSelectedDate ?? localSelectedDate;
  const setSelectedDate = (next: IsoDate) => {
    if (onChangeSelectedDate) onChangeSelectedDate(next);
    else setLocalSelectedDate(next);
  };
  const [addDialogKind, setAddDialogKind] = useState<ShiftKindCode | null>(null);
  const [showAssistenzaDialog, setShowAssistenzaDialog] = useState(false);
  const [monthAnim, setMonthAnim] = useState<'none' | 'next' | 'prev'>('none');

  const monthShifts = useMemo(
    () => scheduledShiftsInMonth(currentMonth.year, currentMonth.month, squadNumber),
    [currentMonth.year, currentMonth.month, squadNumber]
  );

  const firstOfMonthIso = formatIsoDate(currentMonth.year, currentMonth.month, 1);
  const leadingEmpty = dayOfWeek(firstOfMonthIso) - 1;
  const totalDaysInMonth = daysInMonth(currentMonth.year, currentMonth.month);
  const totalCells = Math.ceil((leadingEmpty + totalDaysInMonth) / 7) * 7;

  const cells = useMemo<CalendarCellUi[]>(() => {
    const grayColor = isDarkTheme ? COLOR_GRAY_SHIFT_DARK : COLOR_GRAY_SHIFT;
    const futureBgColor = isDarkTheme ? COLOR_FUTURE_SHIFT_DARK : COLOR_FUTURE_SHIFT;
    const todayNeutralBg = isDarkTheme ? '#333D36' : '#D9E1DC';
    const nonShiftCellBg = 'color-mix(in srgb, var(--cv-surface-variant) 38%, transparent)';
    const pastUnassignedTextColor = isDarkTheme ? '#E1E3DF' : '#263238';

    const list: CalendarCellUi[] = [];
    for (let dayNum = 1; dayNum <= totalDaysInMonth; dayNum++) {
      const dateIso = formatIsoDate(currentMonth.year, currentMonth.month, dayNum);
      const savedShifts = shiftsByDate.get(dateIso) ?? [];
      const autoShift = monthShifts.get(dateIso) ?? null;
      const isToday = dateIso === todayIso;
      const festivo = isFestivo(dateIso);
      const dayBuckets = savedShifts.length > 0 ? resolveDayServiceBuckets(savedShifts) : [];
      const nonAssShifts = savedShifts.filter((s) => !isAssistenzaShift(s));
      const hasSkippedNonAss = nonAssShifts.some((s) => s.shift.status === 'SALTATA');
      const isFutureScheduled =
        dayBuckets.length === 0 &&
        !hasSkippedNonAss &&
        dateIso > todayIso &&
        (autoShift !== null || nonAssShifts.length > 0);
      const isPastUnassigned =
        dayBuckets.length === 0 &&
        !isFutureScheduled &&
        (nonAssShifts.length > 0 || (autoShift !== null && dateIso <= todayIso));

      const primaryColor =
        dayBuckets.length > 0
          ? serviceBucketColor(dayBuckets[0], isDarkTheme)
          : isPastUnassigned
            ? grayColor
            : isFutureScheduled
              ? futureBgColor
              : isToday
                ? todayNeutralBg
                : nonShiftCellBg;

      const secondaryColor =
        dayBuckets.length > 1 ? serviceBucketColor(dayBuckets[1], isDarkTheme) : null;

      const isShiftDay = dayBuckets.length > 0 || isPastUnassigned || isFutureScheduled;
      const textColor =
        dayBuckets.length > 0
          ? '#FFFFFF'
          : isPastUnassigned
            ? pastUnassignedTextColor
            : festivo
              ? 'var(--cv-error)'
              : 'var(--cv-on-surface)';

      const dotColor = isToday
        ? dayBuckets.length > 0
          ? '#FFFFFF'
          : 'var(--cv-primary)'
        : null;

      list.push({
        dayNum,
        dateIso,
        primaryColor,
        secondaryColor,
        textColor,
        dotColor,
        isToday,
        isBold: isToday || isShiftDay,
      });
    }
    return list;
  }, [currentMonth, totalDaysInMonth, shiftsByDate, monthShifts, todayIso, isDarkTheme]);

  const savedForSelected = shiftsByDate.get(selectedDate) ?? [];
  const autoForSelected = useMemo(
    () => monthShifts.get(selectedDate) ?? scheduledShiftForDate(selectedDate, squadNumber),
    [monthShifts, selectedDate, squadNumber]
  );

  const emptyLegendColor = 'var(--cv-surface-variant)';

  return (
    <div className="max-w-lg mx-auto px-4 safe-top-pad safe-bottom-tabbar space-y-3.5">
      <header className="flex items-center justify-between pt-1">
        <button
          type="button"
          onClick={() => {
            setMonthAnim('prev');
            setCurrentMonth((m) => addMonths(m.year, m.month, -1));
          }}
          className="w-10 h-10 rounded-full flex items-center justify-center active:scale-90"
          style={{ color: 'var(--cv-on-surface)' }}
          aria-label="Mese precedente"
        >
          <ChevronLeft size={22} />
        </button>
        <div className="text-center">
          <h1 className="text-lg font-bold">{formatMonthYearIt(currentMonth.year, currentMonth.month)}</h1>
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-primary)' }}>
            {squadLabel(squadNumber)}
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            setMonthAnim('next');
            setCurrentMonth((m) => addMonths(m.year, m.month, 1));
          }}
          className="w-10 h-10 rounded-full flex items-center justify-center active:scale-90"
          style={{ color: 'var(--cv-on-surface)' }}
          aria-label="Mese successivo"
        >
          <ChevronRight size={22} />
        </button>
      </header>

      <div
        key={`${currentMonth.year}-${currentMonth.month}`}
        className={`grid grid-cols-7 gap-1.5 ${
          monthAnim === 'next'
            ? 'cv-anim-tab-right'
            : monthAnim === 'prev'
              ? 'cv-anim-tab-left'
              : ''
        }`}
      >
        {DAY_HEADERS.map((d) => (
          <div
            key={d}
            className="text-center text-xs font-medium"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            {d}
          </div>
        ))}
      </div>

      <div
        key={`${currentMonth.year}-${currentMonth.month}`}
        className={`grid grid-cols-7 gap-1.5 ${
          monthAnim === 'next'
            ? 'cv-anim-tab-right'
            : monthAnim === 'prev'
              ? 'cv-anim-tab-left'
              : ''
        }`}
      >
        {Array.from({ length: totalCells }).map((_, cellIdx) => {
          const dayNum = cellIdx - leadingEmpty + 1;
          if (dayNum < 1 || dayNum > totalDaysInMonth) {
            return <div key={`empty-${cellIdx}`} className="aspect-square" />;
          }
          const cell = cells[dayNum - 1];
          const isSelected = cell.dateIso === selectedDate;
          const borderStyle = isSelected
            ? '2.2px solid var(--cv-on-surface)'
            : cell.isToday
              ? '1.6px solid var(--cv-primary)'
              : '1.6px solid transparent';

          return (
            <ShiftColorBox
              key={cell.dateIso}
              primaryColor={cell.primaryColor}
              secondaryColor={cell.secondaryColor}
              onClick={() => setSelectedDate(cell.dateIso)}
              className="relative aspect-square rounded-lg flex items-center justify-center transition-transform active:scale-95"
              style={{ border: borderStyle }}
            >
              <span
                className={`text-xs ${cell.isBold || isSelected ? 'font-bold' : 'font-normal'}`}
                style={{ color: cell.textColor }}
              >
                {dayNum}
              </span>
              {cell.dotColor && (
                <span
                  className="absolute bottom-1 w-1 h-1 rounded-full"
                  style={{ backgroundColor: cell.dotColor }}
                />
              )}
            </ShiftColorBox>
          );
        })}
      </div>

      <div className="flex flex-wrap gap-x-3 gap-y-1.5">
        <CalLegendDot color={pastelGridBgColor('BASE_BLUE', isDarkTheme, emptyLegendColor)} label="Base" />
        <CalLegendDot color={pastelGridBgColor('AVANZATA_RED', isDarkTheme, emptyLegendColor)} label="Avanzata" />
        <CalLegendDot color={pastelGridBgColor('SECONDARI_GREEN', isDarkTheme, emptyLegendColor)} label="Secondari" />
        <CalLegendDot color={pastelGridBgColor('ASSISTENZA_VIOLET', isDarkTheme, emptyLegendColor)} label="Assistenza" />
        <CalLegendDot color={isDarkTheme ? COLOR_FUTURE_SHIFT_DARK : COLOR_FUTURE_SHIFT} label="Futura" />
        <CalLegendDot
          color={pastelGridBgColor('GRAY_UNASSIGNED_OR_ABSENT', isDarkTheme, emptyLegendColor)}
          label="Ass./N.S."
        />
      </div>

      <section
        key={selectedDate}
        className="rounded-2xl p-4 border space-y-3 cv-anim-fade"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
      >
        <h2 className="text-base font-bold">{formatSelectedDayIt(selectedDate)}</h2>

        {savedForSelected.map((bundle, idx) => {
          if (isAssistenzaShift(bundle)) {
            const stCode = getOrderedStations(bundle)[0]?.stationCode ?? '';
            const assAccent = serviceBucketColor('ASSISTENZA', isDarkTheme);
            const loc = getEventLocation(bundle);
            return (
              <div
                key={bundle.shift.id ?? idx}
                className="rounded-xl p-3 border space-y-2"
                style={{
                  backgroundColor: `color-mix(in srgb, ${assAccent} ${isDarkTheme ? 14 : 8}%, transparent)`,
                  borderColor: `color-mix(in srgb, ${assAccent} 35%, transparent)`,
                }}
              >
                <div className="flex items-center gap-2 flex-wrap">
                  <span
                    className="px-2 py-0.5 rounded-md text-[11px] font-bold text-white"
                    style={{ backgroundColor: assAccent }}
                  >
                    Assistenza
                  </span>
                  <span className="text-sm font-semibold">
                    {getEventName(bundle) || 'Assistenza sanitaria'}
                  </span>
                </div>
                <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  {bundle.shift.startTime} – {bundle.shift.endTime}
                  {stCode ? ` • Postazione ${stCode}` : ''}
                  {loc ? ` • ${loc}` : ''}
                </p>
                {bundle.shift.id !== undefined && (
                  <button
                    type="button"
                    onClick={() => onOpenSavedShift(bundle.shift.id!)}
                    className="px-3.5 py-2 rounded-xl text-xs font-semibold"
                    style={{
                      backgroundColor: 'var(--cv-primary)',
                      color: 'var(--cv-on-primary)',
                    }}
                  >
                    Apri dettaglio
                  </button>
                )}
              </div>
            );
          }

          const status = bundle.shift.status;
          const statusText =
            status === 'COMPLETATA'
              ? 'Presente'
              : status === 'SALTATA'
                ? 'Assente'
                : 'Programmata';
          const kindText = SHIFT_KIND_LABELS[shiftKindFromCode(bundle.shift.kind)];
          const squadText = bundle.shift.supportSquad.trim()
            ? ` • ${bundle.shift.supportSquad.trim()}`
            : '';
          const hasDetails = bundle.stations.length > 0 || bundle.interventions.length > 0;
          const firstBucket: ServiceBucket | null =
            resolveDayServiceBuckets([bundle])[0] ?? null;
          const shiftAccent = firstBucket
            ? serviceBucketColor(firstBucket, isDarkTheme)
            : 'var(--cv-primary)';
          const badgeFg = firstBucket ? '#FFFFFF' : 'var(--cv-on-primary)';
          const countLabel = isOnlySecondari(bundle)
            ? `${getSecondaryTrips(bundle).length} uscite`
            : `${getEmergencyInterventions(bundle).length} interventi`;

          return (
            <div
              key={bundle.shift.id ?? idx}
              className="rounded-xl p-3 border space-y-2"
              style={{
                backgroundColor: `color-mix(in srgb, ${shiftAccent} ${isDarkTheme ? 14 : 8}%, transparent)`,
                borderColor: `color-mix(in srgb, ${shiftAccent} 35%, transparent)`,
              }}
            >
              <div className="flex items-center gap-2 flex-wrap">
                <span
                  className="px-2 py-0.5 rounded-md text-[11px] font-bold"
                  style={{ backgroundColor: shiftAccent, color: badgeFg }}
                >
                  {kindText}
                </span>
                <span
                  className="px-2 py-0.5 rounded-md text-[11px] font-medium"
                  style={{ backgroundColor: 'var(--cv-surface-variant)' }}
                >
                  {statusText}
                </span>
              </div>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {bundle.shift.startTime} – {bundle.shift.endTime}
                {squadText} • {getOrderedStations(bundle).length} postazioni • {countLabel}
              </p>
              <div className="flex flex-wrap gap-2">
                {bundle.shift.id !== undefined && (
                  <button
                    type="button"
                    onClick={() => onOpenSavedShift(bundle.shift.id!)}
                    className="px-3.5 py-2 rounded-xl text-xs font-semibold"
                    style={{
                      backgroundColor: 'var(--cv-primary)',
                      color: 'var(--cv-on-primary)',
                    }}
                  >
                    Apri dettaglio
                  </button>
                )}
                {status === 'SALTATA' && (
                  <button
                    type="button"
                    onClick={() => onClearSkippedShift(bundle.shift, hasDetails)}
                    className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
                    style={{ borderColor: 'var(--cv-border)' }}
                  >
                    Rimuovi assenza
                  </button>
                )}
              </div>
            </div>
          );
        })}

        {autoForSelected &&
          savedForSelected.every((s) => shiftKindFromCode(s.shift.kind) !== autoForSelected.kind) && (
            <div
              className="rounded-xl p-3 border space-y-2"
              style={{
                backgroundColor: 'color-mix(in srgb, var(--cv-primary) 10%, transparent)',
                borderColor: 'color-mix(in srgb, var(--cv-primary) 35%, transparent)',
              }}
            >
              <div className="flex items-center gap-2">
                <span
                  className="px-2 py-0.5 rounded-md text-[11px] font-bold"
                  style={{
                    backgroundColor: 'var(--cv-primary)',
                    color: 'var(--cv-on-primary)',
                  }}
                >
                  Turnazione
                </span>
                <span className="text-sm font-semibold">
                  {SHIFT_KIND_LABELS[autoForSelected.kind]}
                </span>
              </div>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Orario ufficiale: {autoForSelected.startTime} – {autoForSelected.endTime}
              </p>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() =>
                    onOpenOrCreateScheduled(
                      selectedDate,
                      autoForSelected.kind,
                      autoForSelected.startTime,
                      autoForSelected.endTime
                    )
                  }
                  className="px-3.5 py-2 rounded-xl text-xs font-semibold"
                  style={{
                    backgroundColor: 'var(--cv-primary)',
                    color: 'var(--cv-on-primary)',
                  }}
                >
                  Segna postazione
                </button>
                <button
                  type="button"
                  onClick={() =>
                    onMarkNightSkipped(
                      selectedDate,
                      autoForSelected.kind,
                      autoForSelected.startTime,
                      autoForSelected.endTime
                    )
                  }
                  className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
                  style={{ borderColor: 'var(--cv-border)' }}
                >
                  Segna assente
                </button>
              </div>
            </div>
          )}

        {savedForSelected.length === 0 && !autoForSelected && (
          <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {(() => {
              const festSq = festiveDaySquadOnDate(selectedDate);
              if (festSq !== null) {
                return `In turno: ${squadLabel(festSq)} (festiva diurna) • Squadra ${nightSquadOnDate(selectedDate)} (notturna)`;
              }
              if (dayOfWeek(selectedDate) === 6) {
                return `In turno: Squadra del sabato (diurna) • Squadra ${nightSquadOnDate(selectedDate)} (notturna)`;
              }
              return `In turno: Squadra ${nightSquadOnDate(selectedDate)}`;
            })()}
          </p>
        )}

        <div className="grid grid-cols-2 gap-2 pt-1">
          <button
            type="button"
            onClick={() => setAddDialogKind('FESTIVA_DIURNA')}
            className="py-2.5 rounded-xl text-xs font-semibold border"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            + Festivo
          </button>
          <button
            type="button"
            onClick={() => setAddDialogKind('SUPPORTO')}
            className="py-2.5 rounded-xl text-xs font-semibold border"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            + Supporto
          </button>
        </div>

        <button
          type="button"
          onClick={() => setShowAssistenzaDialog(true)}
          className="w-full py-2.5 rounded-xl text-xs font-semibold border"
          style={{
            borderColor: COLOR_ASSISTENZA_VIOLET,
            color: COLOR_ASSISTENZA_VIOLET,
          }}
        >
          + Assistenza sanitaria (evento)
        </button>
      </section>

      {addDialogKind && (
        <AddFestiveOrSupportModal
          dateIso={selectedDate}
          initialKind={addDialogKind}
          onClose={() => setAddDialogKind(null)}
          onConfirm={async (kind, start, end, supportSquad) => {
            await onCreateExtraShift(selectedDate, kind, start, end, supportSquad);
            setAddDialogKind(null);
          }}
        />
      )}

      {showAssistenzaDialog && (
        <AddAssistenzaModal
          dateIso={selectedDate}
          onClose={() => setShowAssistenzaDialog(false)}
          onConfirm={async (eventName, location, postazione, start, end) => {
            await onCreateAssistenza(selectedDate, eventName, location, postazione, start, end);
            setShowAssistenzaDialog(false);
          }}
        />
      )}
    </div>
  );
}

function CalLegendDot({ color, label }: { color: string; label: string }) {
  return (
    <div className="flex items-center gap-1">
      <span className="w-2.5 h-2.5 rounded-[3px] inline-block" style={{ backgroundColor: color }} />
      <span className="text-[11px]">{label}</span>
    </div>
  );
}

function AddFestiveOrSupportModal({
  dateIso,
  initialKind,
  onClose,
  onConfirm,
}: {
  dateIso: IsoDate;
  initialKind: ShiftKindCode;
  onClose: () => void;
  onConfirm: (kind: ShiftKindCode, start: HmTime, end: HmTime, supportSquad: string) => Promise<void>;
}) {
  const defaultNight = useMemo(() => calculateNightShiftHours(dateIso), [dateIso]);
  const [selectedKind, setSelectedKind] = useState<ShiftKindCode>(initialKind);
  const [selectedSquadNumber, setSelectedSquadNumber] = useState<number>(() =>
    nightSquadOnDate(dateIso)
  );
  const [startText, setStartText] = useState<string>(() =>
    initialKind === 'FESTIVA_DIURNA' ? '08:00' : defaultNight[0]
  );
  const [endText, setEndText] = useState<string>(() =>
    initialKind === 'FESTIVA_DIURNA' ? '19:00' : defaultNight[1]
  );
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const selectKind = (kind: ShiftKindCode) => {
    setSelectedKind(kind);
    if (kind === 'FESTIVA_DIURNA') {
      setStartText('08:00');
      setEndText('19:00');
    } else {
      const [s, e] = isSaturdaySquad(selectedSquadNumber)
        ? calculateSaturdayShiftHours(dateIso)
        : defaultNight;
      setStartText(s);
      setEndText(e);
    }
  };

  const selectSquad = (sq: number) => {
    setSelectedSquadNumber(sq);
    const [s, e] = isSaturdaySquad(sq) ? calculateSaturdayShiftHours(dateIso) : defaultNight;
    setStartText(s);
    setEndText(e);
  };

  const handleConfirm = () => {
    if (submitting) return;
    const s = parseHmTime(startText);
    const e = parseHmTime(endText);
    if (!s || !e) {
      setErrorMsg('Inserisci gli orari nel formato HH:mm (es. 08:00)');
      return;
    }
    setSubmitting(true);
    setErrorMsg(null);
    const label = selectedKind === 'SUPPORTO' ? squadLabel(selectedSquadNumber) : '';
    void onConfirm(
      selectedKind,
      formatHmTime(s.hours, s.minutes),
      formatHmTime(e.hours, e.minutes),
      label
    ).catch((err) => {
      setErrorMsg(err instanceof Error ? err.message : 'Errore nella creazione guardia.');
      setSubmitting(false);
    });
  };

  return (
    <DialogOverlay onClose={onClose} title={`Aggiungi guardia (${formatDateIt(dateIso)})`}>
      <div className="space-y-3">
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => selectKind('FESTIVA_DIURNA')}
            className="flex-1 py-2 px-3 rounded-xl text-xs font-semibold border"
            style={{
              backgroundColor:
                selectedKind === 'FESTIVA_DIURNA' ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
              color:
                selectedKind === 'FESTIVA_DIURNA' ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
              borderColor: 'var(--cv-border)',
            }}
          >
            Festiva diurna
          </button>
          <button
            type="button"
            onClick={() => selectKind('SUPPORTO')}
            className="flex-1 py-2 px-3 rounded-xl text-xs font-semibold border"
            style={{
              backgroundColor:
                selectedKind === 'SUPPORTO' ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
              color:
                selectedKind === 'SUPPORTO' ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
              borderColor: 'var(--cv-border)',
            }}
          >
            Supporto squadra
          </button>
        </div>

        {selectedKind === 'SUPPORTO' && (
          <div className="space-y-1.5">
            <p className="text-xs font-medium">Quale squadra supporti?</p>
            <div className="flex flex-wrap gap-1.5">
              {ALL_SQUADS.map((sq) => {
                const active = sq === selectedSquadNumber;
                return (
                  <button
                    key={sq}
                    type="button"
                    onClick={() => selectSquad(sq)}
                    className="px-2.5 py-1.5 rounded-lg text-xs font-semibold border"
                    style={{
                      backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                      color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    {squadShortLabel(sq)}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="grid grid-cols-2 gap-2">
          <div>
            <label className="text-[11px] font-medium block mb-1">Inizio (HH:mm)</label>
            <input
              type="text"
              value={startText}
              onChange={(e) => {
                setStartText(e.target.value);
                setErrorMsg(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
          <div>
            <label className="text-[11px] font-medium block mb-1">Fine (HH:mm)</label>
            <input
              type="text"
              value={endText}
              onChange={(e) => {
                setEndText(e.target.value);
                setErrorMsg(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
        </div>

        {errorMsg && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {errorMsg}
          </p>
        )}

        <div className="flex justify-end gap-2 pt-1">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold border"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            Annulla
          </button>
          <button
            type="button"
            disabled={submitting}
            onClick={handleConfirm}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
            style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
          >
            Crea guardia
          </button>
        </div>
      </div>
    </DialogOverlay>
  );
}

function AddAssistenzaModal({
  dateIso,
  onClose,
  onConfirm,
}: {
  dateIso: IsoDate;
  onClose: () => void;
  onConfirm: (
    eventName: string,
    location: string,
    postazione: string,
    start: HmTime,
    end: HmTime
  ) => Promise<void>;
}) {
  const [eventName, setEventName] = useState('');
  const [location, setLocation] = useState('');
  const [selectedStation, setSelectedStation] = useState<string>(ASSISTENZA_STATIONS[0]);
  const [startText, setStartText] = useState('08:00');
  const [endText, setEndText] = useState('18:00');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleConfirm = () => {
    if (submitting) return;
    if (!eventName.trim()) {
      setErrorMsg("Inserisci il nome dell'evento");
      return;
    }
    const s = parseHmTime(startText);
    const e = parseHmTime(endText);
    if (!s || !e) {
      setErrorMsg('Inserisci gli orari nel formato HH:mm (es. 08:00)');
      return;
    }
    setSubmitting(true);
    setErrorMsg(null);
    void onConfirm(
      eventName.trim(),
      location.trim(),
      selectedStation,
      formatHmTime(s.hours, s.minutes),
      formatHmTime(e.hours, e.minutes)
    ).catch((err) => {
      setErrorMsg(err instanceof Error ? err.message : 'Errore nel salvataggio assistenza.');
      setSubmitting(false);
    });
  };

  return (
    <DialogOverlay onClose={onClose} title={`Nuova assistenza (${formatDateIt(dateIso)})`}>
      <div className="space-y-3">
        <div>
          <label className="text-[11px] font-medium block mb-1">Evento</label>
          <input
            type="text"
            value={eventName}
            onChange={(e) => {
              setEventName(e.target.value);
              setErrorMsg(null);
            }}
            placeholder="es. Concerto, Maratona, Partita"
            className="w-full px-3 py-2 rounded-xl border text-[16px]"
            style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
          />
        </div>
        <div>
          <label className="text-[11px] font-medium block mb-1">Luogo (opzionale)</label>
          <input
            type="text"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            placeholder="es. Stadio Olimpico, Piazza Castello"
            className="w-full px-3 py-2 rounded-xl border text-[16px]"
            style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
          />
        </div>
        <div className="space-y-1.5">
          <p className="text-xs font-medium">Postazione</p>
          <div className="flex flex-wrap gap-1.5">
            {ASSISTENZA_STATIONS.map((st) => {
              const active = st === selectedStation;
              return (
                <button
                  key={st}
                  type="button"
                  onClick={() => setSelectedStation(st)}
                  className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                    color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  {st}
                </button>
              );
            })}
          </div>
        </div>
        <div className="grid grid-cols-2 gap-2">
          <div>
            <label className="text-[11px] font-medium block mb-1">Inizio (HH:mm)</label>
            <input
              type="text"
              value={startText}
              onChange={(e) => {
                setStartText(e.target.value);
                setErrorMsg(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
          <div>
            <label className="text-[11px] font-medium block mb-1">Fine (HH:mm)</label>
            <input
              type="text"
              value={endText}
              onChange={(e) => {
                setEndText(e.target.value);
                setErrorMsg(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
        </div>
        {errorMsg && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {errorMsg}
          </p>
        )}
        <div className="flex justify-end gap-2 pt-1">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold border"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            Annulla
          </button>
          <button
            type="button"
            disabled={submitting}
            onClick={handleConfirm}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
            style={{ backgroundColor: COLOR_ASSISTENZA_VIOLET, color: '#FFFFFF' }}
          >
            Salva assistenza
          </button>
        </div>
      </div>
    </DialogOverlay>
  );
}

function DialogOverlay({
  title,
  onClose,
  children,
}: {
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  useModalLock(onClose, true);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className="w-full max-w-md max-h-[85dvh] overflow-y-auto overscroll-contain rounded-2xl p-4 border space-y-3"
        style={{
          backgroundColor: 'var(--cv-surface)',
          borderColor: 'var(--cv-border)',
          color: 'var(--cv-on-surface)',
        }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between gap-2">
          <h3 className="text-base font-bold">{title}</h3>
          <button
            type="button"
            onClick={onClose}
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
            aria-label="Chiudi"
          >
            <X size={16} />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}
