import { Check, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  FOUND_PATHOLOGIES,
  foundPathologiesForClass,
  PATHOLOGY_CLASSES,
} from '../../data/catalog/codici118Catalog.ts';
import {
  compileSearchQuery,
  keywordsForFound,
} from '../../data/catalog/codiciSearchEngine.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvSearchField } from './CvComponents.tsx';

export interface CodePickerItem {
  code: string;
  label: string;
}

export function SingleCodePickerModal({
  title,
  items,
  selectedCode,
  extraKeywordsProvider,
  onSelect,
  onClose,
}: {
  title: string;
  items: readonly CodePickerItem[];
  selectedCode: string;
  extraKeywordsProvider?: (code: string) => string;
  onSelect: (code: string) => void;
  onClose: () => void;
}) {
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const cq = compileSearchQuery(query);
    if (cq.isEmpty) return items;
    return items
      .map((item) => ({
        item,
        score: cq.score(
          item.code,
          item.label,
          extraKeywordsProvider ? extraKeywordsProvider(item.code) : ''
        ),
      }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.item);
  }, [items, query, extraKeywordsProvider]);

  return (
    <ModalShell title={title} onClose={onClose}>
      <div className="px-4 pt-2 pb-3 space-y-2">
        <CvSearchField value={query} onChange={setQuery} placeholder="Cerca per codice o sintomo..." />
        <button
          type="button"
          onClick={() => {
            onSelect('');
            onClose();
          }}
          className="text-xs font-semibold px-2.5 py-1.5 rounded-lg"
          style={{
            backgroundColor: 'var(--cv-surface-variant)',
            color: 'var(--cv-on-surface-variant)',
          }}
        >
          Nessuno / Azzera
        </button>
      </div>
      <div className="flex-1 overflow-y-auto overscroll-contain px-4 pb-4 space-y-1.5">
        {filtered.map((it) => {
          const active = it.code === selectedCode;
          return (
            <button
              key={it.code}
              type="button"
              onClick={() => {
                onSelect(it.code);
                onClose();
              }}
              className="w-full text-left px-3 py-2.5 rounded-xl border flex items-center justify-between gap-2 transition-colors"
              style={{
                backgroundColor: active ? 'var(--cv-primary-container)' : 'var(--cv-surface)',
                borderColor: active ? 'var(--cv-primary)' : 'var(--cv-border)',
                color: active ? 'var(--cv-on-primary-container)' : 'var(--cv-on-surface)',
              }}
            >
              <span className="text-sm font-medium">
                <strong className="mr-1.5">{it.code}</strong>
                {it.label}
              </span>
              {active && <Check size={16} />}
            </button>
          );
        })}
        {filtered.length === 0 && (
          <p className="text-xs text-center py-6" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Nessun risultato per &ldquo;{query.trim()}&rdquo;.
          </p>
        )}
      </div>
    </ModalShell>
  );
}

export function FoundPathologyPickerModal({
  presumedClassCode,
  selectedCode,
  onSelect,
  onClose,
}: {
  presumedClassCode: string;
  selectedCode: string;
  onSelect: (code: string) => void;
  onClose: () => void;
}) {
  const [query, setQuery] = useState('');
  const [showAllClasses, setShowAllClasses] = useState(!presumedClassCode.trim());

  const classMap = useMemo(
    () => new Map(PATHOLOGY_CLASSES.map((c) => [c.code, c.label])),
    []
  );

  const baseList = useMemo(() => {
    if (showAllClasses || !presumedClassCode.trim()) return FOUND_PATHOLOGIES;
    return foundPathologiesForClass(presumedClassCode);
  }, [showAllClasses, presumedClassCode]);

  const filtered = useMemo(() => {
    const cq = compileSearchQuery(query);
    if (cq.isEmpty) return baseList;
    return baseList
      .map((fp) => ({
        fp,
        score: cq.score(fp.code, fp.label, keywordsForFound(fp.code)),
      }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.fp);
  }, [baseList, query]);

  return (
    <ModalShell title="Patologia riscontrata (Tab. B)" onClose={onClose}>
      <div className="px-4 pt-2 pb-3 space-y-2">
        <CvSearchField value={query} onChange={setQuery} placeholder="Cerca patologia, codice o sinonimo..." />
        <div className="flex flex-wrap gap-2">
          {presumedClassCode.trim() && (
            <button
              type="button"
              onClick={() => setShowAllClasses((prev) => !prev)}
              className="text-xs font-semibold px-3 py-1.5 rounded-lg"
              style={{
                backgroundColor: showAllClasses ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                color: showAllClasses ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
              }}
            >
              {showAllClasses
                ? `Tutte le classi (${FOUND_PATHOLOGIES.length})`
                : `Solo classe ${presumedClassCode}`}
            </button>
          )}
          <button
            type="button"
            onClick={() => {
              onSelect('');
              onClose();
            }}
            className="text-xs font-semibold px-3 py-1.5 rounded-lg"
            style={{
              backgroundColor: 'var(--cv-surface-variant)',
              color: 'var(--cv-on-surface-variant)',
            }}
          >
            Nessuna
          </button>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto overscroll-contain px-4 pb-4 space-y-1.5">
        {filtered.map((fp) => {
          const active = fp.code === selectedCode;
          return (
            <button
              key={fp.code}
              type="button"
              onClick={() => {
                onSelect(fp.code);
                onClose();
              }}
              className="w-full text-left px-3 py-2.5 rounded-xl border flex items-center justify-between gap-2"
              style={{
                backgroundColor: active ? 'var(--cv-primary-container)' : 'var(--cv-surface)',
                borderColor: active ? 'var(--cv-primary)' : 'var(--cv-border)',
                color: active ? 'var(--cv-on-primary-container)' : 'var(--cv-on-surface)',
              }}
            >
              <div>
                <div className="text-sm font-medium">
                  <strong className="mr-1.5">{fp.code}</strong>
                  {fp.label}
                </div>
                {showAllClasses && (
                  <div className="text-[11px] opacity-75">
                    Cl. {fp.classCode} — {classMap.get(fp.classCode) ?? ''}
                  </div>
                )}
              </div>
              {active && <Check size={16} />}
            </button>
          );
        })}

        {filtered.length === 0 && (
          <div className="text-center py-6 space-y-2">
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              {!showAllClasses && presumedClassCode.trim()
                ? `Nessuna patologia trovata nella classe ${presumedClassCode}.`
                : 'Nessuna patologia trovata.'}
            </p>
            {!showAllClasses && presumedClassCode.trim() && (
              <button
                type="button"
                onClick={() => setShowAllClasses(true)}
                className="px-3 py-1.5 rounded-xl text-xs font-semibold"
                style={{
                  backgroundColor: 'var(--cv-selected)',
                  color: 'var(--cv-on-selected)',
                }}
              >
                Cerca in tutte le classi
              </button>
            )}
          </div>
        )}
      </div>
    </ModalShell>
  );
}

export function MultiCodePickerModal({
  title,
  items,
  selectedCodes,
  maxSelections,
  extraKeywordsProvider,
  onConfirm,
  onClose,
}: {
  title: string;
  items: readonly CodePickerItem[];
  selectedCodes: readonly string[];
  maxSelections: number | null;
  extraKeywordsProvider?: (code: string) => string;
  onConfirm: (nextCodes: string[]) => void;
  onClose: () => void;
}) {
  const [query, setQuery] = useState('');
  const [draft, setDraft] = useState<string[]>(() => [...selectedCodes]);

  const initialSelectedSet = useMemo(() => new Set(selectedCodes), []);
  const draftSet = useMemo(() => new Set(draft), [draft]);

  const visibleItems = useMemo(() => {
    const cq = compileSearchQuery(query);
    if (cq.isEmpty) {
      return [...items].sort((a, b) => {
        const aSel = initialSelectedSet.has(a.code) ? 0 : 1;
        const bSel = initialSelectedSet.has(b.code) ? 0 : 1;
        return aSel - bSel;
      });
    }
    return items
      .map((item) => ({
        item,
        score: cq.score(
          item.code,
          item.label,
          extraKeywordsProvider ? extraKeywordsProvider(item.code) : ''
        ),
      }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.item);
  }, [items, query, initialSelectedSet, extraKeywordsProvider]);

  const toggleCode = (code: string) => {
    setDraft((prev) => {
      if (prev.includes(code)) return prev.filter((c) => c !== code);
      if (maxSelections !== null && prev.length >= maxSelections) return prev;
      return [...prev, code];
    });
  };

  return (
    <ModalShell
      title={title}
      onClose={onClose}
      footer={
        <div className="px-4 py-3 border-t flex items-center justify-between gap-2" style={{ borderColor: 'var(--cv-border)' }}>
          <button
            type="button"
            onClick={() => setDraft([])}
            className="px-3 py-2 rounded-xl text-xs font-semibold"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            Svuota ({draft.length})
          </button>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-sm font-semibold border"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              Annulla
            </button>
            <button
              type="button"
              onClick={() => {
                onConfirm(draft);
                onClose();
              }}
              className="px-4 py-2 rounded-xl text-sm font-semibold"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              Conferma
            </button>
          </div>
        </div>
      }
    >
      <div className="px-4 pt-2 pb-3 space-y-1.5">
        <CvSearchField value={query} onChange={setQuery} placeholder="Cerca codice o descrizione..." />
        {maxSelections !== null && (
          <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Selezionati: {draft.length} / {maxSelections} max
          </p>
        )}
      </div>

      <div className="flex-1 overflow-y-auto overscroll-contain px-4 pb-4 space-y-1.5">
        {visibleItems.length === 0 ? (
          <p className="text-xs text-center py-6" style={{ color: 'var(--cv-on-surface-variant)' }}>
            Nessun risultato trovato.
          </p>
        ) : (
          visibleItems.map((it) => {
            const active = draftSet.has(it.code);
            return (
              <button
                key={it.code}
                type="button"
                onClick={() => toggleCode(it.code)}
                className="w-full text-left px-3 py-2.5 rounded-xl border flex items-center justify-between gap-2"
                style={{
                  backgroundColor: active ? 'var(--cv-primary-container)' : 'var(--cv-surface)',
                  borderColor: active ? 'var(--cv-primary)' : 'var(--cv-border)',
                  color: active ? 'var(--cv-on-primary-container)' : 'var(--cv-on-surface)',
                }}
              >
                <span className="text-sm font-medium">
                  <strong className="mr-1.5">{it.code}</strong>
                  {it.label}
                </span>
                <span
                  className="w-5 h-5 rounded-md border flex items-center justify-center shrink-0"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'transparent',
                    borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                    color: '#FFFFFF',
                  }}
                >
                  {active && <Check size={13} strokeWidth={3} />}
                </span>
              </button>
            );
          })
        )}
      </div>
    </ModalShell>
  );
}

function ModalShell({
  title,
  onClose,
  footer,
  children,
}: {
  title: string;
  onClose: () => void;
  footer?: React.ReactNode;
  children: React.ReactNode;
}) {
  useModalLock(onClose, true);

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/60 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className="w-full max-w-lg h-[82dvh] rounded-t-3xl sm:rounded-2xl flex flex-col overflow-hidden safe-bottom"
        style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div
          className="px-4 py-3.5 border-b flex items-center justify-between gap-2"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <h2 className="text-base font-bold truncate">{title}</h2>
          <button
            type="button"
            onClick={onClose}
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>
        {children}
        {footer}
      </div>
    </div>
  );
}
