import { Download, Moon, Share2, Sun, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { ReportExportData } from '../../data/export/reportExportModels.ts';
import { shareOrDownloadBlob, triggerBlobDownload } from '../../data/export/reportShareIO.ts';
import { renderWrappedPngBlob } from '../../data/export/wrappedPngRenderer.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvSegmentedTabs } from './CvComponents.tsx';

type ExportFormatTab = 'PNG' | 'PDF';

const FORMAT_OPTIONS: ReadonlyArray<{ value: ExportFormatTab; label: string }> = [
  { value: 'PNG', label: 'Immagine PNG' },
  { value: 'PDF', label: 'Report PDF' },
];

export function ExportReportDialog({
  data,
  initialDarkTheme,
  onClose,
}: {
  data: ReportExportData;
  initialDarkTheme: boolean;
  onClose: () => void;
}) {
  useModalLock(onClose, true);

  const [format, setFormat] = useState<ExportFormatTab>('PNG');
  const [pngDarkTheme, setPngDarkTheme] = useState<boolean>(initialDarkTheme);
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<{ text: string; isError: boolean } | null>(null);
  const [previewState, setPreviewState] = useState<{ url: string | null; failed: boolean }>({
    url: null,
    failed: false,
  });

  const pdfRendererRef = useRef<((d: ReportExportData) => Blob) | null>(null);
  const pngBlobCacheRef = useRef<{
    data: ReportExportData;
    isDark: boolean;
    blob: Blob;
  } | null>(null);

  // Preload PDF renderer when switching to PDF tab so navigator.share keeps transient user activation on iOS
  useEffect(() => {
    if (format !== 'PDF' || pdfRendererRef.current) return;
    let cancelled = false;
    void import('../../data/export/reportPdfRenderer.ts')
      .then((mod) => {
        if (!cancelled) pdfRendererRef.current = mod.renderReportPdfBlob;
      })
      .catch(() => {
        // Handled cleanly on click if offline chunk is missing
      });
    return () => {
      cancelled = true;
    };
  }, [format]);

  // Single-pass async PNG generation shared between preview <img> and Share/Download Blob
  useEffect(() => {
    if (format !== 'PNG') return;
    const cached = pngBlobCacheRef.current;
    if (cached && cached.data === data && cached.isDark === pngDarkTheme) {
      const objUrl = URL.createObjectURL(cached.blob);
      setPreviewState({ url: objUrl, failed: false });
      return () => {
        URL.revokeObjectURL(objUrl);
      };
    }

    let cancelled = false;
    let createdUrl: string | null = null;
    void renderWrappedPngBlob(data, pngDarkTheme)
      .then((blob) => {
        if (cancelled) return;
        pngBlobCacheRef.current = { data, isDark: pngDarkTheme, blob };
        createdUrl = URL.createObjectURL(blob);
        setPreviewState({ url: createdUrl, failed: false });
      })
      .catch(() => {
        if (!cancelled) setPreviewState({ url: null, failed: true });
      });

    return () => {
      cancelled = true;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [data, format, pngDarkTheme]);

  const handleAction = async (mode: 'share' | 'download') => {
    setBusy(true);
    setFeedback(null);
    try {
      const filename = format === 'PNG' ? `${data.fileSlug}.png` : `${data.fileSlug}.pdf`;
      const mimeType = format === 'PNG' ? 'image/png' : 'application/pdf';
      let blob: Blob;
      if (format === 'PNG') {
        const cached = pngBlobCacheRef.current;
        if (cached && cached.data === data && cached.isDark === pngDarkTheme) {
          blob = cached.blob;
        } else {
          blob = await renderWrappedPngBlob(data, pngDarkTheme);
          pngBlobCacheRef.current = { data, isDark: pngDarkTheme, blob };
        }
      } else {
        if (!pdfRendererRef.current) {
          try {
            const mod = await import('../../data/export/reportPdfRenderer.ts');
            pdfRendererRef.current = mod.renderReportPdfBlob;
          } catch {
            throw new Error(
              'Modulo PDF non disponibile (aggiorna la pagina online e riprova).'
            );
          }
        }
        blob = pdfRendererRef.current(data);
      }

      if (mode === 'download') {
        triggerBlobDownload(blob, filename);
        setFeedback({ text: 'File scaricato.', isError: false });
      } else {
        const res = await shareOrDownloadBlob({
          blob,
          filename,
          mimeType,
          title: data.heroTitle,
        });
        if (res === 'shared') setFeedback({ text: 'Condivisione completata.', isError: false });
        else if (res === 'downloaded') setFeedback({ text: 'File scaricato.', isError: false });
      }
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Errore durante esportazione.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/60 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Esporta Report"
        className="w-full max-w-lg max-h-[88dvh] rounded-t-3xl sm:rounded-2xl flex flex-col overflow-hidden safe-bottom"
        style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div
          className="px-4 py-3.5 border-b flex items-center justify-between gap-2"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <h2 className="text-base font-bold">Esporta Report</h2>
          <button
            type="button"
            onClick={onClose}
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>

        <div className="p-4 space-y-3 overflow-y-auto overscroll-contain flex-1">
          <CvSegmentedTabs
            options={FORMAT_OPTIONS}
            selected={format}
            onSelect={(next) => {
              setFormat(next);
              setFeedback(null);
            }}
          />

          {format === 'PNG' ? (
            <div className="space-y-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  Anteprima scheda grafica (1080px)
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setPngDarkTheme((v) => !v);
                    setFeedback(null);
                  }}
                  className="px-2.5 py-1.5 rounded-lg border text-xs font-semibold flex items-center gap-1.5"
                  style={{
                    backgroundColor: 'var(--cv-surface)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  {pngDarkTheme ? <Moon size={13} /> : <Sun size={13} />}
                  {pngDarkTheme ? 'Tema Scuro' : 'Tema Chiaro'}
                </button>
              </div>
              {previewState.url ? (
                <div
                  className="rounded-2xl overflow-hidden border"
                  style={{ borderColor: 'var(--cv-border)' }}
                >
                  <img
                    src={previewState.url}
                    alt="Anteprima PNG"
                    className="w-full h-auto block"
                  />
                </div>
              ) : (
                previewState.failed && (
                  <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
                    Impossibile generare l&apos;anteprima grafica.
                  </p>
                )
              )}
            </div>
          ) : (
            <div
              className="rounded-2xl p-4 border space-y-1.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <p className="text-sm font-semibold">Report PDF A4 Multi-pagina</p>
              <p className="text-xs leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Genera un documento PDF offline con riepilogo turni, statistiche codici 118,
                presidi, prestazioni ed elenco cronologico (o dettaglio completo della guardia
                selezionata).
              </p>
            </div>
          )}

          {feedback && (
            <p
              className="text-xs font-medium"
              style={{ color: feedback.isError ? 'var(--cv-error)' : 'var(--cv-primary)' }}
            >
              {feedback.text}
            </p>
          )}
        </div>

        <div
          className="px-4 py-3 border-t grid grid-cols-2 gap-2"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <button
            type="button"
            disabled={busy}
            onClick={() => void handleAction('download')}
            className="py-2.5 rounded-xl text-xs font-semibold border flex items-center justify-center gap-1.5 disabled:opacity-50"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            <Download size={15} />
            Scarica file
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => void handleAction('share')}
            className="py-2.5 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 disabled:opacity-50"
            style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
          >
            <Share2 size={15} />
            Condividi / Salva
          </button>
        </div>
      </div>
    </div>
  );
}
