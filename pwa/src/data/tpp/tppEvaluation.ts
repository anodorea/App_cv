import type { ShiftWithDetails } from '../models.ts';

export type TppAreaCode =
  | 'VALUTAZIONE_SOGGETTO'
  | 'MANOVRE_SOCCORSO'
  | 'GESTIONE_SOCCORSO'
  | 'COORDINAMENTO_SQUADRA';

export type TppCriterionCode =
  | 'COMPETENZA'
  | 'AUTONOMIA'
  | 'PUNTUALITA'
  | 'RELAZIONALITA';

export type TppGradeCode = 'I' | 'A' | 'B' | 'O';

export const TPP_TOTAL_CELLS = 16;

export interface TppAreaDef {
  code: TppAreaCode;
  label: string;
  shortLabel: string;
}

export interface TppCriterionDef {
  code: TppCriterionCode;
  label: string;
  subtitle: string;
  shortLabel: string;
}

export interface TppGradeDef {
  code: TppGradeCode;
  label: string;
  score: number;
}

export const TPP_AREAS: ReadonlyArray<TppAreaDef> = [
  {
    code: 'VALUTAZIONE_SOGGETTO',
    label: 'Valutazione del soggetto',
    shortLabel: 'Valut. soggetto',
  },
  {
    code: 'MANOVRE_SOCCORSO',
    label: 'Manovre di soccorso',
    shortLabel: 'Manovre',
  },
  {
    code: 'GESTIONE_SOCCORSO',
    label: 'Gestione del soccorso',
    shortLabel: 'Gestione',
  },
  {
    code: 'COORDINAMENTO_SQUADRA',
    label: 'Coordinamento con la squadra',
    shortLabel: 'Coordinamento',
  },
];

export const TPP_CRITERIA: ReadonlyArray<TppCriterionDef> = [
  {
    code: 'COMPETENZA',
    label: 'Competenza ed affidabilità',
    subtitle: 'Sa farlo bene',
    shortLabel: 'Comp.',
  },
  {
    code: 'AUTONOMIA',
    label: 'Autonomia',
    subtitle: 'Sa farlo da solo',
    shortLabel: 'Auton.',
  },
  {
    code: 'PUNTUALITA',
    label: 'Puntualità',
    subtitle: 'Sa farlo in tempo',
    shortLabel: 'Punt.',
  },
  {
    code: 'RELAZIONALITA',
    label: 'Relazionalità',
    subtitle: 'Sa dove è e sa lavorare con gli altri',
    shortLabel: 'Relaz.',
  },
];

export const TPP_GRADES: ReadonlyArray<TppGradeDef> = [
  { code: 'I', label: 'Insufficiente', score: 1 },
  { code: 'A', label: 'Accettabile', score: 2 },
  { code: 'B', label: 'Buono', score: 3 },
  { code: 'O', label: 'Ottimo', score: 4 },
];

export const TPP_GRADE_COLORS: Record<TppGradeCode, { bg: string; fg: string }> = {
  I: { bg: '#C62828', fg: '#FFFFFF' },
  A: { bg: '#F9A825', fg: '#1A1400' },
  B: { bg: '#1565C0', fg: '#FFFFFF' },
  O: { bg: '#047857', fg: '#FFFFFF' },
};

export interface TppEvaluation {
  grades: Record<string, TppGradeCode>;
  notes: string;
}

export interface TppEvaluationOverview {
  evaluatedShifts: number;
  totalShifts: number;
  countO: number;
  countB: number;
  countA: number;
  countI: number;
  overallAverage: number | null;
  areaAverages: Partial<Record<TppAreaCode, number>>;
}

export function tppGradeKey(area: TppAreaCode, criterion: TppCriterionCode): string {
  return `${area}.${criterion}`;
}

export function tppGradeFromCode(code: unknown): TppGradeCode | null {
  if (typeof code !== 'string') return null;
  const norm = code.trim().toUpperCase();
  if (norm === 'I' || norm === 'A' || norm === 'B' || norm === 'O') return norm;
  return null;
}

export function tppGradeScore(grade: TppGradeCode): number {
  switch (grade) {
    case 'I':
      return 1;
    case 'A':
      return 2;
    case 'B':
      return 3;
    case 'O':
      return 4;
  }
}

export function tppGradeFromScore(score: number): TppGradeCode {
  if (score >= 3.5) return 'O';
  if (score >= 2.5) return 'B';
  if (score >= 1.5) return 'A';
  return 'I';
}

export function sanitizeTppEvaluation(raw: unknown): TppEvaluation | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as { grades?: unknown; notes?: unknown };
  const cleanGrades: Record<string, TppGradeCode> = {};

  if (obj.grades && typeof obj.grades === 'object' && !Array.isArray(obj.grades)) {
    const rawGrades = obj.grades as Record<string, unknown>;
    for (const area of TPP_AREAS) {
      for (const criterion of TPP_CRITERIA) {
        const key = tppGradeKey(area.code, criterion.code);
        const grade = tppGradeFromCode(rawGrades[key]);
        if (grade) cleanGrades[key] = grade;
      }
    }
  }

  const cleanNotes = typeof obj.notes === 'string' ? obj.notes.trim().slice(0, 500) : '';
  if (Object.keys(cleanGrades).length === 0 && cleanNotes.length === 0) return null;
  return { grades: cleanGrades, notes: cleanNotes };
}

export function getTppGrade(
  evalData: TppEvaluation | null | undefined,
  area: TppAreaCode,
  criterion: TppCriterionCode
): TppGradeCode | null {
  if (!evalData) return null;
  return tppGradeFromCode(evalData.grades[tppGradeKey(area, criterion)]);
}

export function setTppGrade(
  evalData: TppEvaluation | null | undefined,
  area: TppAreaCode,
  criterion: TppCriterionCode,
  grade: TppGradeCode | null
): TppEvaluation {
  const nextGrades: Record<string, TppGradeCode> = { ...(evalData?.grades ?? {}) };
  const key = tppGradeKey(area, criterion);
  if (grade === null) {
    delete nextGrades[key];
  } else {
    nextGrades[key] = grade;
  }
  return {
    grades: nextGrades,
    notes: evalData?.notes ?? '',
  };
}

export function tppAreaAverage(
  evalData: TppEvaluation | null | undefined,
  area: TppAreaCode
): number | null {
  if (!evalData) return null;
  let sum = 0;
  let count = 0;
  for (const criterion of TPP_CRITERIA) {
    const g = getTppGrade(evalData, area, criterion.code);
    if (!g) continue;
    sum += tppGradeScore(g);
    count++;
  }
  return count > 0 ? sum / count : null;
}

export function tppAreaTupleLabel(
  evalData: TppEvaluation | null | undefined,
  area: TppAreaCode
): string {
  return TPP_CRITERIA.map((c) => getTppGrade(evalData, area, c.code) ?? '—').join(' ');
}

export function formatScoreIt(score: number): string {
  return score.toFixed(1).replace('.', ',');
}

export function tppEvaluationStats(evalData: TppEvaluation | null | undefined) {
  let filledCount = 0;
  let sum = 0;
  const counts: Record<TppGradeCode, number> = { O: 0, B: 0, A: 0, I: 0 };

  if (evalData) {
    for (const area of TPP_AREAS) {
      for (const criterion of TPP_CRITERIA) {
        const g = getTppGrade(evalData, area.code, criterion.code);
        if (!g) continue;
        filledCount++;
        counts[g]++;
        sum += tppGradeScore(g);
      }
    }
  }

  const notes = evalData?.notes?.trim() ?? '';
  const isEmpty = filledCount === 0 && notes.length === 0;
  const isComplete = filledCount === TPP_TOTAL_CELLS;
  const averageScore = filledCount > 0 ? sum / filledCount : null;
  const summaryGrade = averageScore !== null ? tppGradeFromScore(averageScore) : null;

  const compactParts: string[] = [];
  for (const g of ['O', 'B', 'A', 'I'] as const) {
    if (counts[g] > 0) compactParts.push(`${counts[g]} ${g}`);
  }
  const compactCountsText = compactParts.join(' · ');

  let summaryBadgeLabel = 'Da valutare';
  if (averageScore !== null && summaryGrade !== null) {
    summaryBadgeLabel = isComplete
      ? `${summaryGrade} • ${formatScoreIt(averageScore)}`
      : `Parziale ${filledCount}/${TPP_TOTAL_CELLS}`;
  }

  return {
    filledCount,
    isEmpty,
    isComplete,
    counts,
    averageScore,
    summaryGrade,
    compactCountsText,
    summaryBadgeLabel,
  };
}

export function computeTppEvaluationOverview(shifts: ShiftWithDetails[]): TppEvaluationOverview {
  let evaluatedShifts = 0;
  let countO = 0;
  let countB = 0;
  let countA = 0;
  let countI = 0;
  let totalSum = 0;
  let totalCount = 0;

  const areaSums: Record<TppAreaCode, number> = {
    VALUTAZIONE_SOGGETTO: 0,
    MANOVRE_SOCCORSO: 0,
    GESTIONE_SOCCORSO: 0,
    COORDINAMENTO_SQUADRA: 0,
  };
  const areaCounts: Record<TppAreaCode, number> = {
    VALUTAZIONE_SOGGETTO: 0,
    MANOVRE_SOCCORSO: 0,
    GESTIONE_SOCCORSO: 0,
    COORDINAMENTO_SQUADRA: 0,
  };

  for (const bundle of shifts) {
    const clean = sanitizeTppEvaluation(bundle.shift.tppEvaluation);
    if (!clean) continue;
    const stats = tppEvaluationStats(clean);
    if (stats.filledCount === 0) continue;
    evaluatedShifts++;

    for (const area of TPP_AREAS) {
      for (const criterion of TPP_CRITERIA) {
        const g = getTppGrade(clean, area.code, criterion.code);
        if (!g) continue;
        if (g === 'O') countO++;
        else if (g === 'B') countB++;
        else if (g === 'A') countA++;
        else countI++;
        const score = tppGradeScore(g);
        totalSum += score;
        totalCount++;
        areaSums[area.code] += score;
        areaCounts[area.code]++;
      }
    }
  }

  const areaAverages: Partial<Record<TppAreaCode, number>> = {};
  for (const area of TPP_AREAS) {
    const cnt = areaCounts[area.code];
    if (cnt > 0) {
      areaAverages[area.code] = areaSums[area.code] / cnt;
    }
  }

  return {
    evaluatedShifts,
    totalShifts: shifts.length,
    countO,
    countB,
    countA,
    countI,
    overallAverage: totalCount > 0 ? totalSum / totalCount : null,
    areaAverages,
  };
}
