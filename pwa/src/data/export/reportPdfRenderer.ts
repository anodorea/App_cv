import { jsPDF } from 'jspdf';
import { formatDateIt } from '../schedule/dateUtils.ts';
import { formatDurationMinutes } from '../schedule/nextShiftResolver.ts';
import { squadLabel } from '../schedule/shiftScheduleEngine.ts';
import {
  tppFormattedTotal,
  tppOverTargetMinutes,
  tppRemainingMinutes,
} from '../stats/statsEngine.ts';
import {
  formatScoreIt,
  TPP_AREAS,
  tppAreaTupleLabel,
  tppGradeFromScore,
} from '../tpp/tppEvaluation.ts';
import type { ReportExportData } from './reportExportModels.ts';

const PAGE_W = 210;
const MARGIN_X = 16;
const CONTENT_W = PAGE_W - MARGIN_X * 2;
const TOP_Y = 18;
const BOTTOM_Y = 278;

const COLOR_PRIMARY: [number, number, number] = [27, 110, 58];
const COLOR_EMERALD: [number, number, number] = [4, 120, 87];
const COLOR_DARK: [number, number, number] = [25, 28, 26];
const COLOR_MUTED: [number, number, number] = [92, 105, 96];
const COLOR_LIGHT_BG: [number, number, number] = [243, 247, 244];
const COLOR_STRIPE_BG: [number, number, number] = [248, 250, 249];
const COLOR_BORDER: [number, number, number] = [214, 224, 217];
const COLOR_HEAD_BG: [number, number, number] = [225, 240, 230];

const WIN_ANSI_EXTRAS = new Set<number>([
  0x0152, 0x0153, 0x0160, 0x0161, 0x0178, 0x017d, 0x017e, 0x0192, 0x02c6, 0x02dc,
  0x2013, 0x2014, 0x2018, 0x2019, 0x201a, 0x201c, 0x201d, 0x201e, 0x2020, 0x2021,
  0x2022, 0x2026, 0x2030, 0x2039, 0x203a, 0x20ac, 0x2122,
]);

// jspdf helvetica needs winansi only
export function sanitizePdfText(text: string): string {
  const mapped = text
    .replaceAll('\u2713', '[OK]')
    .replaceAll('\u2714', '[OK]')
    .replaceAll('\u2717', '[X]')
    .replaceAll('\u2718', '[X]')
    .replaceAll('\u2192', '->')
    .replaceAll('\u2190', '<-')
    .replaceAll('\u2194', '<->')
    .replaceAll('\u2265', '>=')
    .replaceAll('\u2264', '<=')
    .replaceAll('\u2080', '0')
    .replaceAll('\u2081', '1')
    .replaceAll('\u2082', '2')
    .replaceAll('\u2083', '3')
    .replaceAll('\u00B2', '2')
    .replaceAll('\u00B3', '3');

  let out = '';
  for (const ch of mapped) {
    const cp = ch.codePointAt(0);
    if (cp === undefined) continue;
    if (
      cp === 0x09 ||
      cp === 0x0a ||
      (cp >= 0x20 && cp <= 0x7e) ||
      (cp >= 0xa0 && cp <= 0xff) ||
      WIN_ANSI_EXTRAS.has(cp)
    ) {
      out += ch;
    }
  }
  return out;
}

function hexToRgb(hex: string): [number, number, number] {
  const clean = hex.replace('#', '').trim();
  if (clean.length !== 6) return [46, 125, 50];
  const r = Number.parseInt(clean.slice(0, 2), 16);
  const g = Number.parseInt(clean.slice(2, 4), 16);
  const b = Number.parseInt(clean.slice(4, 6), 16);
  if (!Number.isFinite(r) || !Number.isFinite(g) || !Number.isFinite(b)) return [46, 125, 50];
  return [r, g, b];
}

function ellipsizePdfText(doc: jsPDF, text: string, maxW: number): string {
  const safe = sanitizePdfText(text);
  if (!safe || doc.getTextWidth(safe) <= maxW) return safe;
  const suffix = '...';
  let end = safe.length;
  while (end > 0 && doc.getTextWidth(`${safe.slice(0, end)}${suffix}`) > maxW) {
    end -= 1;
  }
  return end > 0 ? `${safe.slice(0, end).trimEnd()}${suffix}` : safe.slice(0, 1);
}

function buildVolunteerMetaLine(data: ReportExportData): string {
  const parts: string[] = [];
  if (data.volunteerName) parts.push(data.volunteerName);
  parts.push(squadLabel(data.squadNumber));
  return parts.join(' • ');
}

function renderTrainingPdf(doc: jsPDF, data: ReportExportData): void {
  let y = 13;

  const drawContinuationHeader = () => {
    doc.setFillColor(...COLOR_PRIMARY);
    doc.rect(0, 0, PAGE_W, 1.5, 'F');

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(9);
    doc.setTextColor(...COLOR_PRIMARY);
    doc.text(sanitizePdfText('Registro TPP'), MARGIN_X, 9);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8.5);
    doc.setTextColor(...COLOR_MUTED);
    const volText = ellipsizePdfText(doc, buildVolunteerMetaLine(data), 65);
    doc.text(volText, PAGE_W - MARGIN_X, 9, { align: 'right' });

    doc.setDrawColor(...COLOR_BORDER);
    doc.setLineWidth(0.3);
    doc.line(MARGIN_X, 11.5, PAGE_W - MARGIN_X, 11.5);
    y = 17;
  };

  const ensureSpace = (neededMm: number, onNewPage?: () => void): boolean => {
    if (y + neededMm > BOTTOM_Y) {
      doc.addPage();
      drawContinuationHeader();
      onNewPage?.();
      return true;
    }
    return false;
  };

  const drawSectionTitle = (title: string) => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10.5);
    doc.setTextColor(...COLOR_PRIMARY);
    doc.text(sanitizePdfText(title), MARGIN_X, y + 3.5);
    doc.setDrawColor(...COLOR_PRIMARY);
    doc.setLineWidth(0.4);
    doc.line(MARGIN_X, y + 5.2, PAGE_W - MARGIN_X, y + 5.2);
    y += 8;
  };

  const drawBadge = (
    left: number,
    top: number,
    text: string,
    bgHex: string,
    textHex: string,
    needsBorder: boolean
  ) => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(7.4);
    const safeText = ellipsizePdfText(doc, text, 30);
    const w = Math.max(11, doc.getTextWidth(safeText) + 4.4);
    const h = 4.8;
    const bg = hexToRgb(bgHex);
    const fg = hexToRgb(textHex);
    doc.setFillColor(...bg);
    if (needsBorder) {
      doc.setDrawColor(...COLOR_BORDER);
      doc.setLineWidth(0.25);
      doc.roundedRect(left, top, w, h, 1.2, 1.2, 'FD');
    } else {
      doc.roundedRect(left, top, w, h, 1.2, 1.2, 'F');
    }
    doc.setTextColor(...fg);
    doc.text(safeText, left + w / 2, top + 3.3, { align: 'center' });
  };

  // top banner
  doc.setFillColor(...COLOR_PRIMARY);
  doc.rect(0, 0, PAGE_W, 2.2, 'F');

  const bannerH = 19;
  doc.setFillColor(...COLOR_LIGHT_BG);
  doc.setDrawColor(...COLOR_BORDER);
  doc.setLineWidth(0.35);
  doc.roundedRect(MARGIN_X, y, CONTENT_W, bannerH, 2.5, 2.5, 'FD');

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(14);
  doc.setTextColor(...COLOR_DARK);
  doc.text(sanitizePdfText('Registro TPP'), MARGIN_X + 5, y + 8.5);

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9);
  doc.setTextColor(...COLOR_MUTED);
  const startIso = data.tppStartDateIso || data.shiftRows[0]?.dateIso || '';
  const startLabel = startIso ? `Inizio: ${formatDateIt(startIso)}` : '';
  const subParts = [buildVolunteerMetaLine(data), startLabel].filter(Boolean);
  doc.text(
    ellipsizePdfText(doc, subParts.join('  •  '), CONTENT_W - 10),
    MARGIN_X + 5,
    y + 14.8
  );
  y += bannerH + 5.5;

  // section 1 tpp summary
  ensureSpace(32);
  drawSectionTitle('1. Riepilogo');

  const tpp = data.tppProgress;
  const kpiGap = 3.5;
  const kpiW = (CONTENT_W - kpiGap) / 2;
  const kpiH = 17;

  const cards = [
    {
      label: 'ORE',
      value: `${tppFormattedTotal(tpp)} / ${tpp.targetHours}h`,
      sub: tpp.extraHours > 0 ? `incl. ${tpp.extraHours}h pregresse` : '',
    },
    {
      label: 'GUARDIE',
      value: `${tpp.countedShifts}`,
      sub: '',
    },
  ];

  cards.forEach((k, idx) => {
    const left = MARGIN_X + idx * (kpiW + kpiGap);
    if (idx === 0) {
      doc.setFillColor(...COLOR_EMERALD);
      doc.setDrawColor(...COLOR_EMERALD);
    } else {
      doc.setFillColor(...COLOR_LIGHT_BG);
      doc.setDrawColor(...COLOR_BORDER);
    }
    doc.setLineWidth(0.3);
    doc.roundedRect(left, y, kpiW, kpiH, 2, 2, 'FD');

    const hasSub = k.sub.length > 0;
    const labelY = hasSub ? y + 4.6 : y + 5.3;
    const valY = hasSub ? y + 10.9 : y + 12.7;

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(7.4);
    doc.setTextColor(...(idx === 0 ? ([232, 255, 244] as [number, number, number]) : COLOR_MUTED));
    doc.text(ellipsizePdfText(doc, k.label, kpiW - 6), left + 3.2, labelY);

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(13.5);
    doc.setTextColor(...(idx === 0 ? ([255, 255, 255] as [number, number, number]) : COLOR_DARK));
    doc.text(ellipsizePdfText(doc, k.value, kpiW - 6), left + 3.2, valY);

    if (hasSub) {
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(7.6);
      doc.setTextColor(232, 255, 244);
      doc.text(ellipsizePdfText(doc, k.sub, kpiW - 6), left + 3.2, y + 14.9);
    }
  });
  y += kpiH + 5.5;

  // section 2 table of counted shifts and services
  ensureSpace(24);
  drawSectionTitle(`2. Tabella Guardie e Servizi Conteggiati (${data.shiftRows.length})`);

  if (data.shiftRows.length === 0) {
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9);
    doc.setTextColor(...COLOR_MUTED);
    doc.text(
      sanitizePdfText('Nessuna guardia conteggiata per il tirocinio TPP.'),
      MARGIN_X,
      y + 4
    );
    y += 10;
  } else {
    const colWidths = [35, 22, 14, 39, 34, 34]; // sum 178mm
    const headers = ['Data & Turno', 'Orario', 'Ore', 'Postazione', 'Andata', 'Rientro'];
    const colX = [
      MARGIN_X,
      MARGIN_X + colWidths[0],
      MARGIN_X + colWidths[0] + colWidths[1],
      MARGIN_X + colWidths[0] + colWidths[1] + colWidths[2],
      MARGIN_X + colWidths[0] + colWidths[1] + colWidths[2] + colWidths[3],
      MARGIN_X + colWidths[0] + colWidths[1] + colWidths[2] + colWidths[3] + colWidths[4],
    ];

    const drawTableHeader = () => {
      const headH = 7;
      doc.setFillColor(...COLOR_HEAD_BG);
      doc.setDrawColor(...COLOR_BORDER);
      doc.setLineWidth(0.3);
      doc.roundedRect(MARGIN_X, y, CONTENT_W, headH, 1.5, 1.5, 'FD');

      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.8);
      doc.setTextColor(...COLOR_PRIMARY);
      headers.forEach((h, idx) => {
        doc.text(ellipsizePdfText(doc, h, colWidths[idx] - 2), colX[idx] + 1.2, y + 4.7);
      });
      y += headH;
    };

    ensureSpace(17);
    drawTableHeader();

    data.shiftRows.forEach((row, shiftIdx) => {
      const serviceCount = Math.max(1, row.services.length);
      const firstRowH = 9.2;
      const subRowH = 7;
      const blockH = firstRowH + (serviceCount - 1) * subRowH;

      if (serviceCount <= 8) {
        ensureSpace(blockH, drawTableHeader);
      }

      for (let subIdx = 0; subIdx < serviceCount; subIdx++) {
        const rowH = subIdx === 0 ? firstRowH : subRowH;
        let continued = false;
        if (serviceCount > 8) {
          continued = ensureSpace(rowH, drawTableHeader);
        }

        if (shiftIdx % 2 === 1) {
          doc.setFillColor(...COLOR_STRIPE_BG);
          doc.rect(MARGIN_X, y, CONTENT_W, rowH, 'F');
        }

        if (subIdx === 0) {
          doc.setFont('helvetica', 'bold');
          doc.setFontSize(7.8);
          doc.setTextColor(...COLOR_DARK);
          doc.text(
            ellipsizePdfText(doc, row.dateFormatted, colWidths[0] - 2),
            colX[0] + 1.2,
            y + 4
          );

          doc.setFont('helvetica', 'normal');
          doc.setFontSize(6.9);
          doc.setTextColor(...COLOR_MUTED);
          doc.text(
            ellipsizePdfText(
              doc,
              row.tppEvaluationSummary
                ? `${row.kindLabel} • Valut. ${row.tppEvaluationSummary}`
                : row.kindLabel,
              colWidths[0] - 2
            ),
            colX[0] + 1.2,
            y + 7.6
          );

          doc.setFont('helvetica', 'normal');
          doc.setFontSize(7.8);
          doc.setTextColor(...COLOR_DARK);
          doc.text(
            ellipsizePdfText(doc, `${row.startTime}-${row.endTime}`, colWidths[1] - 2),
            colX[1] + 1.2,
            y + 5.5
          );

          doc.setFont('helvetica', 'bold');
          doc.setFontSize(8.2);
          doc.setTextColor(...COLOR_PRIMARY);
          doc.text(
            ellipsizePdfText(doc, row.durationFormatted, colWidths[2] - 2),
            colX[2] + 1.2,
            y + 5.5
          );
        } else if (continued) {
          doc.setFont('helvetica', 'normal');
          doc.setFontSize(7);
          doc.setTextColor(...COLOR_MUTED);
          doc.text(
            ellipsizePdfText(doc, `${row.dateFormatted} (cont.)`, colWidths[0] - 2),
            colX[0] + 1.2,
            y + 4.6
          );
        }

        const textY = subIdx === 0 ? y + 5.5 : y + 4.6;
        const badgeTop = y + (rowH - 4.8) / 2;

        if (row.services.length === 0) {
          doc.setFont('helvetica', 'normal');
          doc.setFontSize(7.6);
          doc.setTextColor(...COLOR_DARK);
          doc.text(
            ellipsizePdfText(doc, row.stationsLabel, colWidths[3] - 2),
            colX[3] + 1.2,
            textY
          );
          doc.setTextColor(...COLOR_MUTED);
          doc.text(sanitizePdfText('Nessun servizio'), colX[4] + 1.2, textY);
          doc.text('-', colX[5] + 2, textY);
        } else {
          const svc = row.services[subIdx];
          const stationText =
            row.services.length > 1 ? `${svc.index}. ${svc.stationLabel}` : svc.stationLabel;
          doc.setFont('helvetica', 'normal');
          doc.setFontSize(7.8);
          doc.setTextColor(...COLOR_DARK);
          doc.text(
            ellipsizePdfText(doc, stationText, colWidths[3] - 2),
            colX[3] + 1.2,
            textY
          );

          drawBadge(
            colX[4] + 1.2,
            badgeTop,
            svc.callCode,
            svc.callBgColor,
            svc.callTextColor,
            svc.callNeedsBorder
          );

          if (svc.hasReturn) {
            drawBadge(
              colX[5] + 1.2,
              badgeTop,
              svc.returnCode,
              svc.returnBgColor,
              svc.returnTextColor,
              svc.returnNeedsBorder
            );
          } else {
            doc.setFont('helvetica', 'normal');
            doc.setFontSize(7.8);
            doc.setTextColor(...COLOR_MUTED);
            doc.text('-', colX[5] + 2, textY);
          }
        }

        if (subIdx < serviceCount - 1) {
          doc.setDrawColor(230, 237, 232);
          doc.setLineWidth(0.18);
          doc.line(colX[3], y + rowH, PAGE_W - MARGIN_X, y + rowH);
        } else {
          doc.setDrawColor(...COLOR_BORDER);
          doc.setLineWidth(0.3);
          doc.line(MARGIN_X, y + rowH, PAGE_W - MARGIN_X, y + rowH);
        }
        y += rowH;
      }
    });

    ensureSpace(16);
    y += 1.5;
    const totalH = 7.2;
    doc.setFillColor(...COLOR_HEAD_BG);
    doc.setDrawColor(...COLOR_BORDER);
    doc.setLineWidth(0.3);
    doc.roundedRect(MARGIN_X, y, CONTENT_W, totalH, 1.5, 1.5, 'FD');

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8);
    doc.setTextColor(...COLOR_PRIMARY);
    const extraSummary =
      tpp.extraHours > 0
        ? ` + ${tpp.extraHours}h pregresse = ${tppFormattedTotal(tpp)} / ${tpp.targetHours}h`
        : ` / ${tpp.targetHours}h`;
    const totalLeft = `Totale: ${tpp.countedShifts} guardie • ${data.totalShiftHoursFormatted}${extraSummary}`;
    const totalRight =
      data.secondaryTripsCount > 0
        ? `${data.stats.totalInterventions} int. 118 • ${data.secondaryTripsCount} sec.`
        : `${data.stats.totalInterventions} int. 118`;
    const rw = doc.getTextWidth(sanitizePdfText(totalRight));
    doc.text(
      ellipsizePdfText(doc, totalLeft, CONTENT_W - rw - 8),
      MARGIN_X + 3,
      y + 4.9
    );
    doc.text(sanitizePdfText(totalRight), PAGE_W - MARGIN_X - 3, y + 4.9, { align: 'right' });
    y += totalH + 4;

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(7.4);
    doc.setTextColor(...COLOR_MUTED);
    doc.text(
      sanitizePdfText(
        'Legenda codici: B = Bianco • V = Verde • G = Giallo • R = Rosso • N = Nero (esito)'
      ),
      MARGIN_X,
      y
    );
    y += 6;
  }

  const overview = data.tppEvaluationOverview;
  const evaluatedRows = data.shiftRows.filter(
    (r) => r.tppEvaluation && Object.keys(r.tppEvaluation.grades).length > 0
  );
  if (overview && evaluatedRows.length > 0) {
    ensureSpace(50);
    if (y > TOP_Y) y += 2;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10.2);
    doc.setTextColor(...COLOR_PRIMARY);
    doc.text(sanitizePdfText('Riepilogo Valutazioni TPP'), MARGIN_X, y);
    y += 1.6;
    doc.setDrawColor(...COLOR_BORDER);
    doc.setLineWidth(0.3);
    doc.line(MARGIN_X, y, PAGE_W - MARGIN_X, y);
    y += 4;

    doc.setFillColor(...COLOR_LIGHT_BG);
    doc.setDrawColor(...COLOR_BORDER);
    doc.setLineWidth(0.28);
    doc.roundedRect(MARGIN_X, y, CONTENT_W, 7.6, 1.8, 1.8, 'FD');
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8);
    doc.setTextColor(...COLOR_DARK);
    const avgText = overview.overallAverage !== null ? formatScoreIt(overview.overallAverage) : '—';
    const distParts: string[] = [];
    if (overview.countO > 0) distParts.push(`${overview.countO} O`);
    if (overview.countB > 0) distParts.push(`${overview.countB} B`);
    if (overview.countA > 0) distParts.push(`${overview.countA} A`);
    if (overview.countI > 0) distParts.push(`${overview.countI} I`);
    doc.text(
      sanitizePdfText(
        `${overview.evaluatedShifts} / ${overview.totalShifts} guardie valutate  •  Media: ${avgText}`
      ),
      MARGIN_X + 3,
      y + 5
    );
    if (distParts.length > 0) {
      doc.text(sanitizePdfText(distParts.join(' · ')), PAGE_W - MARGIN_X - 3, y + 5, {
        align: 'right',
      });
    }
    y += 10.2;

    const gap = 2.6;
    const boxW = (CONTENT_W - gap * 3) / 4;
    const boxH = 13;
    TPP_AREAS.forEach((area, idx) => {
      const bx = MARGIN_X + idx * (boxW + gap);
      doc.setFillColor(255, 255, 255);
      doc.setDrawColor(...COLOR_BORDER);
      doc.setLineWidth(0.28);
      doc.roundedRect(bx, y, boxW, boxH, 1.6, 1.6, 'FD');

      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.1);
      doc.setTextColor(...COLOR_MUTED);
      doc.text(ellipsizePdfText(doc, area.shortLabel, boxW - 4), bx + 2.2, y + 4.5);

      const areaAvg = overview.areaAverages[area.code];
      const valStr =
        areaAvg !== undefined
          ? `${tppGradeFromScore(areaAvg)} (${formatScoreIt(areaAvg)})`
          : '—';
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(10.5);
      doc.setTextColor(...COLOR_PRIMARY);
      doc.text(ellipsizePdfText(doc, valStr, boxW - 4), bx + 2.2, y + 10.2);
    });
    y += boxH + 4;

    const evalColW = [28, 32, 32, 32, 32, 22];
    const evalColX: number[] = [];
    let ex = MARGIN_X;
    for (const w of evalColW) {
      evalColX.push(ex);
      ex += w;
    }
    const evalHeaders = ['Data', 'Valut. sogg.', 'Manovre', 'Gestione', 'Coord.', 'Media'];
    const drawEvalHeader = () => {
      doc.setFillColor(...COLOR_HEAD_BG);
      doc.setDrawColor(...COLOR_BORDER);
      doc.setLineWidth(0.25);
      doc.rect(MARGIN_X, y, CONTENT_W, 6.2, 'FD');
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.4);
      doc.setTextColor(...COLOR_DARK);
      evalHeaders.forEach((h, i) => {
        doc.text(sanitizePdfText(h), evalColX[i] + 1.2, y + 4.2);
      });
      y += 6.2;
    };

    ensureSpace(16);
    drawEvalHeader();

    evaluatedRows.forEach((row, idx) => {
      const ev = row.tppEvaluation;
      if (!ev) return;
      const rowH = 6.2;
      if (y + rowH > BOTTOM_Y) {
        doc.addPage();
        y = TOP_Y;
        drawEvalHeader();
      }
      if (idx % 2 === 1) {
        doc.setFillColor(...COLOR_STRIPE_BG);
        doc.rect(MARGIN_X, y, CONTENT_W, rowH, 'F');
      }
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.5);
      doc.setTextColor(...COLOR_DARK);
      doc.text(ellipsizePdfText(doc, row.dateFormatted, evalColW[0] - 2), evalColX[0] + 1.2, y + 4.2);

      doc.setFont('helvetica', 'normal');
      doc.setFontSize(7.5);
      TPP_AREAS.forEach((area, aIdx) => {
        const tuple = tppAreaTupleLabel(ev, area.code);
        doc.text(
          ellipsizePdfText(doc, tuple, evalColW[aIdx + 1] - 2),
          evalColX[aIdx + 1] + 1.2,
          y + 4.2
        );
      });

      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.5);
      doc.text(
        ellipsizePdfText(doc, row.tppEvaluationSummary, evalColW[5] - 2),
        evalColX[5] + 1.2,
        y + 4.2
      );

      doc.setDrawColor(...COLOR_BORDER);
      doc.setLineWidth(0.2);
      doc.line(MARGIN_X, y + rowH, PAGE_W - MARGIN_X, y + rowH);
      y += rowH;
    });

    ensureSpace(10);
    y += 3.5;
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(7.1);
    doc.setTextColor(...COLOR_MUTED);
    doc.text(
      sanitizePdfText(
        'Legenda voti: I = Insufficiente • A = Accettabile • B = Buono • O = Ottimo (ordine: Comp. / Auton. / Punt. / Relaz.)'
      ),
      MARGIN_X,
      y
    );
  }

  const totalPages = doc.getNumberOfPages();
  for (let p = 1; p <= totalPages; p++) {
    doc.setPage(p);
    doc.setDrawColor(...COLOR_BORDER);
    doc.setLineWidth(0.28);
    doc.line(MARGIN_X, 284, PAGE_W - MARGIN_X, 284);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(7.8);
    doc.setTextColor(...COLOR_MUTED);
    doc.text(
      sanitizePdfText(
        `Report personale offline — dati anonimi (GDPR) • Generato il ${formatDateIt(data.generatedDateIso)}`
      ),
      MARGIN_X,
      289.5
    );
    doc.text(sanitizePdfText(`Pagina ${p} / ${totalPages}`), PAGE_W - MARGIN_X, 289.5, {
      align: 'right',
    });
  }
}

export function renderReportPdfBlob(data: ReportExportData): Blob {
  const doc = new jsPDF({ orientation: 'p', unit: 'mm', format: 'a4' });
  if (data.scope.type === 'training') {
    renderTrainingPdf(doc, data);
    return doc.output('blob');
  }
  let y = TOP_Y;

  const ensureSpace = (neededMm: number) => {
    if (y + neededMm > BOTTOM_Y) {
      doc.addPage();
      y = TOP_Y;
    }
  };

  const drawSectionTitle = (title: string) => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(11);
    const lines = doc.splitTextToSize(sanitizePdfText(title), CONTENT_W) as string[];
    const titleH = lines.length * 4.8 + 8;
    ensureSpace(Math.max(22, titleH));
    doc.setTextColor(27, 110, 58);
    for (const line of lines) {
      doc.text(line, MARGIN_X, y);
      y += 4.8;
    }
    y -= 2.8;
    doc.setDrawColor(215, 225, 219);
    doc.setLineWidth(0.3);
    doc.line(MARGIN_X, y, MARGIN_X + CONTENT_W, y);
    y += 5.5;
  };

  const drawWrapped = (
    text: string,
    fontSize: number = 9.5,
    color: [number, number, number] = [30, 36, 33],
    style: 'normal' | 'bold' = 'normal'
  ) => {
    doc.setFont('helvetica', style);
    doc.setFontSize(fontSize);
    doc.setTextColor(color[0], color[1], color[2]);
    const lines = doc.splitTextToSize(sanitizePdfText(text), CONTENT_W) as string[];
    const lineH = fontSize * 0.44;
    for (const line of lines) {
      ensureSpace(lineH + 1);
      doc.text(line, MARGIN_X, y);
      y += lineH;
    }
    y += 1.2;
  };

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(16);
  doc.setTextColor(22, 29, 25);
  const heroLines = doc.splitTextToSize(sanitizePdfText(data.heroTitle), CONTENT_W) as string[];
  for (const line of heroLines) {
    ensureSpace(7.5);
    doc.text(line, MARGIN_X, y);
    y += 6.5;
  }

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9.5);
  doc.setTextColor(90, 102, 95);
  const metaParts: string[] = [];
  if (data.volunteerName) metaParts.push(data.volunteerName);
  metaParts.push(squadLabel(data.squadNumber));
  metaParts.push(data.role.label);
  metaParts.push(`Generato il ${formatDateIt(data.generatedDateIso)}`);
  const metaLines = doc.splitTextToSize(
    sanitizePdfText(metaParts.join('  •  ')),
    CONTENT_W
  ) as string[];
  for (const line of metaLines) {
    ensureSpace(4.5);
    doc.text(line, MARGIN_X, y);
    y += 4.3;
  }
  y += 4;

  const single = data.singleShift;
  if (single !== null) {
    drawSectionTitle('Dettaglio Guardia');
    drawWrapped(`${single.dateFormatted} — ${single.kindLabel} (${single.statusLabel})`);
    drawWrapped(`Orario: ${single.startTime} – ${single.endTime}  •  Durata: ${single.durationFormatted}`);
    if (single.isAssistenza && single.eventName) {
      drawWrapped(`Evento: ${single.eventName}`);
    }
    if (single.stations.length > 0) {
      drawWrapped(`Postazioni: ${single.stations.join(' | ')}`);
    }
    if (single.notes) {
      drawWrapped(`Note: ${single.notes}`, 9, [75, 85, 80]);
    }

    if (single.secondaryTripsCount > 0) {
      drawWrapped(`Trasporti secondari registrati: ${single.secondaryTripsCount}`);
    }

    drawSectionTitle(`Interventi 118 (${single.interventions.length})`);
    if (single.interventions.length === 0) {
      drawWrapped('Nessun intervento 118 registrato in questo turno.', 9, [95, 105, 100]);
    } else {
      for (const iv of single.interventions) {
        ensureSpace(16);
        const retPart = iv.hasReturn ? ` -> ${iv.returnCode}` : '';
        drawWrapped(`#${iv.index}  [${iv.callCode}${retPart}]`, 9.5, [22, 29, 25], 'bold');
        if (iv.presumedClass) drawWrapped(`Classe presunta: ${iv.presumedClass}`, 8.8);
        if (iv.foundPathology) drawWrapped(`Patologia riscontrata: ${iv.foundPathology}`, 8.8);
        if (iv.dynamics) drawWrapped(`Dinamica: ${iv.dynamics}`, 8.8);
        if (iv.procedures) drawWrapped(`Prestazioni: ${iv.procedures}`, 8.8);
        if (iv.equipment) drawWrapped(`Presidi: ${iv.equipment}`, 8.8);
        if (iv.notes) drawWrapped(`Note: ${iv.notes}`, 8.5, [90, 100, 95]);
        y += 2;
      }
    }
  } else {
    drawSectionTitle(`Riepilogo Operativo — ${data.periodLabel}`);
    const st = data.stats;
    drawWrapped(
      `Guardie attive: ${st.totalActiveShifts} (${st.baseCount} Base MSB, ${st.avanzataCount} Avanzata MSA, ${st.secondariCount} Secondari)`
    );
    drawWrapped(
      `Ore totali di servizio: ${data.totalShiftHoursFormatted}` +
        (data.assistenzaCount > 0
          ? `  •  Assistenze eventi: ${data.assistenzaCount} (${data.totalAssistenzaHoursFormatted})`
          : '')
    );
    drawWrapped(
      `Interventi 118: ${st.totalInterventions}  •  Media: ${st.avgInterventionsPerShift
        .toFixed(1)
        .replace('.', ',')} / guardia` +
        (data.secondaryTripsCount > 0
          ? `  •  Trasporti secondari: ${data.secondaryTripsCount}`
          : '')
    );
    drawWrapped(
      `Chiamate: Rosso ${st.callRosso}, Giallo ${st.callGiallo}, Verde ${st.callVerde}, Bianco ${st.callBianco}`
    );
    const hasRet =
      st.returnNero + st.returnRosso + st.returnGiallo + st.returnVerde + st.returnBianco > 0;
    if (hasRet) {
      drawWrapped(
        `Rientri: Nero ${st.returnNero}, Rosso ${st.returnRosso}, Giallo ${st.returnGiallo}, Verde ${st.returnVerde}, Bianco ${st.returnBianco}`
      );
    }

    if (data.role.code === 'TPP') {
      drawSectionTitle('Tirocinio Pratico Protetto (100h)');
      const rem = tppRemainingMinutes(data.tppProgress);
      const over = tppOverTargetMinutes(data.tppProgress);
      drawWrapped(
        `Avanzamento: ${tppFormattedTotal(data.tppProgress)} / ${data.tppProgress.targetHours}h` +
          (over > 0
            ? ` (Minimo 100h superato +${formatDurationMinutes(over)})`
            : rem === 0
              ? ' (Minimo 100h raggiunto)'
              : ` — mancano ${formatDurationMinutes(rem)}`)
      );
    }

    if (st.procedureUsage.length > 0 || st.baseEquipmentUsage.length > 0 || st.advancedEquipmentUsage.length > 0) {
      drawSectionTitle('Presidi e Prestazioni Principali');
      if (st.baseEquipmentUsage.length > 0) {
        drawWrapped(
          `Presidi Base: ${st.baseEquipmentUsage
            .slice(0, 8)
            .map((u) => `${u.label} (${u.count})`)
            .join(', ')}`,
          8.8
        );
      }
      if (st.advancedEquipmentUsage.length > 0) {
        drawWrapped(
          `Presidi Avanzata: ${st.advancedEquipmentUsage
            .slice(0, 8)
            .map((u) => `${u.label} (${u.count})`)
            .join(', ')}`,
          8.8
        );
      }
      if (st.procedureUsage.length > 0) {
        drawWrapped(
          `Top prestazioni: ${st.procedureUsage
            .slice(0, 8)
            .map((u) => `${u.label} (${u.count})`)
            .join(', ')}`,
          8.8
        );
      }
    }

    drawSectionTitle(`Elenco Cronologico Turni (${data.shiftRows.length})`);
    if (data.shiftRows.length === 0) {
      drawWrapped('Nessun turno registrato nel periodo selezionato.', 9, [95, 105, 100]);
    } else {
      for (const row of data.shiftRows) {
        const line = sanitizePdfText(
          `${row.dateFormatted}  |  ${row.startTime}-${row.endTime} (${row.durationFormatted})  |  ${row.kindLabel}  |  ${row.statusLabel}  |  ${row.stationsLabel}  |  ${row.summaryLabel}`
        );
        doc.setFont('helvetica', 'normal');
        doc.setFontSize(8.5);
        doc.setTextColor(30, 36, 33);
        const lines = doc.splitTextToSize(line, CONTENT_W) as string[];
        const lineH = 8.5 * 0.44;
        if (lines.length <= 4) {
          ensureSpace(lines.length * lineH + 1.5);
        }
        for (const l of lines) {
          ensureSpace(lineH + 1);
          doc.text(l, MARGIN_X, y);
          y += lineH;
        }
        y += 1.2;
      }
    }
  }

  const totalPages = doc.getNumberOfPages();
  for (let p = 1; p <= totalPages; p++) {
    doc.setPage(p);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8);
    doc.setTextColor(130, 140, 134);
    doc.text(sanitizePdfText(`Pagina ${p} / ${totalPages}`), PAGE_W - MARGIN_X, 290, {
      align: 'right',
    });
  }

  return doc.output('blob');
}
