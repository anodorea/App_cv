import {
  AlertTriangle,
  CheckCircle2,
  Circle,
  Edit2,
  Plus,
  RotateCcw,
  Trash2,
  X,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  GEAR_MAINTENANCE_TYPES,
  gearMaintenanceTypeFromCode,
  type DpiWashItem,
  type GearChecklistItem,
  type GearMaintenanceTypeCode,
  type GearTrackerState,
} from '../../data/gear/gearTracker.ts';
import { formatDateIt, isValidIsoDate } from '../../data/schedule/dateUtils.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvCompactTopBar, CvSegmentedTabs } from '../components/CvComponents.tsx';

type GearTab = 'CHECKLIST' | 'DPI';

const GEAR_TABS: ReadonlyArray<{ value: GearTab; label: string }> = [
  { value: 'CHECKLIST', label: 'Checklist guardia' },
  { value: 'DPI', label: 'Manutenzione & DPI' },
];

export function GearTrackerScreen({
  state,
  onBack,
  onToggleChecklistItem,
  onResetChecklist,
  onSaveChecklistItem,
  onDeleteChecklistItem,
  onIncrementDpiWash,
  onDecrementDpiWash,
  onToggleDpiNeedsMaintenance,
  onSaveDpiItem,
  onDeleteDpiItem,
}: {
  state: GearTrackerState;
  onBack: () => void;
  onToggleChecklistItem: (id: string) => void;
  onResetChecklist: (markUsedForMaintenance: boolean) => void;
  onSaveChecklistItem: (id: string | null, label: string, linkedDpiIds: string[]) => void;
  onDeleteChecklistItem: (id: string) => void;
  onIncrementDpiWash: (id: string) => void;
  onDecrementDpiWash: (id: string) => void;
  onToggleDpiNeedsMaintenance: (id: string) => void;
  onSaveDpiItem: (params: {
    id: string | null;
    name: string;
    maxWashes: number;
    washCount: number;
    maintenanceType: string;
    addToChecklist: boolean;
  }) => void;
  onDeleteDpiItem: (id: string) => void;
}) {
  const [selectedTab, setSelectedTab] = useState<GearTab>('CHECKLIST');
  const [showChecklistDialog, setShowChecklistDialog] = useState(false);
  const [editingChecklist, setEditingChecklist] = useState<GearChecklistItem | null>(null);
  const [showEndShiftReset, setShowEndShiftReset] = useState(false);
  const [showDpiDialog, setShowDpiDialog] = useState(false);
  const [editingDpi, setEditingDpi] = useState<DpiWashItem | null>(null);
  const [pendingDeleteDpi, setPendingDeleteDpi] = useState<DpiWashItem | null>(null);

  useModalLock(() => setShowEndShiftReset(false), showEndShiftReset);
  useModalLock(() => setPendingDeleteDpi(null), pendingDeleteDpi !== null);

  const dpiById = useMemo(
    () => new Map(state.dpiItems.map((d) => [d.id, d])),
    [state.dpiItems]
  );

  const linkedChecklistByDpiId = useMemo(() => {
    const map = new Map<string, string[]>();
    for (const chk of state.checklist) {
      for (const did of chk.linkedDpiIds) {
        const list = map.get(did);
        if (list) list.push(chk.label);
        else map.set(did, [chk.label]);
      }
    }
    return map;
  }, [state.checklist]);

  const totalCount = state.checklist.length;
  const checkedCount = state.checklist.filter((c) => c.checked).length;
  const progress = totalCount > 0 ? checkedCount / totalCount : 0;
  const allReady = totalCount > 0 && checkedCount === totalCount;

  const pendingLinkedCount = useMemo(() => {
    const ids = new Set<string>();
    for (const c of state.checklist) {
      for (const id of c.linkedDpiIds) ids.add(id);
    }
    let count = 0;
    for (const id of ids) {
      if (dpiById.get(id)?.needsMaintenance) count++;
    }
    return count;
  }, [state.checklist, dpiById]);

  const sortedDpi = useMemo(
    () =>
      [...state.dpiItems].sort((a, b) =>
        a.needsMaintenance === b.needsMaintenance ? 0 : a.needsMaintenance ? -1 : 1
      ),
    [state.dpiItems]
  );

  const pendingCount = state.dpiItems.filter((d) => d.needsMaintenance).length;
  const overLimitCount = state.dpiItems.filter((d) => d.washCount >= d.maxWashes).length;
  const nearLimitCount = state.dpiItems.filter((d) => {
    const maxSafe = Math.max(1, d.maxWashes);
    return d.washCount < d.maxWashes && d.washCount / maxSafe >= 0.8;
  }).length;

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Impostazioni" title="Equipaggiamento & DPI" onBack={onBack} />

      <div className="px-4 pt-3 pb-2">
        <CvSegmentedTabs options={GEAR_TABS} selected={selectedTab} onSelect={setSelectedTab} />
      </div>

      <div key={selectedTab} className="px-4 pt-2 space-y-3 cv-anim-fade">
        {selectedTab === 'CHECKLIST' ? (
          <>
            <section
              className="rounded-2xl p-4 border space-y-3"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="flex items-center justify-between">
                <h2
                  className="text-base font-semibold"
                  style={{ color: allReady ? 'var(--cv-primary)' : 'var(--cv-on-surface)' }}
                >
                  {allReady ? 'Tutto pronto per la guardia' : `Pronti: ${checkedCount} / ${totalCount}`}
                </h2>
                <span className="text-sm font-bold" style={{ color: 'var(--cv-primary)' }}>
                  {Math.round(progress * 100)}%
                </span>
              </div>

              <div
                className="w-full h-2 rounded-full overflow-hidden"
                style={{ backgroundColor: 'color-mix(in srgb, var(--cv-selected) 16%, transparent)' }}
              >
                <div
                  className="h-full rounded-full transition-all"
                  style={{ width: `${progress * 100}%`, backgroundColor: 'var(--cv-selected)' }}
                />
              </div>

              {pendingLinkedCount > 0 && (
                <button
                  type="button"
                  onClick={() => setSelectedTab('DPI')}
                  className="w-full rounded-xl px-3 py-2 flex items-center gap-2 text-left text-xs font-medium"
                  style={{ backgroundColor: 'rgba(249, 168, 37, 0.18)' }}
                >
                  <AlertTriangle size={15} style={{ color: '#F9A825' }} className="shrink-0" />
                  <span>{pendingLinkedCount} dotazioni collegate richiedono manutenzione →</span>
                </button>
              )}

              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setEditingChecklist(null);
                    setShowChecklistDialog(true);
                  }}
                  className="py-2 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5"
                  style={{ backgroundColor: 'var(--cv-primary)', color: 'var(--cv-on-primary)' }}
                >
                  <Plus size={15} />
                  Voce
                </button>
                <button
                  type="button"
                  disabled={checkedCount === 0}
                  onClick={() => {
                    const hasCheckedLinked = state.checklist.some(
                      (c) => c.checked && c.linkedDpiIds.some((id) => dpiById.has(id))
                    );
                    if (hasCheckedLinked) setShowEndShiftReset(true);
                    else onResetChecklist(false);
                  }}
                  className="py-2 rounded-xl text-xs font-semibold border flex items-center justify-center gap-1.5 disabled:opacity-40"
                  style={{ borderColor: 'var(--cv-border)' }}
                >
                  <RotateCcw size={15} />
                  Azzera
                </button>
              </div>
            </section>

            {state.checklist.length === 0 ? (
              <div
                className="rounded-2xl p-4 border text-xs"
                style={{
                  backgroundColor: 'var(--cv-surface)',
                  borderColor: 'var(--cv-border)',
                  color: 'var(--cv-on-surface-variant)',
                }}
              >
                Nessuna voce nella checklist. Aggiungine una con + Voce.
              </div>
            ) : (
              state.checklist.map((item) => {
                const linkedItems = item.linkedDpiIds
                  .map((id) => dpiById.get(id))
                  .filter((d): d is DpiWashItem => d !== undefined);

                return (
                  <div
                    key={item.id}
                    className="rounded-2xl p-3 border space-y-2"
                    style={{
                      backgroundColor: 'var(--cv-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => onToggleChecklistItem(item.id)}
                        className="flex-1 flex items-center gap-2.5 text-left"
                      >
                        {item.checked ? (
                          <CheckCircle2 size={20} style={{ color: 'var(--cv-selected)' }} />
                        ) : (
                          <Circle size={20} style={{ color: 'var(--cv-on-surface-variant)' }} />
                        )}
                        <span
                          className={`text-sm ${item.checked ? 'line-through opacity-65' : 'font-medium'}`}
                        >
                          {item.label}
                        </span>
                      </button>

                      <button
                        type="button"
                        onClick={() => {
                          setEditingChecklist(item);
                          setShowChecklistDialog(true);
                        }}
                        className="min-w-[40px] min-h-[40px] -my-1 flex items-center justify-center rounded-lg"
                        aria-label="Modifica e collega"
                      >
                        <Edit2 size={15} style={{ color: 'var(--cv-on-surface-variant)' }} />
                      </button>
                      <button
                        type="button"
                        onClick={() => onDeleteChecklistItem(item.id)}
                        className="min-w-[40px] min-h-[40px] -my-1 flex items-center justify-center rounded-lg"
                        aria-label="Elimina voce"
                      >
                        <Trash2 size={15} style={{ color: 'var(--cv-on-surface-variant)' }} />
                      </button>
                    </div>

                    {linkedItems.length > 0 && (
                      <div className="flex flex-wrap gap-1.5 pl-7">
                        {linkedItems.map((dpi) => {
                          const mType = gearMaintenanceTypeFromCode(dpi.maintenanceType);
                          const maxSafe = Math.max(1, dpi.maxWashes);
                          const isOver = dpi.washCount >= maxSafe;
                          const badgeBg = isOver
                            ? '#C62828'
                            : dpi.needsMaintenance
                              ? '#F9A825'
                              : 'var(--cv-surface-variant)';
                          const badgeFg = isOver
                            ? '#FFFFFF'
                            : dpi.needsMaintenance
                              ? '#1A1400'
                              : 'var(--cv-on-surface-variant)';
                          const shortStatus = dpi.needsMaintenance
                            ? mType.pendingLabel
                            : isOver
                              ? `${dpi.washCount}/${maxSafe} !`
                              : `${dpi.washCount}/${maxSafe}`;

                          return (
                            <button
                              key={dpi.id}
                              type="button"
                              onClick={() => setSelectedTab('DPI')}
                              className="px-2 py-0.5 rounded-lg text-[11px] font-semibold"
                              style={{ backgroundColor: badgeBg, color: badgeFg }}
                            >
                              {dpi.name} • {shortStatus}
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </div>
                );
              })
            )}
          </>
        ) : (
          <>
            <section
              className="rounded-2xl p-4 border flex items-center justify-between gap-2"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="space-y-0.5">
                <h2 className="text-base font-semibold">
                  {state.dpiItems.length} dotazioni monitorate
                </h2>
                <p
                  className="text-xs font-medium"
                  style={{
                    color:
                      overLimitCount > 0
                        ? 'var(--cv-error)'
                        : pendingCount > 0 || nearLimitCount > 0
                          ? '#F9A825'
                          : 'var(--cv-on-surface-variant)',
                  }}
                >
                  {pendingCount > 0
                    ? `${pendingCount} da lavare o controllare`
                    : overLimitCount > 0
                      ? `${overLimitCount} oltre il limite cicli`
                      : nearLimitCount > 0
                        ? `${nearLimitCount} vicini al limite cicli`
                        : 'Tutto pulito ed entro i cicli consigliati'}
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setEditingDpi(null);
                  setShowDpiDialog(true);
                }}
                className="px-3 py-2 rounded-xl text-xs font-bold flex items-center gap-1 shrink-0"
                style={{ backgroundColor: 'var(--cv-primary)', color: 'var(--cv-on-primary)' }}
              >
                <Plus size={15} />
                Voce
              </button>
            </section>

            {sortedDpi.map((item) => {
              const mType = gearMaintenanceTypeFromCode(item.maintenanceType);
              const maxSafe = Math.max(1, item.maxWashes);
              const ratio = item.washCount / maxSafe;
              const isOver = item.washCount >= maxSafe;
              const isNear = !isOver && ratio >= 0.8;
              const statusColor = isOver
                ? '#C62828'
                : isNear || item.needsMaintenance
                  ? '#F9A825'
                  : 'var(--cv-selected)';
              const linkedLabels = linkedChecklistByDpiId.get(item.id) ?? [];

              return (
                <section
                  key={item.id}
                  className="rounded-2xl p-4 border space-y-2.5"
                  style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h3 className="text-base font-semibold">{item.name}</h3>
                      <div className="flex flex-wrap gap-1.5 mt-1">
                        <span
                          className="px-2 py-0.5 rounded-md text-[10px] font-semibold"
                          style={{
                            backgroundColor: 'var(--cv-surface-variant)',
                            color: 'var(--cv-on-surface-variant)',
                          }}
                        >
                          {mType.label}
                        </span>
                        <button
                          type="button"
                          onClick={() => onToggleDpiNeedsMaintenance(item.id)}
                          className="px-2 py-0.5 rounded-md text-[10px] font-bold"
                          style={{
                            backgroundColor: item.needsMaintenance
                              ? '#F9A825'
                              : 'color-mix(in srgb, var(--cv-selected) 16%, transparent)',
                            color: item.needsMaintenance ? '#1A1400' : 'var(--cv-primary)',
                          }}
                        >
                          {item.needsMaintenance ? mType.pendingLabel : 'Pronto ✓'}
                        </button>
                      </div>
                    </div>

                    <div className="flex items-center gap-0.5">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingDpi(item);
                          setShowDpiDialog(true);
                        }}
                        className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
                        aria-label="Modifica dotazione"
                      >
                        <Edit2 size={15} style={{ color: 'var(--cv-on-surface-variant)' }} />
                      </button>
                      <button
                        type="button"
                        onClick={() => setPendingDeleteDpi(item)}
                        className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
                        style={{ color: 'var(--cv-error)' }}
                        aria-label="Elimina dotazione"
                      >
                        <Trash2 size={15} />
                      </button>
                    </div>
                  </div>

                  <div className="space-y-1">
                    <div className="flex justify-between text-xs font-semibold">
                      <span>
                        Cicli: {item.washCount} / {maxSafe}
                      </span>
                      {item.lastWashIso && isValidIsoDate(item.lastWashIso) && (
                        <span style={{ color: 'var(--cv-on-surface-variant)' }}>
                          {mType.lastDonePrefix}: {formatDateIt(item.lastWashIso)}
                        </span>
                      )}
                    </div>
                    <div
                      className="w-full h-2 rounded-full overflow-hidden"
                      style={{
                        backgroundColor: `color-mix(in srgb, ${statusColor} 18%, var(--cv-surface-variant))`,
                      }}
                    >
                      <div
                        className="h-full rounded-full transition-all"
                        style={{
                          width: `${Math.min(100, ratio * 100)}%`,
                          backgroundColor: statusColor,
                        }}
                      />
                    </div>
                  </div>

                  {isOver && (
                    <p className="text-[11px] font-semibold" style={{ color: 'var(--cv-error)' }}>
                      {mType.limitReachedMessage}
                    </p>
                  )}

                  {linkedLabels.length > 0 && (
                    <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                      Checklist collegata: {linkedLabels.join(', ')}
                    </p>
                  )}

                  <div className="flex gap-2 pt-0.5">
                    <button
                      type="button"
                      disabled={item.washCount === 0}
                      onClick={() => onDecrementDpiWash(item.id)}
                      className="px-3.5 py-2 rounded-xl border text-xs font-semibold disabled:opacity-40"
                      style={{ borderColor: 'var(--cv-border)' }}
                    >
                      -1
                    </button>
                    <button
                      type="button"
                      onClick={() => onIncrementDpiWash(item.id)}
                      className="flex-1 py-2 rounded-xl text-xs font-bold"
                      style={{
                        backgroundColor: 'var(--cv-selected)',
                        color: 'var(--cv-on-selected)',
                      }}
                    >
                      {mType.actionButtonLabel}
                    </button>
                  </div>
                </section>
              );
            })}
          </>
        )}
      </div>

      {showChecklistDialog && (
        <ChecklistItemDialog
          existing={editingChecklist}
          dpiItems={state.dpiItems}
          onClose={() => setShowChecklistDialog(false)}
          onConfirm={(label, linkedIds) => {
            onSaveChecklistItem(editingChecklist?.id ?? null, label, linkedIds);
            setShowChecklistDialog(false);
          }}
        />
      )}

      {showEndShiftReset && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
          onClick={() => setShowEndShiftReset(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Fine guardia"
            className="w-full max-w-sm max-h-[85dvh] overflow-y-auto overscroll-contain rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-base font-bold">Fine guardia</h3>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Vuoi segnare i capi e l&apos;equipaggiamento usati in questa guardia come da lavare /
              controllare prima di azzerare le spunte?
            </p>
            <div className="flex flex-wrap justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowEndShiftReset(false)}
                className="px-3 py-2 rounded-xl text-xs font-semibold border"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Annulla
              </button>
              <button
                type="button"
                onClick={() => {
                  setShowEndShiftReset(false);
                  onResetChecklist(false);
                }}
                className="px-3 py-2 rounded-xl text-xs font-semibold border"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Solo azzera
              </button>
              <button
                type="button"
                onClick={() => {
                  setShowEndShiftReset(false);
                  onResetChecklist(true);
                }}
                className="px-3 py-2 rounded-xl text-xs font-bold"
                style={{
                  backgroundColor: 'var(--cv-selected)',
                  color: 'var(--cv-on-selected)',
                }}
              >
                Azzera e segna
              </button>
            </div>
          </div>
        </div>
      )}

      {showDpiDialog && (
        <DpiItemDialog
          existing={editingDpi}
          onClose={() => setShowDpiDialog(false)}
          onConfirm={(params) => {
            onSaveDpiItem({ id: editingDpi?.id ?? null, ...params });
            setShowDpiDialog(false);
          }}
        />
      )}

      {pendingDeleteDpi && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
          onClick={() => setPendingDeleteDpi(null)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Elimina manutenzione / DPI"
            className="w-full max-w-sm max-h-[85dvh] overflow-y-auto overscroll-contain rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-base font-bold">Elimina manutenzione / DPI</h3>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Vuoi eliminare &ldquo;{pendingDeleteDpi.name}&rdquo; e il relativo storico? Verrà
              scollegato anche dalla checklist.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPendingDeleteDpi(null)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Annulla
              </button>
              <button
                type="button"
                onClick={() => {
                  onDeleteDpiItem(pendingDeleteDpi.id);
                  setPendingDeleteDpi(null);
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-bold"
                style={{ backgroundColor: 'var(--cv-error)', color: 'var(--cv-on-error)' }}
              >
                Elimina
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function ChecklistItemDialog({
  existing,
  dpiItems,
  onClose,
  onConfirm,
}: {
  existing: GearChecklistItem | null;
  dpiItems: DpiWashItem[];
  onClose: () => void;
  onConfirm: (label: string, linkedDpiIds: string[]) => void;
}) {
  useModalLock(onClose, true);
  const [label, setLabel] = useState(existing?.label ?? '');
  const [linkedIds, setLinkedIds] = useState<string[]>(existing?.linkedDpiIds ?? []);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={existing ? 'Modifica voce checklist' : 'Nuova voce checklist'}
        className="w-full max-w-md max-h-[85dvh] overflow-y-auto overscroll-contain rounded-2xl p-4 border space-y-3"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold">
            {existing ? 'Modifica voce checklist' : 'Nuova voce checklist'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Chiudi"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
          >
            <X size={16} />
          </button>
        </div>

        <div>
          <label className="text-[11px] font-medium block mb-1">Nome voce</label>
          <input
            type="text"
            value={label}
            onChange={(e) => setLabel(e.target.value)}
            placeholder="es. Scarponi antifortunistici"
            className="w-full px-3 py-2 rounded-xl border text-[16px]"
            style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
          />
        </div>

        {dpiItems.length > 0 && (
          <div className="space-y-1.5">
            <p className="text-xs font-medium">Collega a Manutenzione &amp; DPI</p>
            <div className="flex flex-wrap gap-1.5">
              {dpiItems.map((dpi) => {
                const active = linkedIds.includes(dpi.id);
                return (
                  <button
                    key={dpi.id}
                    type="button"
                    onClick={() =>
                      setLinkedIds((prev) =>
                        active ? prev.filter((x) => x !== dpi.id) : [...prev, dpi.id]
                      )
                    }
                    className="px-2.5 py-1.5 rounded-lg text-xs font-semibold border"
                    style={{
                      backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                      color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    {dpi.name}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="flex justify-end gap-2">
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
            disabled={!label.trim()}
            onClick={() => onConfirm(label.trim(), linkedIds)}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            Salva
          </button>
        </div>
      </div>
    </div>
  );
}

function DpiItemDialog({
  existing,
  onClose,
  onConfirm,
}: {
  existing: DpiWashItem | null;
  onClose: () => void;
  onConfirm: (params: {
    name: string;
    maxWashes: number;
    washCount: number;
    maintenanceType: string;
    addToChecklist: boolean;
  }) => void;
}) {
  useModalLock(onClose, true);
  const [name, setName] = useState(existing?.name ?? '');
  const [maxWashes, setMaxWashes] = useState(String(existing?.maxWashes ?? 25));
  const [washCount, setWashCount] = useState(String(existing?.washCount ?? 0));
  const [maintenanceType, setMaintenanceType] = useState<GearMaintenanceTypeCode>(() =>
    gearMaintenanceTypeFromCode(existing?.maintenanceType).code
  );
  const [addToChecklist, setAddToChecklist] = useState(existing === null);
  const [validationError, setValidationError] = useState<string | null>(null);

  const parsedCount = Number(washCount);
  const parsedMax = Number(maxWashes);
  const numbersValid =
    washCount.trim() !== '' &&
    maxWashes.trim() !== '' &&
    Number.isFinite(parsedCount) &&
    Number.isFinite(parsedMax) &&
    parsedCount >= 0 &&
    parsedCount <= 999 &&
    parsedMax >= 1 &&
    parsedMax <= 500;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={existing ? 'Modifica dotazione' : 'Nuova dotazione DPI'}
        className="w-full max-w-md max-h-[85dvh] overflow-y-auto overscroll-contain rounded-2xl p-4 border space-y-3"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold">
            {existing ? 'Modifica dotazione' : 'Nuova dotazione DPI'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Chiudi"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
          >
            <X size={16} />
          </button>
        </div>

        <div>
          <label className="text-[11px] font-medium block mb-1">Nome dotazione</label>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="es. Casco, Giacca, Scarponi"
            className="w-full px-3 py-2 rounded-xl border text-[16px]"
            style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
          />
        </div>

        <div className="space-y-1.5">
          <p className="text-xs font-medium">Tipo manutenzione</p>
          <div className="flex flex-wrap gap-1.5">
            {Object.values(GEAR_MAINTENANCE_TYPES).map((t) => {
              const active = maintenanceType === t.code;
              return (
                <button
                  key={t.code}
                  type="button"
                  onClick={() => setMaintenanceType(t.code)}
                  className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                    color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  {t.label}
                </button>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-2">
          <div>
            <label className="text-[11px] font-medium block mb-1">Cicli attuali</label>
            <input
              type="number"
              min={0}
              max={999}
              value={washCount}
              onChange={(e) => {
                setWashCount(e.target.value);
                setValidationError(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
          <div>
            <label className="text-[11px] font-medium block mb-1">Limite consigliato</label>
            <input
              type="number"
              min={1}
              max={500}
              value={maxWashes}
              onChange={(e) => {
                setMaxWashes(e.target.value);
                setValidationError(null);
              }}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>
        </div>

        {existing === null && (
          <label className="flex items-center justify-between gap-2 text-xs font-medium pt-1">
            <span>Aggiungi alla checklist guardia</span>
            <input
              type="checkbox"
              checked={addToChecklist}
              onChange={(e) => setAddToChecklist(e.target.checked)}
              className="w-4 h-4"
              style={{ accentColor: 'var(--cv-selected)' }}
            />
          </label>
        )}

        {validationError && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {validationError}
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
            disabled={!name.trim()}
            onClick={() => {
              if (!numbersValid) {
                setValidationError('Inserisci cicli >= 0 e limite tra 1 e 500.');
                return;
              }
              setValidationError(null);
              onConfirm({
                name: name.trim(),
                maxWashes: Math.trunc(parsedMax),
                washCount: Math.trunc(parsedCount),
                maintenanceType,
                addToChecklist,
              });
            }}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            Salva
          </button>
        </div>
      </div>
    </div>
  );
}
