const AVATAR_SIZE_PX = 320;
const JPEG_QUALITY = 0.85;

function loadImageElement(file: File | Blob): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve(img);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('Impossibile leggere immagine'));
    };
    img.src = url;
  });
}

export async function processProfilePhotoFile(file: File | Blob): Promise<string> {
  const img = await loadImageElement(file);
  const w = img.naturalWidth || img.width;
  const h = img.naturalHeight || img.height;
  if (w <= 0 || h <= 0) {
    throw new Error('Dimensioni immagine non valide');
  }

  const side = Math.min(w, h);
  const sx = Math.floor((w - side) / 2);
  const sy = Math.floor((h - side) / 2);

  const canvas = document.createElement('canvas');
  try {
    canvas.width = AVATAR_SIZE_PX;
    canvas.height = AVATAR_SIZE_PX;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      throw new Error('Canvas non disponibile');
    }

    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, AVATAR_SIZE_PX, AVATAR_SIZE_PX);
    ctx.drawImage(img, sx, sy, side, side, 0, 0, AVATAR_SIZE_PX, AVATAR_SIZE_PX);

    return canvas.toDataURL('image/jpeg', JPEG_QUALITY);
  } finally {
    canvas.width = 0;
    canvas.height = 0;
  }
}
