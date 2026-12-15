import type { ReturnOutcomeCode, SeverityCode } from '../data/catalog/codici118Catalog.ts';
import type { ServiceBucket, ShiftGridCategory } from '../data/models.ts';

export const CV_GREEN_PRIMARY = '#1B6E3A';
export const CV_GREEN_SELECTED = '#047857';

export const COLOR_BASE_BLUE = '#5B9BD5';
export const COLOR_BASE_BLUE_DARK = '#4A83BA';
export const COLOR_AVANZATA_RED = '#DC5A56';
export const COLOR_AVANZATA_RED_DARK = '#C94D49';
export const COLOR_SECONDARI_GREEN = '#52A869';
export const COLOR_SECONDARI_GREEN_DARK = '#428E56';
export const COLOR_ASSISTENZA_VIOLET = '#8E6BC8';
export const COLOR_ASSISTENZA_VIOLET_DARK = '#7D5AB8';
export const COLOR_GRAY_SHIFT = '#A7B6BE';
export const COLOR_GRAY_SHIFT_DARK = '#4D5960';
export const COLOR_FUTURE_SHIFT = '#D3D8D6';
export const COLOR_FUTURE_SHIFT_DARK = '#333936';

export const VIOLET_CONTAINER_LIGHT = '#EDE4FA';
export const VIOLET_ON_CONTAINER_LIGHT = '#28124D';
export const VIOLET_CONTAINER_DARK = '#352157';
export const VIOLET_ON_CONTAINER_DARK = '#E7DAFF';
export const VIOLET_BADGE_DARK = '#B395E8';
export const VIOLET_ON_BADGE_DARK = '#230F42';

export function vehicleColorFromCode(code: string): string {
  switch (code) {
    case 'MSA1':
    case 'MSA2':
      return COLOR_AVANZATA_RED;
    case 'MSB':
      return COLOR_BASE_BLUE;
    case 'SECONDARI':
      return COLOR_SECONDARI_GREEN;
    case 'ASSISTENZA':
      return COLOR_ASSISTENZA_VIOLET;
    default:
      return COLOR_GRAY_SHIFT;
  }
}

export function serviceBucketColor(bucket: ServiceBucket, isDark: boolean): string {
  switch (bucket) {
    case 'BASE':
      return isDark ? COLOR_BASE_BLUE_DARK : COLOR_BASE_BLUE;
    case 'AVANZATA':
      return isDark ? COLOR_AVANZATA_RED_DARK : COLOR_AVANZATA_RED;
    case 'SECONDARI':
      return isDark ? COLOR_SECONDARI_GREEN_DARK : COLOR_SECONDARI_GREEN;
    case 'ASSISTENZA':
      return isDark ? COLOR_ASSISTENZA_VIOLET_DARK : COLOR_ASSISTENZA_VIOLET;
  }
}

export function pastelGridBgColor(
  category: ShiftGridCategory,
  isDark: boolean,
  emptyColor: string
): string {
  switch (category) {
    case 'BASE_BLUE':
      return isDark ? COLOR_BASE_BLUE_DARK : COLOR_BASE_BLUE;
    case 'AVANZATA_RED':
      return isDark ? COLOR_AVANZATA_RED_DARK : COLOR_AVANZATA_RED;
    case 'SECONDARI_GREEN':
      return isDark ? COLOR_SECONDARI_GREEN_DARK : COLOR_SECONDARI_GREEN;
    case 'ASSISTENZA_VIOLET':
      return isDark ? COLOR_ASSISTENZA_VIOLET_DARK : COLOR_ASSISTENZA_VIOLET;
    case 'GRAY_UNASSIGNED_OR_ABSENT':
      return isDark ? COLOR_GRAY_SHIFT_DARK : COLOR_GRAY_SHIFT;
    case 'EMPTY':
      return emptyColor;
  }
}

export function severityColors(severity: SeverityCode): { bg: string; fg: string } {
  switch (severity) {
    case 'Bianco':
      return { bg: '#F5F5F5', fg: '#263238' };
    case 'Verde':
      return { bg: '#2E7D32', fg: '#FFFFFF' };
    case 'Giallo':
      return { bg: '#F9A825', fg: '#1A1400' };
    case 'Rosso':
      return { bg: '#C62828', fg: '#FFFFFF' };
  }
}

export function returnOutcomeColors(outcome: ReturnOutcomeCode): { bg: string; fg: string } {
  switch (outcome) {
    case 'Bianco':
      return { bg: '#F5F5F5', fg: '#263238' };
    case 'Verde':
      return { bg: '#2E7D32', fg: '#FFFFFF' };
    case 'Giallo':
      return { bg: '#F9A825', fg: '#1A1400' };
    case 'Rosso':
      return { bg: '#C62828', fg: '#FFFFFF' };
    case 'Nero':
      return { bg: '#1C1C1C', fg: '#FFFFFF' };
    case '':
      return { bg: '#CFD8DC', fg: '#263238' };
  }
}
