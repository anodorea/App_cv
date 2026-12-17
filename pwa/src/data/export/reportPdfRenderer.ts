import { jsPDF } from 'jspdf';
import { formatDateIt } from '../schedule/dateUtils.ts';
import { formatDurationMinutes } from '../schedule/nextShiftResolver.ts';
import { squadLabel } from '../schedule/shiftScheduleEngine.ts';
import { tppFormattedTotal, tppRemainingMinutes } from '../stats/statsEngine.ts';
import type { ReportExportData } from './reportExportModels.ts';

const PAGE_W = 210; // mm A4
const MARGIN_X = 16;
const CONTENT_W = PAGE_W - MARGIN_X * 2;
const TOP_Y = 18;
const BOTTOM_Y = 280;

const WIN_ANSI_EXTRAS = new Set<number>([
  0x0152, 0x0153, 0x0160, 0x0161, 0x0178, 0x017d, 0x017e, 0x0192, 0x02c6, 0x02dc,
  0x2013, 0x2014, 0x2018, 0x2019, 0x201a, 0x201c, 0x201d, 0x201e, 0x2020, 0x2021,
  0x2022, 0x2026, 0x2030, 0x2039, 0x203a, 0x20ac, 0x2122,
]);

/**
 * jsPDF built-in Helvetica uses single-byte WinAnsiEncoding.
 * A single non-WinAnsi character switches the entire PDF string to UCS-2 and corrupts glyphs.
 */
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

export function renderReportPdfBlob(data: ReportExportData): Blob {
  const doc = new jsPDF({ orientation: 'p', unit: 'mm', format: 'a4' });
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

  // Header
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

    if (data.role.code === 'TPP' || data.tppProgress.extraHours > 0) {
      drawSectionTitle('Tirocinio Pratico Protetto (100h)');
      const rem = tppRemainingMinutes(data.tppProgress);
      drawWrapped(
        `Avanzamento: ${tppFormattedTotal(data.tppProgress)} / ${data.tppProgress.targetHours}h` +
          (rem === 0
            ? ' (Obiettivo completato!)'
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

  // Page footer numbers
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
