export function triggerBlobDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.rel = 'noopener';
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

function isAbortError(err: unknown): boolean {
  if (!err || typeof err !== 'object') return false;
  return 'name' in err && (err as { name?: unknown }).name === 'AbortError';
}

export async function shareOrDownloadBlob(params: {
  blob: Blob;
  filename: string;
  mimeType: string;
  title: string;
}): Promise<'shared' | 'downloaded' | 'cancelled'> {
  if (typeof navigator !== 'undefined' && typeof navigator.share === 'function') {
    try {
      const file = new File([params.blob], params.filename, { type: params.mimeType });
      const canShareFiles =
        typeof navigator.canShare === 'function' && navigator.canShare({ files: [file] });
      if (canShareFiles) {
        await navigator.share({ files: [file], title: params.title });
        return 'shared';
      }
    } catch (err) {
      if (isAbortError(err)) {
        return 'cancelled';
      }
    }
  }
  triggerBlobDownload(params.blob, params.filename);
  return 'downloaded';
}
