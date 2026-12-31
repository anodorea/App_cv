export const DEFAULT_ORGANIZATION_NAME = 'CVTO';
export const CROCE_ROSSA_NAME = 'CRI';

export type OrgAccentKey = 'green' | 'red';
export type OrgChoiceMode = 'CV_TORINO' | 'CROCE_ROSSA' | 'OTHER';

export const ORG_META_THEME_COLORS: Record<OrgAccentKey, { dark: string; light: string }> = {
  green: { dark: '#111412', light: '#F7F9F7' },
  red: { dark: '#151111', light: '#FAF7F7' },
};

export function normalizeOrgAccentKey(raw: string | null | undefined): OrgAccentKey {
  return raw === 'red' ? 'red' : 'green';
}

function normalizeOrgText(input: string): string {
  return input
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
}

export function resolveOrgMode(organizationName: string | null | undefined): OrgChoiceMode {
  const text = normalizeOrgText(organizationName ?? '');
  if (
    !text ||
    text === 'cvto' ||
    text === 'croce verde torino' ||
    text === 'soccorritore cvto'
  ) {
    return 'CV_TORINO';
  }
  if (
    text === 'cri' ||
    text === 'croce rossa' ||
    text === 'croce rossa italiana' ||
    text === 'soccorritore cri'
  ) {
    return 'CROCE_ROSSA';
  }
  return 'OTHER';
}

export function formatOrgHeaderLabel(organizationName: string | null | undefined): string {
  const mode = resolveOrgMode(organizationName);
  if (mode === 'CV_TORINO') return 'Soccorritore CVTO';
  if (mode === 'CROCE_ROSSA') return 'Soccorritore CRI';
  const trimmed = (organizationName ?? '').trim();
  if (!trimmed) return 'Soccorritore CVTO';
  if (/^(soccorritore|volontari[oa])\b/i.test(trimmed)) return trimmed;
  return `Soccorritore • ${trimmed}`;
}

export function resolveOrgAccent(organizationName: string | null | undefined): OrgAccentKey {
  if (!organizationName) return 'green';
  const text = normalizeOrgText(organizationName);
  if (!text) return 'green';
  if (text.includes('croce verde') || /\bcvto\b/.test(text)) return 'green';
  if (
    text.includes('croce rossa') ||
    /\bcri\b/.test(text) ||
    text.includes('red cross')
  ) {
    return 'red';
  }
  return 'green';
}

export interface OrgPdfPalette {
  primary: [number, number, number];
  emerald: [number, number, number];
  lightBg: [number, number, number];
  stripeBg: [number, number, number];
  border: [number, number, number];
  headBg: [number, number, number];
}

const PDF_PALETTES: Record<OrgAccentKey, OrgPdfPalette> = {
  green: {
    primary: [27, 110, 58],
    emerald: [4, 120, 87],
    lightBg: [243, 247, 244],
    stripeBg: [248, 250, 249],
    border: [214, 224, 217],
    headBg: [225, 240, 230],
  },
  red: {
    primary: [179, 38, 30],
    emerald: [198, 40, 40],
    lightBg: [250, 243, 243],
    stripeBg: [252, 248, 248],
    border: [232, 215, 215],
    headBg: [248, 225, 225],
  },
};

export function getOrgPdfPalette(accent: OrgAccentKey): OrgPdfPalette {
  return PDF_PALETTES[accent];
}

export interface OrgWrappedPalette {
  bgTop: string;
  bgBottom: string;
  glowPrimary: string;
  glowSecondary: string;
  cardBg: string;
  cardStroke: string;
  heroStart: string;
  heroEnd: string;
  textPrimary: string;
  textSecondary: string;
  accentGreen: string;
  pillBg: string;
  pillText: string;
  trackBg: string;
}

const WRAPPED_DARK_PALETTES: Record<OrgAccentKey, OrgWrappedPalette> = {
  green: {
    bgTop: 'rgb(10, 22, 16)',
    bgBottom: 'rgb(16, 20, 18)',
    glowPrimary: 'rgba(4, 120, 87, 0.28)',
    glowSecondary: 'rgba(27, 110, 58, 0.18)',
    cardBg: 'rgb(25, 34, 29)',
    cardStroke: 'rgba(122, 216, 150, 0.19)',
    heroStart: 'rgb(4, 120, 87)',
    heroEnd: 'rgb(22, 92, 54)',
    textPrimary: 'rgb(241, 245, 242)',
    textSecondary: 'rgb(163, 178, 168)',
    accentGreen: 'rgb(122, 216, 150)',
    pillBg: 'rgb(30, 54, 41)',
    pillText: 'rgb(174, 236, 194)',
    trackBg: 'rgb(42, 54, 47)',
  },
  red: {
    bgTop: 'rgb(26, 14, 14)',
    bgBottom: 'rgb(21, 17, 17)',
    glowPrimary: 'rgba(198, 40, 40, 0.28)',
    glowSecondary: 'rgba(179, 38, 30, 0.18)',
    cardBg: 'rgb(36, 26, 26)',
    cardStroke: 'rgba(242, 139, 130, 0.2)',
    heroStart: 'rgb(198, 40, 40)',
    heroEnd: 'rgb(138, 28, 24)',
    textPrimary: 'rgb(245, 241, 241)',
    textSecondary: 'rgb(184, 166, 166)',
    accentGreen: 'rgb(242, 139, 130)',
    pillBg: 'rgb(64, 28, 28)',
    pillText: 'rgb(252, 210, 206)',
    trackBg: 'rgb(56, 40, 40)',
  },
};

const WRAPPED_LIGHT_PALETTES: Record<OrgAccentKey, OrgWrappedPalette> = {
  green: {
    bgTop: 'rgb(241, 248, 244)',
    bgBottom: 'rgb(248, 250, 249)',
    glowPrimary: 'rgba(4, 120, 87, 0.16)',
    glowSecondary: 'rgba(91, 155, 213, 0.12)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(27, 110, 58, 0.16)',
    heroStart: 'rgb(4, 120, 87)',
    heroEnd: 'rgb(27, 110, 58)',
    textPrimary: 'rgb(22, 29, 25)',
    textSecondary: 'rgb(86, 102, 92)',
    accentGreen: 'rgb(27, 110, 58)',
    pillBg: 'rgb(215, 243, 223)',
    pillText: 'rgb(7, 41, 20)',
    trackBg: 'rgb(224, 233, 227)',
  },
  red: {
    bgTop: 'rgb(251, 242, 242)',
    bgBottom: 'rgb(250, 247, 247)',
    glowPrimary: 'rgba(198, 40, 40, 0.14)',
    glowSecondary: 'rgba(179, 38, 30, 0.09)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(179, 38, 30, 0.16)',
    heroStart: 'rgb(198, 40, 40)',
    heroEnd: 'rgb(154, 28, 28)',
    textPrimary: 'rgb(30, 22, 22)',
    textSecondary: 'rgb(104, 86, 86)',
    accentGreen: 'rgb(179, 38, 30)',
    pillBg: 'rgb(250, 220, 220)',
    pillText: 'rgb(76, 14, 14)',
    trackBg: 'rgb(236, 224, 224)',
  },
};

export function getOrgWrappedPalette(accent: OrgAccentKey, isDark: boolean): OrgWrappedPalette {
  return isDark ? WRAPPED_DARK_PALETTES[accent] : WRAPPED_LIGHT_PALETTES[accent];
}
