function rgbToHsv(r: number, g: number, b: number): [number, number, number] {
  const rf = r / 255;
  const gf = g / 255;
  const bf = b / 255;
  const max = Math.max(rf, gf, bf);
  const min = Math.min(rf, gf, bf);
  const d = max - min;
  let h = 0;
  if (d !== 0) {
    if (max === rf) h = ((gf - bf) / d + (gf < bf ? 6 : 0)) * 60;
    else if (max === gf) h = ((bf - rf) / d + 2) * 60;
    else h = ((rf - gf) / d + 4) * 60;
  }
  const s = max === 0 ? 0 : d / max;
  const v = max;
  return [h, s, v];
}

function rgbDistSq(r1: number, g1: number, b1: number, r2: number, g2: number, b2: number): number {
  const dr = r1 - r2;
  const dg = g1 - g2;
  const db = b1 - b2;
  return dr * dr + dg * dg + db * db;
}

function toHex2(n: number): string {
  const clamped = Math.min(255, Math.max(0, Math.round(n)));
  return clamped.toString(16).padStart(2, '0').toUpperCase();
}

export function getContrastTextColor(hexColor: string): '#FFFFFF' | '#1A1400' {
  const clean = hexColor.trim().replace('#', '');
  if (!/^[0-9a-fA-F]{6}$/.test(clean)) return '#FFFFFF';
  const r = parseInt(clean.slice(0, 2), 16) / 255;
  const g = parseInt(clean.slice(2, 4), 16) / 255;
  const b = parseInt(clean.slice(4, 6), 16) / 255;
  const toLin = (c: number) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  const luminance = 0.2126 * toLin(r) + 0.7152 * toLin(g) + 0.0722 * toLin(b);
  return luminance > 0.42 ? '#1A1400' : '#FFFFFF';
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Impossibile leggere immagine.'));
    img.src = src;
  });
}

function extractDominantColorFromImage(
  source: HTMLImageElement | HTMLCanvasElement
): string | null {
  const srcW =
    source instanceof HTMLImageElement ? source.naturalWidth || source.width : source.width;
  const srcH =
    source instanceof HTMLImageElement ? source.naturalHeight || source.height : source.height;
  const scale = Math.min(1, 160 / Math.max(srcW, srcH, 1));
  const w = Math.max(1, Math.round(srcW * scale));
  const h = Math.max(1, Math.round(srcH * scale));
  if (w < 8 || h < 8) return null;

  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  try {
    const ctx = canvas.getContext('2d');
    if (!ctx) return null;
    ctx.drawImage(source, 0, 0, w, h);
    const { data } = ctx.getImageData(0, 0, w, h);

    const borderCounts = new Map<number, number>();
    const borderR = new Map<number, number>();
    const borderG = new Map<number, number>();
    const borderB = new Map<number, number>();
    const marginX = Math.max(1, Math.floor(w * 0.08));
    const marginY = Math.max(1, Math.floor(h * 0.08));

    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const isBorder = x < marginX || x >= w - marginX || y < marginY || y >= h - marginY;
        if (!isBorder) continue;
        const idx = (y * w + x) * 4;
        if (data[idx + 3] < 128) continue;
        const r = data[idx];
        const g = data[idx + 1];
        const b = data[idx + 2];
        const key = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
        borderCounts.set(key, (borderCounts.get(key) ?? 0) + 1);
        borderR.set(key, (borderR.get(key) ?? 0) + r);
        borderG.set(key, (borderG.get(key) ?? 0) + g);
        borderB.set(key, (borderB.get(key) ?? 0) + b);
      }
    }

    const bgCenters = Array.from(borderCounts.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 2)
      .map(([key, cnt]) => [
        Math.floor((borderR.get(key) ?? 0) / cnt),
        Math.floor((borderG.get(key) ?? 0) / cnt),
        Math.floor((borderB.get(key) ?? 0) / cnt),
      ] as const);

    const xStart = Math.floor(w * 0.2);
    const xEnd = Math.max(xStart + 1, Math.floor(w * 0.8));
    const yStart = Math.floor(h * 0.2);
    const yEnd = Math.max(yStart + 1, Math.floor(h * 0.8));
    const cxStart = Math.floor(w * 0.3);
    const cxEnd = Math.floor(w * 0.7);
    const cyStart = Math.floor(h * 0.3);
    const cyEnd = Math.floor(h * 0.7);

    const chromaWeights = new Map<number, number>();
    const chromaR = new Map<number, number>();
    const chromaG = new Map<number, number>();
    const chromaB = new Map<number, number>();
    let totalChromaWeight = 0;

    const neutralWeights = new Map<number, number>();
    const neutralR = new Map<number, number>();
    const neutralG = new Map<number, number>();
    const neutralB = new Map<number, number>();

    for (let y = yStart; y < yEnd; y++) {
      for (let x = xStart; x < xEnd; x++) {
        const idx = (y * w + x) * 4;
        if (data[idx + 3] < 128) continue;
        const r = data[idx];
        const g = data[idx + 1];
        const b = data[idx + 2];

        if (bgCenters.some(([br, bg, bb]) => rgbDistSq(r, g, b, br, bg, bb) <= 2025)) {
          continue;
        }

        const isInner = x >= cxStart && x <= cxEnd && y >= cyStart && y <= cyEnd;
        const centerWeight = isInner ? 1.4 : 0.7;
        const [hue, sat, valLum] = rgbToHsv(r, g, b);

        if (sat >= 0.18 && valLum >= 0.12 && valLum <= 0.96) {
          const hueBin = Math.min(23, Math.max(0, Math.floor(hue / 15)));
          const satBin = sat >= 0.45 ? 1 : 0;
          const valBin = valLum >= 0.5 ? 1 : 0;
          const key = (hueBin << 2) | (satBin << 1) | valBin;
          const weight =
            (0.5 + sat * sat * 3.0) * (1 - Math.abs(valLum - 0.55) * 0.4) * centerWeight;
          chromaWeights.set(key, (chromaWeights.get(key) ?? 0) + weight);
          chromaR.set(key, (chromaR.get(key) ?? 0) + r * weight);
          chromaG.set(key, (chromaG.get(key) ?? 0) + g * weight);
          chromaB.set(key, (chromaB.get(key) ?? 0) + b * weight);
          totalChromaWeight += weight;
        } else if (valLum >= 0.08 && valLum <= 0.92) {
          const key = ((r >> 5) << 6) | ((g >> 5) << 3) | (b >> 5);
          neutralWeights.set(key, (neutralWeights.get(key) ?? 0) + centerWeight);
          neutralR.set(key, (neutralR.get(key) ?? 0) + r * centerWeight);
          neutralG.set(key, (neutralG.get(key) ?? 0) + g * centerWeight);
          neutralB.set(key, (neutralB.get(key) ?? 0) + b * centerWeight);
        }
      }
    }

    if (chromaWeights.size > 0 && totalChromaWeight >= 4) {
      let bestKey = -1;
      let bestW = -1;
      for (const [k, wSum] of chromaWeights.entries()) {
        if (wSum > bestW) {
          bestW = wSum;
          bestKey = k;
        }
      }
      if (bestKey >= 0 && bestW > 0) {
        const avgR = (chromaR.get(bestKey) ?? 0) / bestW;
        const avgG = (chromaG.get(bestKey) ?? 0) / bestW;
        const avgB = (chromaB.get(bestKey) ?? 0) / bestW;
        return `#${toHex2(avgR)}${toHex2(avgG)}${toHex2(avgB)}`;
      }
    }

    if (neutralWeights.size > 0) {
      let bestKey = -1;
      let bestW = -1;
      for (const [k, wSum] of neutralWeights.entries()) {
        if (wSum > bestW) {
          bestW = wSum;
          bestKey = k;
        }
      }
      if (bestKey >= 0 && bestW > 0) {
        const avgR = (neutralR.get(bestKey) ?? 0) / bestW;
        const avgG = (neutralG.get(bestKey) ?? 0) / bestW;
        const avgB = (neutralB.get(bestKey) ?? 0) / bestW;
        return `#${toHex2(avgR)}${toHex2(avgG)}${toHex2(avgB)}`;
      }
    }

    return null;
  } finally {
    canvas.width = 0;
    canvas.height = 0;
  }
}

export async function processWalletPhotoFile(
  file: File,
  maxDimension: number = 900,
  quality: number = 0.82
): Promise<{ dataUrl: string; accentColorHex: string | null }> {
  const objectUrl = URL.createObjectURL(file);
  const canvas = document.createElement('canvas');
  try {
    const img = await loadImage(objectUrl);
    const srcW = img.naturalWidth || img.width;
    const srcH = img.naturalHeight || img.height;
    if (srcW <= 0 || srcH <= 0) {
      throw new Error('Dimensioni immagine non valide.');
    }
    const scale = Math.min(1, maxDimension / Math.max(srcW, srcH));
    const w = Math.max(1, Math.round(srcW * scale));
    const h = Math.max(1, Math.round(srcH * scale));
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas non disponibile.');
    // Fill white background so transparent PNGs do not render black in JPEG
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(img, 0, 0, w, h);
    const dataUrl = canvas.toDataURL('image/jpeg', quality);
    let accentColorHex: string | null = null;
    try {
      accentColorHex = extractDominantColorFromImage(canvas);
    } catch {
      accentColorHex = null;
    }
    return { dataUrl, accentColorHex };
  } finally {
    canvas.width = 0;
    canvas.height = 0;
    URL.revokeObjectURL(objectUrl);
  }
}

export async function resizeImageFileToDataUrl(
  file: File,
  maxDimension: number = 900,
  quality: number = 0.82
): Promise<string> {
  const res = await processWalletPhotoFile(file, maxDimension, quality);
  return res.dataUrl;
}

export async function extractDominantColorHexFromDataUrl(
  dataUrl: string
): Promise<string | null> {
  try {
    const img = await loadImage(dataUrl);
    return extractDominantColorFromImage(img);
  } catch {
    return null;
  }
}
