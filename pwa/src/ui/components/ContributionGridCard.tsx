import { useEffect, useMemo, useState } from 'react';
import {
  getEmergencyInterventions,
  getEventLocation,
  getEventName,
  getOrderedStations,
  getSecondaryTrips,
  HOME_SUMMARY_PERIOD_OPTIONS,
  homeSummaryStartDate,
  isAssistenzaShift,
  isOnlySecondari,
  resolveDayServiceBuckets,
  shiftStatusLabel,
  type HomeSummaryPeriod,
  type ServiceBucket,
  type ShiftKindCode,
  type ShiftWithDetails,
} from '../../data/models.ts';
import { addDays, formatShortDayIt, type HmTime, type IsoDate } from '../../data/schedule/dateUtils.ts';
import {
  scheduledShiftForDate,
  SHIFT_KIND_LABELS,
  shiftKindFromCode,
  type ScheduledShiftCandidate,
} from '../../data/schedule/shiftScheduleEngine.ts';
import {
  COLOR_GRAY_SHIFT,
  COLOR_GRAY_SHIFT_DARK,
  pastelGridBgColor,
  serviceBucketColor,
} from '../themeColors.ts';
import { CvCollapsible, ShiftColorBox } from './CvComponents.tsx';

interface ShiftSquareItem {
  key: string;
  dateIso: IsoDate;
  isAssistenzaSquare: boolean;
  savedShifts: ShiftWithDetails[];
  autoScheduled: ScheduledShiftCandidate | null;
  buckets: ServiceBucket[];
}

export function ContributionGridCard({
  shiftsByDate,
  squadNumber,
  period,
  isDarkTheme,
  todayIso,
  onOpenSavedShift,
  onOpenOrCreateScheduled,
}: {
  shiftsByDate: Map<IsoDate, ShiftWithDetails[]>;
  squadNumber: number;
  period: HomeSummaryPeriod;
  isDarkTheme: boolean;
  todayIso: IsoDate;
  onOpenSavedShift: (shiftId: number) => void;
  onOpenOrCreateScheduled: (
    dateIso: IsoDate,
    kind: ShiftKindCode,
    startTime: HmTime,
    endTime: HmTime
  ) => void;
}) {
  const [selectedKey, setSelectedKey] = useState<string | null>(null);

  const shiftSquares = useMemo<ShiftSquareItem[]>(() => {
    let firstRecordedDate: IsoDate | null = null;
    for (const [d, list] of shiftsByDate.entries()) {
      if (d <= todayIso && list.length > 0) {
        if (firstRecordedDate === null || d < firstRecordedDate) {
          firstRecordedDate = d;
        }
      }
    }
    if (!firstRecordedDate) return [];

    const periodStart = homeSummaryStartDate(period, todayIso);
    const effectiveStart =
      periodStart !== null && periodStart > firstRecordedDate ? periodStart : firstRecordedDate;
    if (effectiveStart > todayIso) return [];

    const items: ShiftSquareItem[] = [];
    let cursor = todayIso;
    while (cursor >= effectiveStart && items.length < 60) {
      const dayAll = shiftsByDate.get(cursor) ?? [];
      const assistenze = dayAll.filter(isAssistenzaShift);
      const nonAssShifts = dayAll.filter((s) => !isAssistenzaShift(s));
      const autoShift = scheduledShiftForDate(cursor, squadNumber);
      const guardiaBuckets = resolveDayServiceBuckets(nonAssShifts);
      const hasGuardiaService =
        guardiaBuckets.length > 0 ||
        nonAssShifts.some((s) => s.shift.status !== 'SALTATA' && s.interventions.length > 0);

      if (assistenze.length > 0) {
        if (hasGuardiaService) {
          items.push({
            key: `${cursor}_SHF`,
            dateIso: cursor,
            isAssistenzaSquare: false,
            savedShifts: nonAssShifts,
            autoScheduled: autoShift,
            buckets: guardiaBuckets,
          });
        }
        items.push({
          key: `${cursor}_ASS`,
          dateIso: cursor,
          isAssistenzaSquare: true,
          savedShifts: assistenze,
          autoScheduled: null,
          buckets: ['ASSISTENZA'],
        });
      } else if (nonAssShifts.length > 0 || autoShift !== null) {
        items.push({
          key: `${cursor}_SHF`,
          dateIso: cursor,
          isAssistenzaSquare: false,
          savedShifts: nonAssShifts,
          autoScheduled: autoShift,
          buckets: guardiaBuckets,
        });
      }
      cursor = addDays(cursor, -1);
    }

    const chronological = items.reverse();
    return chronological.length > 60 ? chronological.slice(-60) : chronological;
  }, [shiftsByDate, squadNumber, period, todayIso]);

  const selectedItem = useMemo(
    () => shiftSquares.find((s) => s.key === selectedKey) ?? null,
    [shiftSquares, selectedKey]
  );
  const [renderedItem, setRenderedItem] = useState<ShiftSquareItem | null>(selectedItem);
  useEffect(() => {
    if (selectedItem) setRenderedItem(selectedItem);
  }, [selectedItem]);

  const periodLabel =
    HOME_SUMMARY_PERIOD_OPTIONS.find((p) => p.code === period)?.label ?? 'Totale';
  const grayColor = isDarkTheme ? COLOR_GRAY_SHIFT_DARK : COLOR_GRAY_SHIFT;
  const emptyCellColor = 'var(--cv-surface-variant)';

  return (
    <section
      className="rounded-2xl p-4 border"
      style={{
        backgroundColor: 'var(--cv-surface)',
        borderColor: 'var(--cv-border)',
      }}
    >
      <div className="flex items-center justify-between gap-2 mb-2.5">
        <h2 className="text-[15px] font-semibold">Ultime guardie</h2>
        <span className="text-[11px] font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {periodLabel}
        </span>
      </div>

      {shiftSquares.length === 0 ? (
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {period === 'TOTAL'
            ? 'Nessuna guardia registrata.'
            : 'Nessuna guardia nel periodo selezionato.'}
        </p>
      ) : (
        <div className="grid grid-cols-15 gap-[3px]">
          {shiftSquares.map((item) => {
            const isSelected = selectedItem?.key === item.key;
            const primaryColor =
              item.buckets.length === 0
                ? grayColor
                : serviceBucketColor(item.buckets[0], isDarkTheme);
            const secondaryColor =
              item.buckets.length > 1
                ? serviceBucketColor(item.buckets[1], isDarkTheme)
                : null;

            const ariaDesc = `${formatShortDayIt(item.dateIso)}${
              item.isAssistenzaSquare
                ? ' — Assistenza'
                : item.buckets.length === 0
                  ? ' — Assente / non segnata'
                  : ` — ${item.buckets.join(', ')}`
            }`;

            return (
              <ShiftColorBox
                key={item.key}
                primaryColor={primaryColor}
                secondaryColor={secondaryColor}
                onClick={() => setSelectedKey(isSelected ? null : item.key)}
                ariaLabel={ariaDesc}
                className="w-full aspect-square rounded-[4px] transition-transform active:scale-90"
                style={
                  isSelected
                    ? { outline: '2px solid var(--cv-on-surface)', outlineOffset: '-1px' }
                    : undefined
                }
              />
            );
          })}
        </div>
      )}

      <div className="flex flex-wrap gap-x-3 gap-y-1.5 mt-3">
        <LegendItem color={pastelGridBgColor('BASE_BLUE', isDarkTheme, emptyCellColor)} label="MSB" />
        <LegendItem color={pastelGridBgColor('AVANZATA_RED', isDarkTheme, emptyCellColor)} label="MSA" />
        <LegendItem
          color={pastelGridBgColor('SECONDARI_GREEN', isDarkTheme, emptyCellColor)}
          label="Secondari"
        />
        <LegendItem
          color={pastelGridBgColor('ASSISTENZA_VIOLET', isDarkTheme, emptyCellColor)}
          label="Assistenza"
        />
        <LegendItem
          color={pastelGridBgColor('GRAY_UNASSIGNED_OR_ABSENT', isDarkTheme, emptyCellColor)}
          label="Assente"
        />
      </div>

      <CvCollapsible open={selectedItem !== null}>
        {renderedItem && (
          <div
            key={renderedItem.key}
            className="mt-3 rounded-xl p-3 border space-y-2.5 cv-anim-fade"
            style={{
              backgroundColor: 'var(--cv-surface-variant)',
              borderColor: 'var(--cv-border)',
            }}
          >
            <div className="flex items-center justify-between gap-2">
              <span className="text-sm font-semibold">{formatShortDayIt(renderedItem.dateIso)}</span>
              <button
                type="button"
                onClick={() => setSelectedKey(null)}
                className="text-xs font-semibold px-2 py-1 rounded-lg"
                style={{ color: 'var(--cv-primary)' }}
              >
                Chiudi
              </button>
            </div>

            {renderedItem.savedShifts.length > 0 ? (
              <div className="space-y-3">
                {renderedItem.savedShifts.map((bundle, idx) => {
                  if (isAssistenzaShift(bundle)) {
                    const stCode = getOrderedStations(bundle)[0]?.stationCode ?? '';
                    const loc = getEventLocation(bundle);
                    return (
                      <div key={bundle.shift.id ?? idx} className="space-y-1.5">
                        <p className="text-xs font-medium">
                          Assistenza • {getEventName(bundle) || 'Evento'}
                        </p>
                        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                          {bundle.shift.startTime} – {bundle.shift.endTime}
                          {stCode ? ` • Postazione ${stCode}` : ''}
                          {loc ? ` • ${loc}` : ''}
                        </p>
                        {bundle.shift.id !== undefined && (
                          <button
                            type="button"
                            onClick={() => onOpenSavedShift(bundle.shift.id!)}
                            className="px-3 py-1.5 rounded-xl text-xs font-semibold"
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

                  const orderedStations = getOrderedStations(bundle);
                  const stationsText =
                    orderedStations.length === 0
                      ? 'Nessuna postazione assegnata'
                      : orderedStations
                          .map((s) => `${s.stationCode} (${s.vehicleType}${s.checklistDone ? ' ✓' : ''})`)
                          .join(' → ');
                  const countLabel = isOnlySecondari(bundle)
                    ? `${getSecondaryTrips(bundle).length} uscite`
                    : `${getEmergencyInterventions(bundle).length} interventi`;

                  return (
                    <div key={bundle.shift.id ?? idx} className="space-y-1.5">
                      <p className="text-xs font-medium">
                        {SHIFT_KIND_LABELS[shiftKindFromCode(bundle.shift.kind)]} •{' '}
                        {shiftStatusLabel(bundle.shift.status)}
                      </p>
                      <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                        {stationsText} • {countLabel}
                      </p>
                      {bundle.shift.id !== undefined && (
                        <button
                          type="button"
                          onClick={() => onOpenSavedShift(bundle.shift.id!)}
                          className="px-3 py-1.5 rounded-xl text-xs font-semibold"
                          style={{
                            backgroundColor: 'var(--cv-primary)',
                            color: 'var(--cv-on-primary)',
                          }}
                        >
                          Apri dettaglio guardia
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            ) : (
              renderedItem.autoScheduled && (
                <div className="space-y-2">
                  <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    {SHIFT_KIND_LABELS[renderedItem.autoScheduled.kind]} — non ancora segnata
                  </p>
                  <button
                    type="button"
                    onClick={() =>
                      onOpenOrCreateScheduled(
                        renderedItem.dateIso,
                        renderedItem.autoScheduled!.kind,
                        renderedItem.autoScheduled!.startTime,
                        renderedItem.autoScheduled!.endTime
                      )
                    }
                    className="px-3 py-1.5 rounded-xl text-xs font-semibold"
                    style={{
                      backgroundColor: 'var(--cv-primary)',
                      color: 'var(--cv-on-primary)',
                    }}
                  >
                    Segna postazione / assenza
                  </button>
                </div>
              )
            )}
          </div>
        )}
      </CvCollapsible>
    </section>
  );
}

function LegendItem({ color, label }: { color: string; label: string }) {
  return (
    <div className="flex items-center gap-1">
      <span className="w-[11px] h-[11px] rounded-[3px] inline-block" style={{ backgroundColor: color }} />
      <span className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
        {label}
      </span>
    </div>
  );
}
