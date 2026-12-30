import { ChevronLeft, ChevronRight } from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  buildReportExportData,
  type ReportExportData,
  type ReportScope,
} from '../../data/export/reportExportModels.ts';
import {
  STATS_PERIOD_LABELS,
  type AppSettings,
  type CustomEquipmentEntity,
  type DetailedStatsUi,
  type ShiftWithDetails,
  type StatsPeriod,
  type TppProgressUi,
  type UsageStatItem,
} from '../../data/models.ts';
import {
  addMonths,
  formatMonthYearIt,
  parseIsoDate,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import { computeStatsForPeriod } from '../../data/stats/statsEngine.ts';
import { CvSegmentedTabs, ShiftColorBox } from '../components/CvComponents.tsx';
import { ExportReportDialog } from '../components/ExportReportDialog.tsx';
import {
  COLOR_AVANZATA_RED,
  COLOR_BASE_BLUE,
  COLOR_GRAY_SHIFT,
  COLOR_SECONDARI_GREEN,
  returnOutcomeColors,
  serviceBucketColor,
  severityColors,
} from '../themeColors.ts';

interface ChartSegment {
  key: string;
  label: string;
  count: number;
  color: string;
}

const PERIOD_OPTIONS: ReadonlyArray<{ value: StatsPeriod; label: string }> = [
  { value: 'TOTAL', label: STATS_PERIOD_LABELS.TOTAL },
  { value: 'YEAR', label: STATS_PERIOD_LABELS.YEAR },
  { value: 'MONTH', label: STATS_PERIOD_LABELS.MONTH },
];

export function StatsScreen({
  allShifts,
  customEquipment,
  settings,
  tppProgress,
  todayIso,
  isDarkTheme,
  selectedPeriod: controlledPeriod,
  onChangePeriod,
  selectedYear: controlledYear,
  onChangeYear,
  selectedMonth: controlledMonth,
  onChangeMonth,
}: {
  allShifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  settings: AppSettings;
  tppProgress: TppProgressUi;
  todayIso: IsoDate;
  isDarkTheme: boolean;
  selectedPeriod?: StatsPeriod;
  onChangePeriod?: (p: StatsPeriod) => void;
  selectedYear?: number;
  onChangeYear?: (y: number) => void;
  selectedMonth?: { year: number; month: number };
  onChangeMonth?: (m: { year: number; month: number }) => void;
}) {
  const todayParts = parseIsoDate(todayIso) ?? { year: 2026, month: 12, day: 15 };
  const [localPeriod, setLocalPeriod] = useState<StatsPeriod>('TOTAL');
  const [localYear, setLocalYear] = useState<number>(todayParts.year);
  const [localMonth, setLocalMonth] = useState<{ year: number; month: number }>({
    year: todayParts.year,
    month: todayParts.month,
  });
  const selectedPeriod = controlledPeriod ?? localPeriod;
  const setSelectedPeriod = onChangePeriod ?? setLocalPeriod;
  const selectedYear = controlledYear ?? localYear;
  const setSelectedYear = (updater: number | ((prev: number) => number)) => {
    const next = typeof updater === 'function' ? updater(selectedYear) : updater;
    if (onChangeYear) onChangeYear(next);
    else setLocalYear(next);
  };
  const selectedMonth = controlledMonth ?? localMonth;
  const setSelectedMonth = (
    updater:
      | { year: number; month: number }
      | ((prev: { year: number; month: number }) => { year: number; month: number })
  ) => {
    const next = typeof updater === 'function' ? updater(selectedMonth) : updater;
    if (onChangeMonth) onChangeMonth(next);
    else setLocalMonth(next);
  };
  const [exportData, setExportData] = useState<ReportExportData | null>(null);

  const stats = useMemo(
    () =>
      computeStatsForPeriod(
        allShifts,
        customEquipment,
        selectedPeriod,
        selectedPeriod === 'MONTH' ? selectedMonth.year : selectedYear,
        selectedMonth.month,
        todayIso
      ),
    [allShifts, customEquipment, selectedPeriod, selectedYear, selectedMonth, todayIso]
  );

  const handleOpenExport = () => {
    const scope: ReportScope =
      selectedPeriod === 'TOTAL'
        ? { type: 'total' }
        : selectedPeriod === 'YEAR'
          ? { type: 'year', year: selectedYear }
          : { type: 'month', year: selectedMonth.year, month: selectedMonth.month };

    setExportData(
      buildReportExportData({
        scope,
        allShifts,
        customEquipment,
        settings,
        tppProgress,
        todayIso,
      })
    );
  };

  return (
    <div className="max-w-lg mx-auto px-4 safe-top-pad safe-bottom-tabbar space-y-4">
      <header className="pt-1 space-y-2.5">
        <div className="flex items-center justify-between gap-2">
          <h1 className="text-2xl font-bold">Statistiche</h1>
          <button
            type="button"
            onClick={handleOpenExport}
            className="px-3.5 py-1.5 rounded-xl text-xs font-bold transition-opacity active:opacity-80"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            Esporta
          </button>
        </div>

        <CvSegmentedTabs
          options={PERIOD_OPTIONS}
          selected={selectedPeriod}
          onSelect={setSelectedPeriod}
        />

        {selectedPeriod !== 'TOTAL' && (
          <div
            className="rounded-xl px-2 py-1.5 border flex items-center justify-between"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <button
              type="button"
              onClick={() => {
                if (selectedPeriod === 'YEAR') setSelectedYear((y) => y - 1);
                else setSelectedMonth((m) => addMonths(m.year, m.month, -1));
              }}
              className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
              aria-label="Periodo precedente"
            >
              <ChevronLeft size={18} />
            </button>
            <span className="text-sm font-bold">
              {selectedPeriod === 'YEAR'
                ? `Anno ${selectedYear}`
                : formatMonthYearIt(selectedMonth.year, selectedMonth.month)}
            </span>
            <button
              type="button"
              onClick={() => {
                if (selectedPeriod === 'YEAR') setSelectedYear((y) => y + 1);
                else setSelectedMonth((m) => addMonths(m.year, m.month, 1));
              }}
              className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
              aria-label="Periodo successivo"
            >
              <ChevronRight size={18} />
            </button>
          </div>
        )}
      </header>

      <div
        key={`${selectedPeriod}-${selectedYear}-${selectedMonth.year}-${selectedMonth.month}`}
        className="space-y-4 cv-anim-fade"
      >
        <div className="grid grid-cols-2 gap-2.5">
        <div
          className="rounded-2xl p-3.5 border"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Guardie
          </p>
          <p className="text-2xl font-bold mt-0.5 tabular-nums">{stats.totalActiveShifts}</p>
        </div>
        <div
          className="rounded-2xl p-3.5 border"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Interventi
          </p>
          <p className="text-2xl font-bold mt-0.5 tabular-nums">{stats.totalInterventions}</p>
        </div>
      </div>

      <InteractiveSegmentedBarCard
        title="Avanzate vs Basi"
        subtitle="Tocca una sezione della barra per vedere il numero esatto"
        emptyMessage="Assegna almeno una postazione a una guardia nel periodo selezionato."
        segments={[
          { key: 'base', label: 'Base (MSB)', count: stats.baseCount, color: COLOR_BASE_BLUE },
          {
            key: 'avanzata',
            label: 'Avanzata (MSA)',
            count: stats.avanzataCount,
            color: COLOR_AVANZATA_RED,
          },
          {
            key: 'secondari',
            label: 'Secondari',
            count: stats.secondariCount,
            color: COLOR_SECONDARI_GREEN,
          },
        ]}
        footerNote={`Assenti / Senza postazione: ${stats.unassignedOrAbsentCount}`}
      />

      <InteractiveSegmentedBarCard
        title="Codici di chiamata (%)"
        subtitle="Tocca un colore nella barra per vedere il numero di interventi"
        emptyMessage="Nessun intervento registrato nel periodo selezionato."
        segments={[
          { key: 'rosso', label: 'Rosso', count: stats.callRosso, color: severityColors('Rosso').bg },
          {
            key: 'giallo',
            label: 'Giallo',
            count: stats.callGiallo,
            color: severityColors('Giallo').bg,
          },
          { key: 'verde', label: 'Verde', count: stats.callVerde, color: severityColors('Verde').bg },
          { key: 'bianco', label: 'Bianco', count: stats.callBianco, color: '#B0BEC5' },
        ]}
      />

      <InteractiveSegmentedBarCard
        title="Codici di rientro"
        subtitle="Tocca un colore nella barra per vedere il numero esatto"
        emptyMessage="Nessun codice di rientro registrato nel periodo selezionato."
        segments={[
          {
            key: 'nero',
            label: 'Nero',
            count: stats.returnNero,
            color: returnOutcomeColors('Nero').bg,
          },
          {
            key: 'rosso',
            label: 'Rosso',
            count: stats.returnRosso,
            color: returnOutcomeColors('Rosso').bg,
          },
          {
            key: 'giallo',
            label: 'Giallo',
            count: stats.returnGiallo,
            color: returnOutcomeColors('Giallo').bg,
          },
          {
            key: 'verde',
            label: 'Verde',
            count: stats.returnVerde,
            color: returnOutcomeColors('Verde').bg,
          },
          { key: 'bianco', label: 'Bianco', count: stats.returnBianco, color: '#B0BEC5' },
        ]}
      />

      <UsageRankingCard
        title="Utilizzo presidi — Base (MSB)"
        accentColor={COLOR_BASE_BLUE}
        emptyMessage="Nessun presidio Base registrato nel periodo selezionato."
        items={stats.baseEquipmentUsage}
      />

      <UsageRankingCard
        title="Utilizzo presidi — Avanzata (MSA)"
        accentColor={COLOR_AVANZATA_RED}
        emptyMessage="Nessun presidio Avanzata registrato nel periodo selezionato."
        items={stats.advancedEquipmentUsage}
      />

      <UsageRankingCard
        title="Prestazioni 118 più frequenti"
        accentColor="var(--cv-primary)"
        emptyMessage="Nessuna prestazione registrata nel periodo selezionato."
        items={stats.procedureUsage.slice(0, 10)}
      />

      <UsageRankingCard
        title="Classi di patologia (Tab. A)"
        accentColor={COLOR_GRAY_SHIFT}
        emptyMessage="Nessuna classe patologia registrata nel periodo selezionato."
        items={stats.pathologyClassUsage.slice(0, 10)}
      />

        <InterventionsPerShiftCard
          period={selectedPeriod}
          stats={stats}
          isDarkTheme={isDarkTheme}
        />
      </div>

      {exportData && (
        <ExportReportDialog
          data={exportData}
          initialDarkTheme={isDarkTheme}
          onClose={() => setExportData(null)}
        />
      )}
    </div>
  );
}

function InteractiveSegmentedBarCard({
  title,
  subtitle,
  emptyMessage,
  segments,
  footerNote,
}: {
  title: string;
  subtitle: string;
  emptyMessage: string;
  segments: ChartSegment[];
  footerNote?: string;
}) {
  const [selectedKey, setSelectedKey] = useState<string | null>(null);
  const nonZero = segments.filter((s) => s.count > 0);
  const total = nonZero.reduce((sum, s) => sum + s.count, 0);
  const selectedSegment = nonZero.find((s) => s.key === selectedKey) ?? null;

  return (
    <section
      className="rounded-2xl p-4 border space-y-2.5"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <div>
        <h2 className="text-base font-semibold">{title}</h2>
        <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {subtitle}
        </p>
      </div>

      {total === 0 ? (
        <>
          <div
            className="w-full h-4 rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
          />
          <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {emptyMessage}
          </p>
        </>
      ) : (
        <>
          <div className="w-full h-6 rounded-full overflow-hidden flex gap-0.5">
            {nonZero.map((seg) => {
              const isSel = selectedKey === seg.key;
              return (
                <button
                  key={seg.key}
                  type="button"
                  onClick={() => setSelectedKey(isSel ? null : seg.key)}
                  className="h-full transition-opacity"
                  style={{
                    flexGrow: seg.count,
                    backgroundColor: seg.color,
                    outline: isSel ? '2px solid var(--cv-on-surface)' : 'none',
                    outlineOffset: '-2px',
                  }}
                  aria-label={`${seg.label}: ${seg.count}`}
                />
              );
            })}
          </div>

          <div className="flex flex-wrap gap-2">
            {segments.map((seg) => {
              const pct = Math.floor((seg.count * 100) / total);
              const isSel = selectedKey === seg.key;
              return (
                <button
                  key={seg.key}
                  type="button"
                  disabled={seg.count === 0}
                  onClick={() => setSelectedKey(isSel ? null : seg.key)}
                  className="flex items-center gap-1.5 px-2 py-1 rounded-lg text-[11px]"
                  style={{
                    backgroundColor: isSel ? 'var(--cv-primary-container)' : 'transparent',
                    color: isSel ? 'var(--cv-on-primary-container)' : 'var(--cv-on-surface)',
                    fontWeight: isSel ? 700 : 500,
                  }}
                >
                  <span
                    className="w-2.5 h-2.5 rounded-[3px] inline-block"
                    style={{ backgroundColor: seg.color }}
                  />
                  <span>
                    {seg.label} {pct}%
                  </span>
                </button>
              );
            })}
          </div>

          {selectedSegment && (
            <div
              className="rounded-xl px-3 py-2 text-xs font-bold"
              style={{ backgroundColor: 'var(--cv-surface-variant)' }}
            >
              {selectedSegment.label}: {selectedSegment.count} su {total} (
              {Math.floor((selectedSegment.count * 100) / total)}%)
            </div>
          )}
        </>
      )}

      {footerNote && (
        <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {footerNote}
        </p>
      )}
    </section>
  );
}

function UsageRankingCard({
  title,
  accentColor,
  emptyMessage,
  items,
}: {
  title: string;
  accentColor: string;
  emptyMessage: string;
  items: UsageStatItem[];
}) {
  const maxCount = Math.max(1, ...items.map((i) => i.count));

  return (
    <section
      className="rounded-2xl p-4 border space-y-2.5"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <div className="flex items-center gap-2">
        <span
          className="w-2.5 h-2.5 rounded-[3px] inline-block"
          style={{ backgroundColor: accentColor }}
        />
        <h2 className="text-base font-semibold">{title}</h2>
      </div>

      {items.length === 0 ? (
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {emptyMessage}
        </p>
      ) : (
        <div className="space-y-2.5">
          {items.map((item) => (
            <div key={item.label} className="space-y-1">
              <div className="flex items-baseline justify-between gap-2 text-xs">
                <span className="font-medium flex-1">{item.label}</span>
                <span
                  className="font-bold tabular-nums"
                  style={{
                    color:
                      accentColor === COLOR_GRAY_SHIFT ? 'var(--cv-on-surface-variant)' : accentColor,
                  }}
                >
                  {item.count}
                </span>
              </div>
              <div
                className="w-full h-[7px] rounded-full overflow-hidden"
                style={{
                  backgroundColor: `color-mix(in srgb, ${accentColor} 16%, var(--cv-surface-variant))`,
                }}
              >
                <div
                  className="h-full rounded-full"
                  style={{
                    width: `${(item.count / maxCount) * 100}%`,
                    backgroundColor: accentColor,
                  }}
                />
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

function InterventionsPerShiftCard({
  period,
  stats,
  isDarkTheme,
}: {
  period: StatsPeriod;
  stats: DetailedStatsUi;
  isDarkTheme: boolean;
}) {
  const baseColor = serviceBucketColor('BASE', isDarkTheme);
  const advColor = serviceBucketColor('AVANZATA', isDarkTheme);
  const fmt = (v: number) => v.toFixed(1).replace('.', ',');

  const maxCount = Math.max(1, ...stats.shiftBars.map((b) => b.interventionCount));

  return (
    <section
      className="rounded-2xl p-4 border space-y-3"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <div>
        <h2 className="text-base font-semibold">Interventi per guardia</h2>
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {period === 'MONTH'
            ? 'Ogni barra corrisponde a una guardia del mese (colore postazione)'
            : 'Media interventi per guardia nel periodo (seleziona Mese per il dettaglio)'}
        </p>
      </div>

      {period !== 'MONTH' ? (
        <div className="space-y-2.5">
          <div
            className="rounded-xl p-3.5 flex items-center justify-between gap-2"
            style={{
              backgroundColor: 'color-mix(in srgb, var(--cv-primary-container) 55%, transparent)',
            }}
          >
            <div>
              <p className="text-sm font-semibold">Media generale</p>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {stats.totalInterventions} interventi su {stats.baseCount + stats.avanzataCount}{' '}
                guardie 118
              </p>
            </div>
            <span className="text-base font-bold" style={{ color: 'var(--cv-primary)' }}>
              {fmt(stats.avgInterventionsPerShift)} / guardia
            </span>
          </div>

          <div className="grid grid-cols-2 gap-2.5">
            <div
              className="rounded-xl p-3"
              style={{ backgroundColor: `color-mix(in srgb, ${baseColor} 15%, transparent)` }}
            >
              <p className="text-xs font-bold" style={{ color: baseColor }}>
                Media Base
              </p>
              <p className="text-sm font-bold mt-0.5">
                {fmt(stats.avgBaseInterventions)} int./guardia
              </p>
            </div>
            <div
              className="rounded-xl p-3"
              style={{ backgroundColor: `color-mix(in srgb, ${advColor} 15%, transparent)` }}
            >
              <p className="text-xs font-bold" style={{ color: advColor }}>
                Media Avanzata
              </p>
              <p className="text-sm font-bold mt-0.5">
                {fmt(stats.avgAvanzataInterventions)} int./guardia
              </p>
            </div>
          </div>
        </div>
      ) : stats.shiftBars.length === 0 ? (
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Nessuna guardia 118 con postazione assegnata nel mese selezionato.
        </p>
      ) : (
        <div className="space-y-3">
          <div className="flex items-end gap-3 overflow-x-auto pb-1">
            {stats.shiftBars.map((bar, idx) => {
              const primaryColor = bar.primaryBucket
                ? serviceBucketColor(bar.primaryBucket, isDarkTheme)
                : COLOR_GRAY_SHIFT;
              const secondaryColor = bar.secondaryBucket
                ? serviceBucketColor(bar.secondaryBucket, isDarkTheme)
                : null;
              const frac =
                bar.interventionCount === 0
                  ? 0.08
                  : Math.max(0.14, bar.interventionCount / maxCount);
              const dp = parseIsoDate(bar.dateIso);
              const dateLabel = dp
                ? `${dp.day < 10 ? '0' + dp.day : dp.day}/${dp.month < 10 ? '0' + dp.month : dp.month}`
                : bar.dateIso.slice(-5);

              return (
                <div
                  key={`${bar.dateIso}-${idx}`}
                  className="w-[52px] shrink-0 flex flex-col items-center"
                >
                  <span className="text-xs font-bold mb-1" style={{ color: primaryColor }}>
                    {bar.interventionCount}
                  </span>
                  <div className="h-[120px] flex items-end justify-center">
                    <ShiftColorBox
                      primaryColor={primaryColor}
                      secondaryColor={secondaryColor}
                      className="w-7 rounded-md"
                      style={{ height: `${Math.round(120 * frac)}px` }}
                    />
                  </div>
                  <span className="text-[11px] font-semibold mt-1.5">{dateLabel}</span>
                  <span
                    className="text-[10px] truncate max-w-full text-center"
                    style={{ color: 'var(--cv-on-surface-variant)' }}
                  >
                    {bar.stationLabel}
                  </span>
                </div>
              );
            })}
          </div>

          <div className="flex items-center gap-3 text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-[3px] inline-block" style={{ backgroundColor: baseColor }} />
              Base
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-[3px] inline-block" style={{ backgroundColor: advColor }} />
              Avanzata
            </span>
          </div>

          <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Media del mese: {fmt(stats.avgInterventionsPerShift)} interventi/guardia
          </p>
        </div>
      )}
    </section>
  );
}
