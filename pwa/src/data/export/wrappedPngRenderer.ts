import { getOrderedStations } from '../models.ts';
import { formatDateIt } from '../schedule/dateUtils.ts';
import { formatDurationMinutes } from '../schedule/nextShiftResolver.ts';
import { squadShortLabel } from '../schedule/shiftScheduleEngine.ts';
import { tppFormattedTotal, tppProgressFraction, tppRemainingMinutes } from '../stats/statsEngine.ts';
import type { ReportExportData } from './reportExportModels.ts';

const BASE_WIDTH = 1080;
const MARGIN_X = 64;
const CONTENT_W = BASE_WIDTH - MARGIN_X * 2;
const CARD_GAP = 22;
const BOTTOM_PADDING = 52;
const FONT_FAMILY = '-apple-system, BlinkMacSystemFont, "SF Pro Display", "Segoe UI", Roboto, sans-serif';

interface WrappedPalette {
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

const DARK_PALETTE: WrappedPalette = {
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
};

const LIGHT_PALETTE: WrappedPalette = {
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
};

const COLOR_BASE_BLUE = 'rgb(91, 155, 213)';
const COLOR_AVANZATA_RED = 'rgb(220, 90, 86)';
const COLOR_SECONDARI_GREEN = 'rgb(82, 168, 105)';
const COLOR_ASSISTENZA_VIOLET = 'rgb(142, 107, 200)';

const SEV_RED = 'rgb(198, 40, 40)';
const SEV_YELLOW = 'rgb(249, 168, 37)';
const SEV_GREEN = 'rgb(46, 125, 50)';
const SEV_WHITE = 'rgb(224, 230, 234)';

interface BarSegment {
  label: string;
  count: number;
  color: string;
}

function shouldShowTppCard(data: ReportExportData): boolean {
  return data.role.code === 'TPP' || data.tppProgress.extraHours > 0;
}

function singleShiftExtrasHeight(data: ReportExportData): number {
  const s = data.singleShift;
  if (!s) return 0;
  const hasMulti = s.stations.length > 1;
  const hasNotes = s.notes.trim().length > 0;
  if (hasMulti && hasNotes) return 122;
  if (hasMulti || hasNotes) return 84;
  return 0;
}

function serviceBreakdownCardHeight(data: ReportExportData): number {
  const st = data.stats;
  const hasSegments =
    st.baseCount > 0 ||
    st.avanzataCount > 0 ||
    st.secondariCount > 0 ||
    data.assistenzaCount > 0;
  return hasSegments ? 224 : 156;
}

function interventionsCardHeight(data: ReportExportData): number {
  const st = data.stats;
  const hasIv = st.totalInterventions > 0;
  const hasRet =
    st.returnNero + st.returnRosso + st.returnGiallo + st.returnVerde + st.returnBianco > 0;
  const hasSec = data.singleShift !== null && data.singleShift.secondaryTripsCount > 0;
  let h = 76;
  h += hasIv ? 122 + (hasRet ? 40 : 0) : 42;
  if (hasSec) h += 50;
  return h;
}

function computeTotalHeight(data: ReportExportData): number {
  let h = 278 + 152 + CARD_GAP;
  if (data.singleShift !== null) {
    const stripH = singleShiftExtrasHeight(data);
    if (stripH > 0) h += stripH + CARD_GAP;
    h += interventionsCardHeight(data);
  } else {
    h += serviceBreakdownCardHeight(data) + CARD_GAP;
    h += interventionsCardHeight(data);
    if (shouldShowTppCard(data)) {
      h += CARD_GAP + 154;
    }
  }
  return Math.round(h + BOTTOM_PADDING);
}

function roundRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  const radius = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + radius, y);
  ctx.arcTo(x + w, y, x + w, y + h, radius);
  ctx.arcTo(x + w, y + h, x, y + h, radius);
  ctx.arcTo(x, y + h, x, y, radius);
  ctx.arcTo(x, y, x + w, y, radius);
  ctx.closePath();
}

function drawRoundedCard(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
  fill: string,
  stroke?: string,
  lineWidth: number = 2
) {
  roundRectPath(ctx, x, y, w, h, r);
  ctx.fillStyle = fill;
  ctx.fill();
  if (stroke) {
    ctx.strokeStyle = stroke;
    ctx.lineWidth = lineWidth;
    ctx.stroke();
  }
}

function ellipsize(ctx: CanvasRenderingContext2D, text: string, maxW: number): string {
  if (!text || ctx.measureText(text).width <= maxW) return text;
  const suffix = '…';
  const suffixW = ctx.measureText(suffix).width;
  const target = Math.max(0, maxW - suffixW);
  let lo = 0;
  let hi = text.length;
  while (lo < hi) {
    const mid = Math.ceil((lo + hi) / 2);
    if (ctx.measureText(text.slice(0, mid)).width <= target) lo = mid;
    else hi = mid - 1;
  }
  return text.slice(0, lo) + suffix;
}

function drawStackedBar(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  segments: BarSegment[],
  trackBg: string
) {
  drawRoundedCard(ctx, x, y, w, h, h / 2, trackBg);
  const total = segments.reduce((sum, s) => sum + s.count, 0);
  if (total <= 0) return;
  ctx.save();
  roundRectPath(ctx, x, y, w, h, h / 2);
  ctx.clip();
  let curX = x;
  segments.forEach((seg, idx) => {
    const segW = idx === segments.length - 1 ? x + w - curX : (w * seg.count) / total;
    ctx.fillStyle = seg.color;
    ctx.fillRect(curX, y, Math.max(0, segW), h);
    curX += segW;
  });
  ctx.restore();
}

function renderWrappedCanvas(data: ReportExportData, isDark: boolean): HTMLCanvasElement {
  const totalHeight = computeTotalHeight(data);
  const canvas = document.createElement('canvas');
  canvas.width = BASE_WIDTH;
  canvas.height = totalHeight;
  try {
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas 2D non disponibile.');

    const pal = isDark ? DARK_PALETTE : LIGHT_PALETTE;

  // Background & soft radial glows
  const bgGrad = ctx.createLinearGradient(0, 0, 0, totalHeight);
  bgGrad.addColorStop(0, pal.bgTop);
  bgGrad.addColorStop(1, pal.bgBottom);
  ctx.fillStyle = bgGrad;
  ctx.fillRect(0, 0, BASE_WIDTH, totalHeight);

  const glow1 = ctx.createRadialGradient(940, 190, 0, 940, 190, 540);
  glow1.addColorStop(0, pal.glowPrimary);
  glow1.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = glow1;
  ctx.fillRect(0, 0, BASE_WIDTH, totalHeight);

  const glow2Y = Math.max(320, totalHeight - 220);
  const glow2 = ctx.createRadialGradient(140, glow2Y, 0, 140, glow2Y, 500);
  glow2.addColorStop(0, pal.glowSecondary);
  glow2.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = glow2;
  ctx.fillRect(0, 0, BASE_WIDTH, totalHeight);

  // Header
  const centerY = 86;
  const badgeText = data.volunteerName
    ? `${data.volunteerName} • ${squadShortLabel(data.squadNumber)}`
    : squadShortLabel(data.squadNumber);
  ctx.font = `700 22px ${FONT_FAMILY}`;
  const badgeEllipsized = ellipsize(ctx, badgeText, 340);
  const badgeW = ctx.measureText(badgeEllipsized).width + 44;
  const badgeH = 50;
  const badgeLeft = BASE_WIDTH - MARGIN_X - badgeW;
  drawRoundedCard(ctx, badgeLeft, centerY - badgeH / 2, badgeW, badgeH, 25, pal.pillBg);
  ctx.fillStyle = pal.pillText;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'center';
  ctx.fillText(badgeEllipsized, badgeLeft + badgeW / 2, centerY + 1);

  ctx.textAlign = 'left';
  ctx.font = `700 24px ${FONT_FAMILY}`;
  ctx.fillStyle = pal.accentGreen;
  ctx.fillText(ellipsize(ctx, data.headerTitle, Math.max(180, badgeLeft - 18 - MARGIN_X)), MARGIN_X, centerY + 1);

  // Hero Title
  ctx.textBaseline = 'alphabetic';
  ctx.font = `700 62px ${FONT_FAMILY}`;
  ctx.fillStyle = pal.textPrimary;
  ctx.fillText(ellipsize(ctx, data.heroTitle, CONTENT_W), MARGIN_X, 194);

  ctx.font = `400 26px ${FONT_FAMILY}`;
  ctx.fillStyle = pal.textSecondary;
  const single = data.singleShift;
  const subtitle = single
    ? `${single.kindLabel}  •  ${single.statusLabel}`
    : data.scope.type === 'total'
      ? `${data.role.label}  •  al ${formatDateIt(data.generatedDateIso)}`
      : data.role.label;
  ctx.fillText(ellipsize(ctx, subtitle, CONTENT_W), MARGIN_X, 240);

  // Primary KPI row
  let cursorY = 278;
  const kpiH = 152;
  const kpiGap = 20;
  const kpiW = (CONTENT_W - kpiGap) / 2;

  const drawHeroKpi = (x: number, y: number, w: number, h: number, label: string, val: string, sub: string) => {
    const grad = ctx.createLinearGradient(x, y, x + w, y + h);
    grad.addColorStop(0, pal.heroStart);
    grad.addColorStop(1, pal.heroEnd);
    roundRectPath(ctx, x, y, w, h, 26);
    ctx.fillStyle = grad;
    ctx.fill();

    const pad = 26;
    ctx.font = `700 18px ${FONT_FAMILY}`;
    ctx.fillStyle = 'rgba(255,255,255,0.84)';
    ctx.fillText(label, x + pad, y + 36);

    ctx.font = `700 50px ${FONT_FAMILY}`;
    ctx.fillStyle = '#FFFFFF';
    ctx.fillText(ellipsize(ctx, val, w - pad * 2), x + pad, y + 96);

    ctx.font = `500 20px ${FONT_FAMILY}`;
    ctx.fillStyle = 'rgba(255,255,255,0.88)';
    ctx.fillText(ellipsize(ctx, sub, w - pad * 2), x + pad, y + 130);
  };

  const drawStdKpi = (x: number, y: number, w: number, h: number, label: string, val: string, sub: string) => {
    drawRoundedCard(ctx, x, y, w, h, 26, pal.cardBg, pal.cardStroke);
    const pad = 26;
    ctx.font = `700 18px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textSecondary;
    ctx.fillText(label, x + pad, y + 36);

    ctx.font = `700 48px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textPrimary;
    ctx.fillText(ellipsize(ctx, val, w - pad * 2), x + pad, y + 96);

    ctx.font = `400 20px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textSecondary;
    ctx.fillText(ellipsize(ctx, sub, w - pad * 2), x + pad, y + 130);
  };

  if (single !== null) {
    drawHeroKpi(
      MARGIN_X,
      cursorY,
      kpiW,
      kpiH,
      'DURATA',
      single.durationFormatted,
      `${single.startTime} – ${single.endTime}`
    );
    const firstStation =
      data.scope.type === 'singleShift' ? getOrderedStations(data.scope.shift)[0] : undefined;
    const stationVal =
      firstStation && firstStation.stationCode.trim()
        ? firstStation.stationCode.toLowerCase() === String(firstStation.vehicleType).toLowerCase()
          ? firstStation.stationCode
          : `${firstStation.stationCode} ${firstStation.vehicleType}`.trim()
        : single.isAssistenza
          ? 'Evento'
          : '—';
    const stationSub =
      single.isAssistenza && single.eventName
        ? single.eventName
        : single.stations.length > 1
          ? `${single.stations.length} postazioni • ${single.checklistSummary}`
          : single.checklistSummary;
    drawStdKpi(
      MARGIN_X + kpiW + kpiGap,
      cursorY,
      kpiW,
      kpiH,
      single.isAssistenza ? 'EVENTO / POST.' : 'POSTAZIONE',
      stationVal,
      stationSub
    );
    cursorY += kpiH + CARD_GAP;

    const stripH = singleShiftExtrasHeight(data);
    if (stripH > 0) {
      drawRoundedCard(ctx, MARGIN_X, cursorY, CONTENT_W, stripH, 24, pal.cardBg, pal.cardStroke);
      const pad = 26;
      const innerW = CONTENT_W - pad * 2;
      let lineY = cursorY + 48;
      if (single.stations.length > 1) {
        ctx.font = `700 21px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.accentGreen;
        const tag = 'Postazioni: ';
        const tw = ctx.measureText(tag).width;
        ctx.fillText(tag, MARGIN_X + pad, lineY);
        ctx.font = `400 22px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.textPrimary;
        ctx.fillText(ellipsize(ctx, single.stations.join(' • '), innerW - tw), MARGIN_X + pad + tw, lineY);
        lineY += 38;
      }
      if (single.notes) {
        ctx.font = `700 21px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.accentGreen;
        const tag = 'Note: ';
        const tw = ctx.measureText(tag).width;
        ctx.fillText(tag, MARGIN_X + pad, lineY);
        ctx.font = `400 22px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.textPrimary;
        const cleanSingleNotes = single.notes.replace(/\s+/g, ' ').trim();
        ctx.fillText(ellipsize(ctx, cleanSingleNotes, innerW - tw), MARGIN_X + pad + tw, lineY);
      }
      cursorY += stripH + CARD_GAP;
    }
  } else {
    const st = data.stats;
    const shiftsSub =
      data.assistenzaCount > 0 && st.unassignedOrAbsentCount > 0
        ? `${data.assistenzaCount} assistenze • ${st.unassignedOrAbsentCount} assenti`
        : data.assistenzaCount > 0
          ? `+ ${data.assistenzaCount} assistenze eventi`
          : st.unassignedOrAbsentCount > 0
            ? `${st.unassignedOrAbsentCount} assenti / N.D.`
            : 'Turni attivi registrati';
    drawHeroKpi(MARGIN_X, cursorY, kpiW, kpiH, 'GUARDIE', `${st.totalActiveShifts}`, shiftsSub);

    const hoursSub =
      data.assistenzaMinutes > 0
        ? `+ ${data.totalAssistenzaHoursFormatted} in assistenze`
        : data.secondaryTripsCount > 0
          ? `${data.secondaryTripsCount} trasporti secondari`
          : 'Totale ore in servizio';
    drawStdKpi(
      MARGIN_X + kpiW + kpiGap,
      cursorY,
      kpiW,
      kpiH,
      'ORE DI SERVIZIO',
      data.totalShiftHoursFormatted,
      hoursSub
    );
    cursorY += kpiH + CARD_GAP;

    // Breakdown card
    const brkH = serviceBreakdownCardHeight(data);
    drawRoundedCard(ctx, MARGIN_X, cursorY, CONTENT_W, brkH, 26, pal.cardBg, pal.cardStroke);
    const pad = 28;
    const innerW = CONTENT_W - pad * 2;
    ctx.font = `700 25px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textPrimary;
    ctx.fillText('BASI VS AVANZATE', MARGIN_X + pad, cursorY + 44);

    const segments: BarSegment[] = [];
    if (st.baseCount > 0) segments.push({ label: 'Base MSB', count: st.baseCount, color: COLOR_BASE_BLUE });
    if (st.avanzataCount > 0) segments.push({ label: 'Avanzata MSA', count: st.avanzataCount, color: COLOR_AVANZATA_RED });
    if (st.secondariCount > 0) segments.push({ label: 'Secondari', count: st.secondariCount, color: COLOR_SECONDARI_GREEN });
    if (data.assistenzaCount > 0) segments.push({ label: 'Assistenze', count: data.assistenzaCount, color: COLOR_ASSISTENZA_VIOLET });

    const totalSeg = segments.reduce((sum, s) => sum + s.count, 0);
    if (totalSeg === 0) {
      drawRoundedCard(ctx, MARGIN_X + pad, cursorY + 72, innerW, 32, 16, pal.trackBg);
      ctx.font = `400 21px ${FONT_FAMILY}`;
      ctx.fillStyle = pal.textSecondary;
      ctx.fillText('Nessuna postazione assegnata nel periodo', MARGIN_X + pad, cursorY + 136);
    } else {
      drawStackedBar(ctx, MARGIN_X + pad, cursorY + 72, innerW, 32, segments, pal.trackBg);
      const legendY = cursorY + 154;
      const dotSize = 18;
      const colW = innerW / segments.length;
      segments.forEach((seg, idx) => {
        const x = MARGIN_X + pad + idx * colW;
        drawRoundedCard(ctx, x, legendY - 15, dotSize, dotSize, 5, seg.color);
        const pct = Math.floor((seg.count * 100) / totalSeg);
        const textX = x + dotSize + 10;
        const maxLW = Math.max(60, colW - dotSize - 18);
        ctx.font = `700 22px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.textPrimary;
        ctx.fillText(ellipsize(ctx, seg.label, maxLW), textX, legendY);
        ctx.font = `400 20px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.textSecondary;
        ctx.fillText(ellipsize(ctx, `${seg.count} (${pct}%)`, maxLW), textX, legendY + 28);
      });
    }
    cursorY += brkH + CARD_GAP;
  }

  // Unified Interventions Card
  const ivH = interventionsCardHeight(data);
  drawRoundedCard(ctx, MARGIN_X, cursorY, CONTENT_W, ivH, 26, pal.cardBg, pal.cardStroke);
  {
    const pad = 28;
    const innerW = CONTENT_W - pad * 2;
    const st = data.stats;

    ctx.font = `700 25px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textPrimary;
    ctx.fillText('INTERVENTI 118', MARGIN_X + pad, cursorY + 44);

    ctx.font = `700 28px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.accentGreen;
    const rightStr =
      single === null && st.totalInterventions > 0
        ? `${st.totalInterventions}  •  media ${st.avgInterventionsPerShift.toFixed(1).replace('.', ',')}/g`
        : `${st.totalInterventions}`;
    ctx.textAlign = 'right';
    ctx.fillText(rightStr, MARGIN_X + CONTENT_W - pad, cursorY + 44);
    ctx.textAlign = 'left';

    let y = cursorY + 74;
    if (st.totalInterventions === 0) {
      ctx.font = `400 20px ${FONT_FAMILY}`;
      ctx.fillStyle = pal.textSecondary;
      ctx.fillText('Nessuna emergenza 118 registrata', MARGIN_X + pad, y + 18);
      y += 42;
    } else {
      ctx.font = `700 19px ${FONT_FAMILY}`;
      ctx.fillStyle = pal.textSecondary;
      ctx.fillText('Codici chiamata', MARGIN_X + pad, y + 12);
      y += 24;

      const chipH = 52;
      const chipGap = 12;
      const chipW = (innerW - chipGap * 3) / 4;
      const sevs = [
        { name: 'Rosso', count: st.callRosso, bg: SEV_RED, fg: '#FFFFFF' },
        { name: 'Giallo', count: st.callGiallo, bg: SEV_YELLOW, fg: '#1A1400' },
        { name: 'Verde', count: st.callVerde, bg: SEV_GREEN, fg: '#FFFFFF' },
        { name: 'Bianco', count: st.callBianco, bg: SEV_WHITE, fg: '#263238' },
      ];
      sevs.forEach((s, idx) => {
        const cx = MARGIN_X + pad + idx * (chipW + chipGap);
        drawRoundedCard(ctx, cx, y, chipW, chipH, 14, s.bg);
        ctx.font = `700 22px ${FONT_FAMILY}`;
        ctx.fillStyle = s.fg;
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillText(
          ellipsize(ctx, `${s.name} ${s.count}`, Math.max(40, chipW - 12)),
          cx + chipW / 2,
          y + chipH / 2 + 1
        );
      });
      ctx.textAlign = 'left';
      ctx.textBaseline = 'alphabetic';
      y += chipH + 14;

      const barSegs: BarSegment[] = [];
      if (st.callRosso > 0) barSegs.push({ label: 'R', count: st.callRosso, color: SEV_RED });
      if (st.callGiallo > 0) barSegs.push({ label: 'G', count: st.callGiallo, color: SEV_YELLOW });
      if (st.callVerde > 0) barSegs.push({ label: 'V', count: st.callVerde, color: SEV_GREEN });
      if (st.callBianco > 0) barSegs.push({ label: 'B', count: st.callBianco, color: SEV_WHITE });
      if (barSegs.length > 0) {
        drawStackedBar(ctx, MARGIN_X + pad, y, innerW, 14, barSegs, pal.trackBg);
      }
      y += 32;

      const returnParts: string[] = [];
      if (st.returnNero > 0) returnParts.push(`Nero ${st.returnNero}`);
      if (st.returnRosso > 0) returnParts.push(`Rosso ${st.returnRosso}`);
      if (st.returnGiallo > 0) returnParts.push(`Giallo ${st.returnGiallo}`);
      if (st.returnVerde > 0) returnParts.push(`Verde ${st.returnVerde}`);
      if (st.returnBianco > 0) returnParts.push(`Bianco ${st.returnBianco}`);
      if (returnParts.length > 0) {
        ctx.font = `400 20px ${FONT_FAMILY}`;
        ctx.fillStyle = pal.textSecondary;
        ctx.fillText(ellipsize(ctx, `Rientro:  ${returnParts.join('  •  ')}`, innerW), MARGIN_X + pad, y + 14);
        y += 40;
      }
    }

    if (single !== null && single.secondaryTripsCount > 0) {
      drawRoundedCard(ctx, MARGIN_X + pad, y, innerW, 38, 12, pal.pillBg);
      ctx.font = `700 20px ${FONT_FAMILY}`;
      ctx.fillStyle = pal.pillText;
      ctx.textBaseline = 'middle';
      ctx.fillText(
        `Trasporti secondari effettuati: ${single.secondaryTripsCount}`,
        MARGIN_X + pad + 16,
        y + 19
      );
      ctx.textBaseline = 'alphabetic';
    }
  }
  cursorY += ivH + CARD_GAP;

  // Optional TPP 100h Card (never on single shift, never with certs/expiries)
  if (single === null && shouldShowTppCard(data)) {
    const tppH = 154;
    drawRoundedCard(ctx, MARGIN_X, cursorY, CONTENT_W, tppH, 26, pal.cardBg, pal.cardStroke);
    const pad = 28;
    const innerW = CONTENT_W - pad * 2;
    ctx.font = `700 23px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textPrimary;
    ctx.fillText('TIROCINIO PRATICO PROTETTO (100H)', MARGIN_X + pad, cursorY + 42);

    ctx.font = `700 25px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.accentGreen;
    ctx.textAlign = 'right';
    ctx.fillText(
      `${tppFormattedTotal(data.tppProgress)} / ${data.tppProgress.targetHours}h`,
      MARGIN_X + CONTENT_W - pad,
      cursorY + 42
    );
    ctx.textAlign = 'left';

    const frac = tppProgressFraction(data.tppProgress);
    drawRoundedCard(ctx, MARGIN_X + pad, cursorY + 64, innerW, 20, 10, pal.trackBg);
    if (frac > 0) {
      drawRoundedCard(
        ctx,
        MARGIN_X + pad,
        cursorY + 64,
        Math.max(20, innerW * frac),
        20,
        10,
        pal.accentGreen
      );
    }

    const rem = tppRemainingMinutes(data.tppProgress);
    const sub =
      rem === 0
        ? 'Obiettivo 100 ore completato!'
        : `Mancano ${formatDurationMinutes(rem)} • ${data.tppProgress.countedShifts} turni conteggiati`;
    ctx.font = `400 20px ${FONT_FAMILY}`;
    ctx.fillStyle = pal.textSecondary;
    ctx.fillText(ellipsize(ctx, sub, innerW), MARGIN_X + pad, cursorY + 124);
  }

    return canvas;
  } catch (err) {
    canvas.width = 0;
    canvas.height = 0;
    throw err;
  }
}

export function renderWrappedPngDataUrl(data: ReportExportData, isDark: boolean): string {
  const canvas = renderWrappedCanvas(data, isDark);
  try {
    return canvas.toDataURL('image/png');
  } finally {
    canvas.width = 0;
    canvas.height = 0;
  }
}

export function renderWrappedPngBlob(data: ReportExportData, isDark: boolean): Promise<Blob> {
  return new Promise((resolve, reject) => {
    let canvas: HTMLCanvasElement | null = null;
    try {
      canvas = renderWrappedCanvas(data, isDark);
      canvas.toBlob((blob) => {
        if (canvas) {
          canvas.width = 0;
          canvas.height = 0;
        }
        if (blob) resolve(blob);
        else reject(new Error('Impossibile generare PNG.'));
      }, 'image/png');
    } catch (err) {
      if (canvas) {
        canvas.width = 0;
        canvas.height = 0;
      }
      reject(err instanceof Error ? err : new Error('Impossibile generare PNG.'));
    }
  });
}
