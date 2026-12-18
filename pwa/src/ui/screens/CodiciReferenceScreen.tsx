import { ChevronDown } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import {
  baseProceduresForPathologyClass,
  DYNAMICS,
  foundPathologiesForClass,
  LOCATION_CODES,
  PATHOLOGY_CLASSES,
  proceduresFor,
} from '../../data/catalog/codici118Catalog.ts';
import {
  compileSearchQuery,
  keywordsForClass,
  keywordsForDynamic,
  keywordsForFound,
  keywordsForLocation,
  keywordsForProcedure,
  keywordsForVital,
} from '../../data/catalog/codiciSearchEngine.ts';
import {
  VITAL_AGE_GROUP_LABELS,
  VITAL_CATEGORY_LABELS,
  VITAL_SIGNS_CATALOG,
  type VitalAgeGroup,
  type VitalReferenceItem,
} from '../../data/catalog/vitalSignsCatalog.ts';
import {
  CvCollapsible,
  CvCompactTopBar,
  CvSearchField,
  CvSegmentedTabs,
} from '../components/CvComponents.tsx';
import { COLOR_BASE_BLUE } from '../themeColors.ts';

type ReferenceTab = 'PATHOLOGIES' | 'PROCEDURES' | 'DYNAMICS_LOCATIONS' | 'VITALS';

const REFERENCE_TABS: ReadonlyArray<{ value: ReferenceTab; label: string }> = [
  { value: 'PATHOLOGIES', label: 'Patologie' },
  { value: 'PROCEDURES', label: 'Prestazioni' },
  { value: 'DYNAMICS_LOCATIONS', label: 'Dinamiche' },
  { value: 'VITALS', label: 'Parametri' },
];

const AGE_OPTIONS: ReadonlyArray<{ value: VitalAgeGroup; label: string }> = [
  { value: 'ADULT', label: VITAL_AGE_GROUP_LABELS.ADULT },
  { value: 'PEDIATRIC', label: VITAL_AGE_GROUP_LABELS.PEDIATRIC },
];

export function CodiciReferenceScreen({ onBack }: { onBack: () => void }) {
  const [query, setQuery] = useState('');
  const [activeTab, setActiveTab] = useState<ReferenceTab>('PATHOLOGIES');
  const [selectedAgeGroup, setSelectedAgeGroup] = useState<VitalAgeGroup>('ADULT');
  const [expandedClasses, setExpandedClasses] = useState<Set<string>>(() => new Set());
  const [collapsedDuringSearch, setCollapsedDuringSearch] = useState<Set<string>>(
    () => new Set()
  );
  const [expandedPathologies, setExpandedPathologies] = useState<Set<string>>(() => new Set());

  const q = query.trim();
  const compiledQuery = useMemo(() => compileSearchQuery(q), [q]);

  useEffect(() => {
    setCollapsedDuringSearch(new Set());
  }, [q]);

  const visibleClasses = useMemo(() => {
    if (compiledQuery.isEmpty) return PATHOLOGY_CLASSES;
    return PATHOLOGY_CLASSES.map((cls) => {
      const clsScore = compiledQuery.score(cls.code, cls.label, keywordsForClass(cls.code));
      let bestFoundScore = 0;
      for (const fp of foundPathologiesForClass(cls.code)) {
        const s = compiledQuery.score(fp.code, fp.label, keywordsForFound(fp.code));
        if (s > bestFoundScore) bestFoundScore = s;
      }
      return { cls, best: Math.max(clsScore, bestFoundScore) };
    })
      .filter((x) => x.best > 0)
      .sort((a, b) => b.best - a.best)
      .map((x) => x.cls);
  }, [compiledQuery]);

  const filteredProcs = useMemo(() => {
    const base = proceduresFor(false);
    if (compiledQuery.isEmpty) return base;
    return base
      .map((p) => ({
        p,
        score: compiledQuery.score(p.code, p.label, keywordsForProcedure(p.code)),
      }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.p);
  }, [compiledQuery]);

  const filteredLocs = useMemo(() => {
    if (compiledQuery.isEmpty) return LOCATION_CODES;
    return LOCATION_CODES.map((loc) => ({
      loc,
      score: compiledQuery.score(
        loc.code,
        `${loc.label} ${loc.phonetic}`,
        keywordsForLocation(loc.code)
      ),
    }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.loc);
  }, [compiledQuery]);

  const filteredDyns = useMemo(() => {
    if (compiledQuery.isEmpty) return DYNAMICS;
    return DYNAMICS.map((dyn) => ({
      dyn,
      score: compiledQuery.score(dyn.code, dyn.label, keywordsForDynamic(dyn.code)),
    }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.dyn);
  }, [compiledQuery]);

  const filteredVitals = useMemo(() => {
    if (compiledQuery.isEmpty) {
      return VITAL_SIGNS_CATALOG.filter(
        (item) => !(item.onlyPediatric && selectedAgeGroup === 'ADULT')
      );
    }
    return VITAL_SIGNS_CATALOG.map((item) => ({
      item,
      score: compiledQuery.score(item.shortCode, item.name, keywordsForVital(item)),
    }))
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .map((x) => x.item);
  }, [compiledQuery, selectedAgeGroup]);

  const vitalItems = useMemo(
    () => filteredVitals.filter((v) => v.category === 'VITALS'),
    [filteredVitals]
  );
  const scaleItems = useMemo(
    () => filteredVitals.filter((v) => v.category === 'SCALES'),
    [filteredVitals]
  );

  const toggleClass = (code: string) => {
    if (q.length > 0) {
      setCollapsedDuringSearch((prev) => {
        const next = new Set(prev);
        if (next.has(code)) next.delete(code);
        else next.add(code);
        return next;
      });
      return;
    }
    setExpandedClasses((prev) => {
      const next = new Set(prev);
      if (next.has(code)) next.delete(code);
      else next.add(code);
      return next;
    });
  };

  const togglePathology = (code: string) => {
    setExpandedPathologies((prev) => {
      const next = new Set(prev);
      if (next.has(code)) next.delete(code);
      else next.add(code);
      return next;
    });
  };

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Home" title="Codici e Prestazioni 118" onBack={onBack} />

      <div className="px-4 pt-3 pb-2 space-y-2.5">
        <CvSearchField
          value={query}
          onChange={setQuery}
          placeholder="Cerca codice, patologia, prestazione o parametro..."
        />
        <CvSegmentedTabs options={REFERENCE_TABS} selected={activeTab} onSelect={setActiveTab} />
      </div>

      <div key={activeTab} className="px-4 pt-2 space-y-2.5 cv-anim-fade">
        {activeTab === 'PATHOLOGIES' && (
          <>
            {visibleClasses.length === 0 ? (
              <p className="text-sm py-4" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Nessuna patologia trovata per &ldquo;{q}&rdquo;.
              </p>
            ) : (
              visibleClasses.map((cls) => {
                const allFound = foundPathologiesForClass(cls.code);
                const baseProcs = baseProceduresForPathologyClass(cls.code);
                const isExpanded =
                  q.length > 0
                    ? !collapsedDuringSearch.has(cls.code)
                    : expandedClasses.has(cls.code);

                const displayedFound = compiledQuery.isEmpty
                  ? allFound
                  : (() => {
                      const matches = allFound
                        .map((fp) => ({
                          fp,
                          score: compiledQuery.score(
                            fp.code,
                            fp.label,
                            keywordsForFound(fp.code)
                          ),
                        }))
                        .filter((x) => x.score > 0)
                        .sort((a, b) => b.score - a.score)
                        .map((x) => x.fp);
                      return matches.length > 0 ? matches : allFound;
                    })();

                return (
                  <section
                    key={cls.code}
                    className="rounded-2xl p-3 border"
                    style={{
                      backgroundColor: 'var(--cv-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    <button
                      type="button"
                      onClick={() => toggleClass(cls.code)}
                      className="w-full flex items-center justify-between gap-2 text-left"
                    >
                      <div className="min-w-0">
                        <p className="text-sm font-bold">
                          {cls.code} — {cls.label}
                        </p>
                        <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                          {allFound.length} patologie Tab. B (tocca per prestazioni Base)
                        </p>
                      </div>
                      <ChevronDown
                        size={18}
                        className={`shrink-0 transition-transform duration-300 ${isExpanded ? 'rotate-180' : ''}`}
                      />
                    </button>

                    <CvCollapsible open={isExpanded}>
                      <div className="mt-2.5 space-y-1.5 border-t pt-2" style={{ borderColor: 'var(--cv-border)' }}>
                        {displayedFound.map((fp) => {
                          const isPatExpanded = expandedPathologies.has(fp.code);
                          return (
                            <div key={fp.code}>
                              <button
                                type="button"
                                onClick={() => togglePathology(fp.code)}
                                className="w-full py-1 flex items-center justify-between gap-2 text-left"
                              >
                                <div className="flex items-center gap-2 min-w-0">
                                  <span
                                    className="text-xs font-bold shrink-0"
                                    style={{ color: 'var(--cv-primary)' }}
                                  >
                                    {fp.code}
                                  </span>
                                  <span className="text-xs">{fp.label}</span>
                                </div>
                                <ChevronDown
                                  size={15}
                                  className={`shrink-0 transition-transform duration-300 ${isPatExpanded ? 'rotate-180' : ''}`}
                                  style={{ color: 'var(--cv-on-surface-variant)' }}
                                />
                              </button>

                              <CvCollapsible open={isPatExpanded}>
                                <div
                                  className="mt-1 mb-2 rounded-xl p-2.5 space-y-1"
                                  style={{ backgroundColor: 'var(--cv-surface-variant)' }}
                                >
                                  <p
                                    className="text-[11px] font-bold"
                                    style={{ color: 'var(--cv-primary)' }}
                                  >
                                    Prestazioni Base correlate ({cls.label})
                                  </p>
                                  {baseProcs.length === 0 ? (
                                    <p
                                      className="text-[11px]"
                                      style={{ color: 'var(--cv-on-surface-variant)' }}
                                    >
                                      Nessuna prestazione specifica associata.
                                    </p>
                                  ) : (
                                    baseProcs.map((proc) => (
                                      <p key={proc.code} className="text-xs">
                                        <strong style={{ color: COLOR_BASE_BLUE }}>{proc.code}</strong>{' '}
                                        — {proc.label}
                                      </p>
                                    ))
                                  )}
                                </div>
                              </CvCollapsible>
                            </div>
                          );
                        })}
                      </div>
                    </CvCollapsible>
                  </section>
                );
              })
            )}
          </>
        )}

        {activeTab === 'PROCEDURES' && (
          <section
            className="rounded-2xl p-3.5 border space-y-2"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <p className="text-sm font-bold">Prestazioni Base — Tab. D ({filteredProcs.length})</p>
            <div className="divide-y" style={{ borderColor: 'var(--cv-border)' }}>
              {filteredProcs.map((p) => (
                <div key={p.code} className="py-2 flex items-baseline gap-2.5">
                  <span className="text-xs font-bold shrink-0" style={{ color: COLOR_BASE_BLUE }}>
                    {p.code}
                  </span>
                  <span className="text-xs">{p.label}</span>
                </div>
              ))}
              {filteredProcs.length === 0 && (
                <p className="text-xs py-3" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  Nessuna prestazione Base trovata per &ldquo;{q}&rdquo;.
                </p>
              )}
            </div>
          </section>
        )}

        {activeTab === 'DYNAMICS_LOCATIONS' && (
          <div className="space-y-3">
            {filteredDyns.length === 0 && filteredLocs.length === 0 ? (
              <p className="text-sm py-4" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Nessuna dinamica o località trovata per &ldquo;{q}&rdquo;.
              </p>
            ) : (
              <>
                {filteredDyns.length > 0 && (
                  <section
                    className="rounded-2xl p-3.5 border space-y-2"
                    style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
                  >
                    <p className="text-sm font-bold">Dinamiche — Tab. C ({filteredDyns.length})</p>
                    <div className="space-y-1.5">
                      {filteredDyns.map((d) => (
                        <div key={d.code} className="flex items-baseline gap-2.5 text-xs">
                          <span className="font-bold shrink-0" style={{ color: 'var(--cv-primary)' }}>
                            {d.code}
                          </span>
                          <span>{d.label}</span>
                        </div>
                      ))}
                    </div>
                  </section>
                )}

                {filteredLocs.length > 0 && (
                  <section
                    className="rounded-2xl p-3.5 border space-y-2"
                    style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
                  >
                    <p className="text-sm font-bold">Località 118 ({filteredLocs.length})</p>
                    <div className="space-y-1.5">
                      {filteredLocs.map((loc) => (
                        <div key={loc.code} className="flex items-baseline gap-2.5 text-xs">
                          <span className="font-bold shrink-0" style={{ color: 'var(--cv-primary)' }}>
                            {loc.code}
                          </span>
                          <span>
                            {loc.phonetic} — {loc.label}
                          </span>
                        </div>
                      ))}
                    </div>
                  </section>
                )}
              </>
            )}
          </div>
        )}

        {activeTab === 'VITALS' && (
          <div className="space-y-3">
            <CvSegmentedTabs
              options={AGE_OPTIONS}
              selected={selectedAgeGroup}
              onSelect={setSelectedAgeGroup}
            />

            <div key={selectedAgeGroup} className="space-y-3 cv-anim-fade">
              {vitalItems.length === 0 && scaleItems.length === 0 ? (
                <p className="text-sm py-4" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  Nessun parametro o scala trovata per &ldquo;{q}&rdquo;.
                </p>
              ) : (
                <>
                  {vitalItems.length > 0 && (
                    <div className="space-y-2">
                      <p
                        className="text-xs font-bold uppercase tracking-wider px-1"
                        style={{ color: 'var(--cv-on-surface-variant)' }}
                      >
                        {VITAL_CATEGORY_LABELS.VITALS}
                      </p>
                      {vitalItems.map((item) => (
                        <VitalReferenceCard key={item.id} item={item} ageGroup={selectedAgeGroup} />
                      ))}
                    </div>
                  )}

                  {scaleItems.length > 0 && (
                    <div className="space-y-2 pt-1">
                      <p
                        className="text-xs font-bold uppercase tracking-wider px-1"
                        style={{ color: 'var(--cv-on-surface-variant)' }}
                      >
                        {VITAL_CATEGORY_LABELS.SCALES}
                      </p>
                      {scaleItems.map((item) => (
                        <VitalReferenceCard key={item.id} item={item} ageGroup={selectedAgeGroup} />
                      ))}
                    </div>
                  )}
                </>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

function VitalReferenceCard({
  item,
  ageGroup,
}: {
  item: VitalReferenceItem;
  ageGroup: VitalAgeGroup;
}) {
  const showAdult = ageGroup === 'ADULT' && !item.onlyPediatric;
  const bands = showAdult ? item.adultBands : item.pediatricBands;
  const notes = showAdult ? item.adultNotes : item.pediatricNotes;

  return (
    <section
      className="rounded-2xl p-3.5 border space-y-2"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <div className="flex items-start justify-between gap-2">
        <div>
          <span
            className="inline-block px-2 py-0.5 rounded-md text-[11px] font-bold mr-2"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            {item.shortCode}
          </span>
          <span className="text-sm font-bold">{item.name}</span>
          {item.unit && (
            <span className="text-xs ml-1.5" style={{ color: 'var(--cv-on-surface-variant)' }}>
              ({item.unit})
            </span>
          )}
        </div>
        {showAdult && (
          <span className="text-xs font-bold shrink-0" style={{ color: 'var(--cv-primary)' }}>
            {item.adultRange}
          </span>
        )}
      </div>

      {bands.length > 0 && (
        <div className="space-y-1">
          {bands.map((b) => (
            <div
              key={b.label}
              className="flex items-baseline justify-between gap-2 text-xs py-1 px-2 rounded-lg"
              style={{ backgroundColor: 'var(--cv-surface-variant)' }}
            >
              <span style={{ color: 'var(--cv-on-surface-variant)' }}>{b.label}</span>
              <span className="font-semibold text-right">{b.range}</span>
            </div>
          ))}
        </div>
      )}

      {notes && (
        <p className="text-[11px] leading-snug" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {notes}
        </p>
      )}
    </section>
  );
}
