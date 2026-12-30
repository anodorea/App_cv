export const DEFAULT_ORGANIZATION_NAME = 'Croce Verde Torino';

export type OrgAccentKey = 'green' | 'red' | 'blue' | 'amber' | 'orange' | 'violet';

export interface OrgPreset {
  label: string;
  accent: OrgAccentKey;
  swatch: string;
}

export const ORG_PRESETS: ReadonlyArray<OrgPreset> = [
  { label: 'Croce Verde Torino', accent: 'green', swatch: '#047857' },
  { label: 'Croce Rossa', accent: 'red', swatch: '#C62828' },
  { label: 'Croce Bianca', accent: 'blue', swatch: '#1D5FA7' },
  { label: 'Croce Gialla', accent: 'amber', swatch: '#B4690E' },
  { label: 'Croce Azzurra', accent: 'blue', swatch: '#1D5FA7' },
  { label: 'Misericordia', accent: 'amber', swatch: '#B4690E' },
  { label: 'ANPAS', accent: 'orange', swatch: '#C2410C' },
];

export const ORG_META_THEME_COLORS: Record<OrgAccentKey, { dark: string; light: string }> = {
  green: { dark: '#111412', light: '#F7F9F7' },
  red: { dark: '#151111', light: '#FAF7F7' },
  blue: { dark: '#101317', light: '#F6F8FB' },
  amber: { dark: '#15130F', light: '#FAF9F5' },
  orange: { dark: '#151210', light: '#FAF7F5' },
  violet: { dark: '#131116', light: '#F8F7FA' },
};

export function normalizeOrgAccentKey(raw: string | null | undefined): OrgAccentKey {
  if (
    raw === 'green' ||
    raw === 'red' ||
    raw === 'blue' ||
    raw === 'amber' ||
    raw === 'orange' ||
    raw === 'violet'
  ) {
    return raw;
  }
  return 'green';
}

function normalizeOrgText(input: string): string {
  return input
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
}

export function resolveOrgAccent(organizationName: string | null | undefined): OrgAccentKey {
  if (!organizationName) return 'green';
  const text = normalizeOrgText(organizationName);
  if (!text) return 'green';

  if (text.includes('croce verde') || /\bverd[ei]\b/.test(text) || text.includes('green cross')) {
    return 'green';
  }
  if (
    text.includes('croce rossa') ||
    /\bross[aoei]\b/.test(text) ||
    /\bcri\b/.test(text) ||
    text.includes('red cross')
  ) {
    return 'red';
  }
  if (
    text.includes('croce bianc') ||
    text.includes('croce azzurr') ||
    text.includes('croce blu') ||
    /\bazzurr[aoei]\b/.test(text) ||
    /\bblu\b/.test(text) ||
    /\bbianc[aohe]+\b/.test(text) ||
    text.includes('white cross') ||
    text.includes('blue cross')
  ) {
    return 'blue';
  }
  if (
    text.includes('croce giall') ||
    text.includes("croce d'oro") ||
    text.includes('croce oro') ||
    text.includes('misericordi') ||
    /\bgiall[aoei]\b/.test(text) ||
    /\boro\b/.test(text)
  ) {
    return 'amber';
  }
  if (
    text.includes('croce arancion') ||
    /\barancion[ei]\b/.test(text) ||
    /\banpas\b/.test(text) ||
    text.includes('pubblica assistenza')
  ) {
    return 'orange';
  }
  if (text.includes('croce viol') || /\bviol[ae]\b/.test(text)) {
    return 'violet';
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
  blue: {
    primary: [25, 86, 152],
    emerald: [29, 95, 167],
    lightBg: [242, 246, 251],
    stripeBg: [247, 249, 252],
    border: [212, 222, 235],
    headBg: [222, 234, 248],
  },
  amber: {
    primary: [154, 91, 10],
    emerald: [180, 105, 14],
    lightBg: [251, 247, 239],
    stripeBg: [252, 250, 245],
    border: [234, 222, 200],
    headBg: [248, 234, 204],
  },
  orange: {
    primary: [168, 56, 12],
    emerald: [194, 65, 12],
    lightBg: [251, 244, 240],
    stripeBg: [252, 248, 245],
    border: [235, 218, 208],
    headBg: [249, 228, 214],
  },
  violet: {
    primary: [98, 54, 168],
    emerald: [109, 40, 217],
    lightBg: [245, 242, 251],
    stripeBg: [249, 247, 252],
    border: [222, 214, 236],
    headBg: [234, 224, 249],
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
  blue: {
    bgTop: 'rgb(12, 19, 28)',
    bgBottom: 'rgb(16, 19, 23)',
    glowPrimary: 'rgba(29, 95, 167, 0.3)',
    glowSecondary: 'rgba(25, 86, 152, 0.18)',
    cardBg: 'rgb(24, 31, 40)',
    cardStroke: 'rgba(138, 184, 248, 0.2)',
    heroStart: 'rgb(29, 95, 167)',
    heroEnd: 'rgb(19, 64, 120)',
    textPrimary: 'rgb(240, 244, 248)',
    textSecondary: 'rgb(162, 176, 192)',
    accentGreen: 'rgb(138, 184, 248)',
    pillBg: 'rgb(24, 44, 68)',
    pillText: 'rgb(198, 222, 252)',
    trackBg: 'rgb(38, 48, 62)',
  },
  amber: {
    bgTop: 'rgb(26, 21, 12)',
    bgBottom: 'rgb(21, 19, 15)',
    glowPrimary: 'rgba(180, 105, 14, 0.28)',
    glowSecondary: 'rgba(154, 91, 10, 0.18)',
    cardBg: 'rgb(36, 31, 22)',
    cardStroke: 'rgba(245, 201, 107, 0.2)',
    heroStart: 'rgb(180, 105, 14)',
    heroEnd: 'rgb(128, 74, 8)',
    textPrimary: 'rgb(246, 243, 236)',
    textSecondary: 'rgb(186, 175, 154)',
    accentGreen: 'rgb(245, 201, 107)',
    pillBg: 'rgb(64, 48, 20)',
    pillText: 'rgb(252, 232, 184)',
    trackBg: 'rgb(56, 48, 32)',
  },
  orange: {
    bgTop: 'rgb(26, 17, 12)',
    bgBottom: 'rgb(21, 18, 16)',
    glowPrimary: 'rgba(194, 65, 12, 0.28)',
    glowSecondary: 'rgba(168, 56, 12, 0.18)',
    cardBg: 'rgb(36, 28, 23)',
    cardStroke: 'rgba(253, 169, 116, 0.2)',
    heroStart: 'rgb(194, 65, 12)',
    heroEnd: 'rgb(142, 46, 8)',
    textPrimary: 'rgb(246, 242, 239)',
    textSecondary: 'rgb(188, 170, 158)',
    accentGreen: 'rgb(253, 169, 116)',
    pillBg: 'rgb(68, 36, 20)',
    pillText: 'rgb(254, 218, 192)',
    trackBg: 'rgb(58, 43, 34)',
  },
  violet: {
    bgTop: 'rgb(20, 14, 28)',
    bgBottom: 'rgb(19, 17, 22)',
    glowPrimary: 'rgba(109, 40, 217, 0.28)',
    glowSecondary: 'rgba(98, 54, 168, 0.18)',
    cardBg: 'rgb(31, 26, 38)',
    cardStroke: 'rgba(196, 165, 247, 0.2)',
    heroStart: 'rgb(109, 40, 217)',
    heroEnd: 'rgb(76, 29, 149)',
    textPrimary: 'rgb(243, 241, 247)',
    textSecondary: 'rgb(174, 165, 188)',
    accentGreen: 'rgb(196, 165, 247)',
    pillBg: 'rgb(48, 32, 74)',
    pillText: 'rgb(226, 210, 252)',
    trackBg: 'rgb(48, 40, 62)',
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
  blue: {
    bgTop: 'rgb(239, 245, 252)',
    bgBottom: 'rgb(246, 248, 251)',
    glowPrimary: 'rgba(29, 95, 167, 0.14)',
    glowSecondary: 'rgba(25, 86, 152, 0.1)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(25, 86, 152, 0.16)',
    heroStart: 'rgb(29, 95, 167)',
    heroEnd: 'rgb(20, 68, 126)',
    textPrimary: 'rgb(20, 25, 32)',
    textSecondary: 'rgb(84, 96, 112)',
    accentGreen: 'rgb(25, 86, 152)',
    pillBg: 'rgb(218, 232, 250)',
    pillText: 'rgb(12, 42, 82)',
    trackBg: 'rgb(222, 230, 240)',
  },
  amber: {
    bgTop: 'rgb(252, 246, 234)',
    bgBottom: 'rgb(250, 249, 245)',
    glowPrimary: 'rgba(180, 105, 14, 0.15)',
    glowSecondary: 'rgba(154, 91, 10, 0.09)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(154, 91, 10, 0.18)',
    heroStart: 'rgb(180, 105, 14)',
    heroEnd: 'rgb(138, 78, 8)',
    textPrimary: 'rgb(30, 26, 20)',
    textSecondary: 'rgb(104, 94, 78)',
    accentGreen: 'rgb(154, 91, 10)',
    pillBg: 'rgb(252, 232, 196)',
    pillText: 'rgb(74, 42, 4)',
    trackBg: 'rgb(236, 228, 212)',
  },
  orange: {
    bgTop: 'rgb(252, 243, 237)',
    bgBottom: 'rgb(250, 247, 245)',
    glowPrimary: 'rgba(194, 65, 12, 0.14)',
    glowSecondary: 'rgba(168, 56, 12, 0.09)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(168, 56, 12, 0.16)',
    heroStart: 'rgb(194, 65, 12)',
    heroEnd: 'rgb(150, 48, 8)',
    textPrimary: 'rgb(30, 24, 20)',
    textSecondary: 'rgb(106, 90, 82)',
    accentGreen: 'rgb(168, 56, 12)',
    pillBg: 'rgb(252, 226, 208)',
    pillText: 'rgb(80, 26, 4)',
    trackBg: 'rgb(236, 224, 216)',
  },
  violet: {
    bgTop: 'rgb(245, 241, 252)',
    bgBottom: 'rgb(248, 247, 250)',
    glowPrimary: 'rgba(109, 40, 217, 0.14)',
    glowSecondary: 'rgba(98, 54, 168, 0.09)',
    cardBg: '#FFFFFF',
    cardStroke: 'rgba(98, 54, 168, 0.16)',
    heroStart: 'rgb(109, 40, 217)',
    heroEnd: 'rgb(82, 32, 160)',
    textPrimary: 'rgb(26, 22, 32)',
    textSecondary: 'rgb(96, 86, 110)',
    accentGreen: 'rgb(98, 54, 168)',
    pillBg: 'rgb(232, 220, 252)',
    pillText: 'rgb(44, 16, 88)',
    trackBg: 'rgb(228, 222, 238)',
  },
};

export function getOrgWrappedPalette(accent: OrgAccentKey, isDark: boolean): OrgWrappedPalette {
  return isDark ? WRAPPED_DARK_PALETTES[accent] : WRAPPED_LIGHT_PALETTES[accent];
}
