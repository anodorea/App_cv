import {
  TPP_AREAS,
  TPP_CRITERIA,
  tppGradeKey,
  type TppEvaluation,
  type TppGradeCode,
} from './tppEvaluation.ts';

export interface TppGridRect {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

export const DEFAULT_TPP_GRID_RECT: TppGridRect = {
  left: 0.24,
  top: 0.57,
  right: 0.92,
  bottom: 0.71,
};

export interface TppSheetScanResult {
  gridRect: TppGridRect;
  autoDetectedGrid: boolean;
  evaluation: TppEvaluation;
  lowConfidenceKeys: Set<string>;
}

export interface LoadedTppSheetImage {
  imageData: ImageData;
  width: number;
  height: number;
  dataUrl: string;
}

const MAX_SCAN_DIMENSION = 1400;
const MAX_STORED_DIMENSION = 1200;
const GLYPH_BASELINES: ReadonlyArray<number> = [0.03, 0.055, 0.065, 0.055];
const GRADES_ORDER: ReadonlyArray<TppGradeCode> = ['I', 'A', 'B', 'O'];

function clamp(v: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, v));
}

export function normalizeGridRect(rect: TppGridRect): TppGridRect {
  const left = clamp(rect.left, 0.02, 0.9);
  const top = clamp(rect.top, 0.02, 0.9);
  const right = clamp(rect.right, left + 0.08, 0.98);
  const bottom = clamp(rect.bottom, top + 0.06, 0.98);
  return { left, top, right, bottom };
}

function loadHtmlImage(file: File | Blob): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve(img);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('Impossibile caricare immagine'));
    };
    img.src = url;
  });
}

export async function loadTppSheetImage(file: File | Blob): Promise<LoadedTppSheetImage> {
  const img = await loadHtmlImage(file);
  const naturalW = img.naturalWidth || img.width;
  const naturalH = img.naturalHeight || img.height;
  if (naturalW <= 0 || naturalH <= 0) {
    throw new Error('Dimensioni immagine non valide');
  }

  const scanScale = Math.min(1, MAX_SCAN_DIMENSION / Math.max(naturalW, naturalH));
  const width = Math.max(1, Math.round(naturalW * scanScale));
  const height = Math.max(1, Math.round(naturalH * scanScale));

  const scanCanvas = document.createElement('canvas');
  const storeCanvas = document.createElement('canvas');
  try {
    scanCanvas.width = width;
    scanCanvas.height = height;
    const scanCtx = scanCanvas.getContext('2d', { willReadFrequently: true });
    if (!scanCtx) throw new Error('Canvas non disponibile');
    scanCtx.fillStyle = '#FFFFFF';
    scanCtx.fillRect(0, 0, width, height);
    scanCtx.drawImage(img, 0, 0, width, height);
    const imageData = scanCtx.getImageData(0, 0, width, height);

    const storeScale = Math.min(1, MAX_STORED_DIMENSION / Math.max(naturalW, naturalH));
    const storeW = Math.max(1, Math.round(naturalW * storeScale));
    const storeH = Math.max(1, Math.round(naturalH * storeScale));
    storeCanvas.width = storeW;
    storeCanvas.height = storeH;
    const storeCtx = storeCanvas.getContext('2d');
    if (!storeCtx) throw new Error('Canvas non disponibile');
    storeCtx.fillStyle = '#FFFFFF';
    storeCtx.fillRect(0, 0, storeW, storeH);
    storeCtx.drawImage(img, 0, 0, storeW, storeH);
    const dataUrl = storeCanvas.toDataURL('image/jpeg', 0.78);

    return { imageData, width, height, dataUrl };
  } finally {
    scanCanvas.width = 0;
    scanCanvas.height = 0;
    storeCanvas.width = 0;
    storeCanvas.height = 0;
  }
}

function lumaAt(data: Uint8ClampedArray, width: number, x: number, y: number): number {
  const idx = (y * width + x) * 4;
  return (data[idx] * 299 + data[idx + 1] * 587 + data[idx + 2] * 114) / 1000;
}

function detectGridByProjection(imageData: ImageData): TppGridRect | null {
  const { width: w, height: h, data } = imageData;
  if (w < 120 || h < 120) return null;

  const yStart = Math.floor(h * 0.35);
  const yEnd = Math.floor(h * 0.88);
  const xStart = Math.floor(w * 0.04);
  const xEnd = Math.floor(w * 0.96);
  const scanW = xEnd - xStart;
  if (scanW <= 40 || yEnd <= yStart + 40) return null;

  const rowDensity = new Float32Array(yEnd - yStart);
  const colStep = Math.max(2, Math.floor(scanW / 240));
  for (let y = yStart; y < yEnd; y++) {
    let dark = 0;
    let total = 0;
    for (let x = xStart; x < xEnd; x += colStep) {
      if (lumaAt(data, w, x, y) < 130) dark++;
      total++;
    }
    rowDensity[y - yStart] = dark / Math.max(1, total);
  }

  const strongRows: number[] = [];
  for (let i = 0; i < rowDensity.length; i++) {
    if (rowDensity[i] >= 0.48) strongRows.push(yStart + i);
  }
  if (strongRows.length < 4) return null;

  const mergedRows: number[] = [];
  const gap = Math.max(3, Math.floor(h / 180));
  let cStart = strongRows[0];
  let cEnd = strongRows[0];
  for (let i = 1; i < strongRows.length; i++) {
    if (strongRows[i] - cEnd <= gap) {
      cEnd = strongRows[i];
    } else {
      mergedRows.push(Math.round((cStart + cEnd) / 2));
      cStart = strongRows[i];
      cEnd = strongRows[i];
    }
  }
  mergedRows.push(Math.round((cStart + cEnd) / 2));
  if (mergedRows.length < 5) return null;

  const gridLines = mergedRows.slice(-5);
  const topY = gridLines[0];
  const bottomY = gridLines[4];
  const spanH = bottomY - topY;
  if (spanH < h * 0.05 || spanH > h * 0.42) return null;

  const colDensity = new Float32Array(scanW);
  const rowStep = Math.max(2, Math.floor(spanH / 80));
  for (let x = xStart; x < xEnd; x++) {
    let dark = 0;
    let total = 0;
    for (let y = topY; y <= bottomY; y += rowStep) {
      if (lumaAt(data, w, x, y) < 130) dark++;
      total++;
    }
    colDensity[x - xStart] = dark / Math.max(1, total);
  }

  let tableLeft = -1;
  let tableRight = -1;
  for (let i = 0; i < colDensity.length; i++) {
    if (colDensity[i] >= 0.45) {
      if (tableLeft === -1) tableLeft = xStart + i;
      tableRight = xStart + i;
    }
  }
  if (tableLeft === -1 || tableRight - tableLeft < w * 0.45) return null;

  const dataLeft = tableLeft + (tableRight - tableLeft) * 0.225;
  return normalizeGridRect({
    left: dataLeft / w,
    top: topY / h,
    right: tableRight / w,
    bottom: bottomY / h,
  });
}

export function analyzeGridOmr(
  imageData: ImageData,
  gridRect: TppGridRect
): { evaluation: TppEvaluation; lowConfidenceKeys: Set<string> } {
  const norm = normalizeGridRect(gridRect);
  const { width: w, height: h, data } = imageData;
  const gLeft = norm.left * w;
  const gTop = norm.top * h;
  const gWidth = (norm.right - norm.left) * w;
  const gHeight = (norm.bottom - norm.top) * h;
  const rowH = gHeight / 4;
  const subColW = gWidth / 16;

  const grades: Record<string, TppGradeCode> = {};
  const lowConfidenceKeys = new Set<string>();

  for (let r = 0; r < 4; r++) {
    const y0Full = gTop + r * rowH;
    for (let c = 0; c < 4; c++) {
      const lumas: number[] = [];
      for (let g = 0; g < 4; g++) {
        const subIdx = c * 4 + g;
        const sx0 = gLeft + subIdx * subColW;
        const ix0 = clamp(Math.floor(sx0 + subColW * 0.13), 0, w - 1);
        const ix1 = clamp(Math.floor(sx0 + subColW * 0.87), ix0 + 1, w);
        const iy0 = clamp(Math.floor(y0Full + rowH * 0.13), 0, h - 1);
        const iy1 = clamp(Math.floor(y0Full + rowH * 0.87), iy0 + 1, h);
        const stepX = Math.max(1, Math.floor((ix1 - ix0) / 8));
        const stepY = Math.max(1, Math.floor((iy1 - iy0) / 8));
        for (let y = iy0; y < iy1; y += stepY) {
          for (let x = ix0; x < ix1; x += stepX) {
            lumas.push(lumaAt(data, w, x, y));
          }
        }
      }

      let bgLuma = 220;
      if (lumas.length > 0) {
        lumas.sort((a, b) => a - b);
        const pIdx = clamp(Math.floor(lumas.length * 0.8), 0, lumas.length - 1);
        bgLuma = clamp(lumas[pIdx], 110, 245);
      }
      const darkThresh = bgLuma - Math.max(28, bgLuma * 0.22);

      const scores = [0, 0, 0, 0];
      for (let g = 0; g < 4; g++) {
        const subIdx = c * 4 + g;
        const sx0 = gLeft + subIdx * subColW;
        const ix0 = clamp(Math.floor(sx0 + subColW * 0.13), 0, w - 1);
        const ix1 = clamp(Math.floor(sx0 + subColW * 0.87), ix0 + 1, w);
        const iy0 = clamp(Math.floor(y0Full + rowH * 0.13), 0, h - 1);
        const iy1 = clamp(Math.floor(y0Full + rowH * 0.87), iy0 + 1, h);

        const innerX0 = ix0 + (ix1 - ix0) * 0.32;
        const innerX1 = ix0 + (ix1 - ix0) * 0.68;
        const innerY0 = iy0 + (iy1 - iy0) * 0.26;
        const innerY1 = iy0 + (iy1 - iy0) * 0.74;

        let total = 0;
        let dark = 0;
        let ringTotal = 0;
        let ringDark = 0;
        let chroma = 0;

        for (let y = iy0; y < iy1; y++) {
          const inInnerY = y >= innerY0 && y <= innerY1;
          for (let x = ix0; x < ix1; x++) {
            const idx = (y * w + x) * 4;
            const cr = data[idx];
            const cg = data[idx + 1];
            const cb = data[idx + 2];
            const luma = 0.299 * cr + 0.587 * cg + 0.114 * cb;
            const maxC = Math.max(cr, cg, cb);
            const minC = Math.min(cr, cg, cb);
            const isDark = luma < darkThresh;
            const isChroma = maxC - minC > 26 && luma < bgLuma - 18;

            total++;
            if (isDark) dark++;
            if (isChroma) chroma++;

            const inInner = inInnerY && x >= innerX0 && x <= innerX1;
            if (!inInner) {
              ringTotal++;
              if (isDark) ringDark++;
            }
          }
        }

        const chromaScore = chroma / Math.max(1, total);
        const ringDarkScore = ringDark / Math.max(1, ringTotal);
        const totalDarkScore = dark / Math.max(1, total) - GLYPH_BASELINES[g];
        scores[g] = chromaScore * 4.0 + ringDarkScore * 1.9 + Math.max(0, totalDarkScore) * 1.0;
      }

      let bestIdx = 0;
      let bestScore = scores[0];
      let secondScore = 0;
      for (let g = 1; g < 4; g++) {
        const s = scores[g];
        if (s > bestScore) {
          secondScore = bestScore;
          bestScore = s;
          bestIdx = g;
        } else if (s > secondScore) {
          secondScore = s;
        }
      }

      const key = tppGradeKey(TPP_AREAS[r].code, TPP_CRITERIA[c].code);
      const margin = bestScore - secondScore;
      const ratio = bestScore / Math.max(secondScore, 0.015);

      if (bestScore >= 0.045 && (margin >= 0.024 || ratio >= 1.65)) {
        grades[key] = GRADES_ORDER[bestIdx];
      } else if (bestScore >= 0.025 && margin >= 0.012) {
        grades[key] = GRADES_ORDER[bestIdx];
        lowConfidenceKeys.add(key);
      } else {
        lowConfidenceKeys.add(key);
      }
    }
  }

  return {
    evaluation: { grades, notes: '' },
    lowConfidenceKeys,
  };
}

export function scanImageData(imageData: ImageData): TppSheetScanResult {
  const detected = detectGridByProjection(imageData);
  const gridRect = detected ?? DEFAULT_TPP_GRID_RECT;
  const { evaluation, lowConfidenceKeys } = analyzeGridOmr(imageData, gridRect);
  return {
    gridRect,
    autoDetectedGrid: detected !== null,
    evaluation,
    lowConfidenceKeys,
  };
}

export function reanalyzeImageDataWithGrid(
  imageData: ImageData,
  customGridRect: TppGridRect
): TppSheetScanResult {
  const norm = normalizeGridRect(customGridRect);
  const { evaluation, lowConfidenceKeys } = analyzeGridOmr(imageData, norm);
  return {
    gridRect: norm,
    autoDetectedGrid: false,
    evaluation,
    lowConfidenceKeys,
  };
}
