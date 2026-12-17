import { CalendarPlus, Camera, Edit2, Plus, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { tryExportWalletExpiryIcs } from '../../data/export/icsExport.ts';
import {
  WALLET_CATEGORIES,
  walletCategoryFromCode,
  walletCategoryLabel,
  type WalletCategoryCode,
  type WalletCardEntity,
} from '../../data/models.ts';
import {
  diffDays,
  formatDateIt,
  isValidIsoDate,
  todayIsoDate,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import {
  getContrastTextColor,
  processWalletPhotoFile,
} from '../../data/wallet/colorExtractor.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvCompactTopBar } from '../components/CvComponents.tsx';
import { CV_GREEN_SELECTED } from '../themeColors.ts';

const QUICK_WALLET_SWATCHES = [
  '#1B6E3A',
  '#C62828',
  '#1565C0',
  '#D97706',
  '#6D28D9',
  '#374151',
] as const;

function parseHexColor(hex: string): string | null {
  const clean = hex.trim();
  if (!/^#[0-9A-Fa-f]{6}$/.test(clean)) return null;
  return clean;
}

export function WalletScreen({
  cards,
  expiryLeadDays,
  todayIso: propTodayIso,
  onBack,
  onSaveCard,
  onDeleteCard,
}: {
  cards: WalletCardEntity[];
  expiryLeadDays: number;
  todayIso?: IsoDate;
  onBack: () => void;
  onSaveCard: (card: WalletCardEntity) => Promise<void>;
  onDeleteCard: (id: number) => void;
}) {
  const [editingCard, setEditingCard] = useState<WalletCardEntity | null>(null);
  const [showEditor, setShowEditor] = useState(false);
  const [pendingDelete, setPendingDelete] = useState<WalletCardEntity | null>(null);
  const todayIso = propTodayIso ?? todayIsoDate();

  useModalLock(() => setPendingDelete(null), pendingDelete !== null);

  const handleExportCardIcs = (card: WalletCardEntity) => {
    const expiry = card.expiryDateIso.trim();
    if (!isValidIsoDate(expiry)) return;
    const slug = (card.title || 'tessera').replace(/[^a-zA-Z0-9_-]+/g, '_');
    tryExportWalletExpiryIcs(
      { ...card, expiryDateIso: expiry },
      expiryLeadDays,
      `scadenza_${slug}_${expiry}.ics`
    );
  };

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar
        backLabel="Impostazioni"
        title="Tessere"
        onBack={onBack}
        trailing={
          <button
            type="button"
            onClick={() => {
              setEditingCard(null);
              setShowEditor(true);
            }}
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
            style={{ color: 'var(--cv-primary)' }}
            aria-label="Nuova tessera"
          >
            <Plus size={20} />
          </button>
        }
      />

      <div className="px-4 pt-3 space-y-3">
        {cards.length === 0 ? (
          <section
            className="rounded-2xl p-6 border text-center space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <p className="text-sm font-semibold">Nessuna tessera salvata</p>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Aggiungi tessere sociali, autorizzazione DAE, BLSD, LUCAS, PHTLS-FR o patente con
              scadenza e promemoria calendario (.ics).
            </p>
            <button
              type="button"
              onClick={() => {
                setEditingCard(null);
                setShowEditor(true);
              }}
              className="px-4 py-2.5 rounded-xl text-xs font-bold"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              + Aggiungi tessera
            </button>
          </section>
        ) : (
          cards.map((card, idx) => {
            const accent = parseHexColor(card.accentColorHex);
            const hasExpiry = isValidIsoDate(card.expiryDateIso);
            const daysLeft = hasExpiry ? diffDays(todayIso, card.expiryDateIso) : null;
            const expiryBadge =
              daysLeft === null
                ? null
                : daysLeft < 0
                  ? { label: `Scaduta (${formatDateIt(card.expiryDateIso)})`, bg: '#C62828', fg: '#FFFFFF' }
                  : daysLeft === 0
                    ? {
                        label: `Scade oggi (${formatDateIt(card.expiryDateIso)})`,
                        bg: '#F9A825',
                        fg: '#1A1400',
                      }
                    : daysLeft <= expiryLeadDays
                      ? {
                          label: `Scade tra ${daysLeft}g (${formatDateIt(card.expiryDateIso)})`,
                          bg: '#F9A825',
                          fg: '#1A1400',
                        }
                      : { label: `Valida fino al ${formatDateIt(card.expiryDateIso)}`, bg: '#2E7D32', fg: '#FFFFFF' };

            const pillBg = accent ?? CV_GREEN_SELECTED;
            const pillFg = getContrastTextColor(pillBg);

            return (
              <section
                key={card.id ?? idx}
                className="rounded-2xl p-4 border space-y-2.5"
                style={{
                  backgroundColor: accent
                    ? `color-mix(in srgb, ${accent} 16%, var(--cv-surface))`
                    : 'var(--cv-surface)',
                  borderColor: accent
                    ? `color-mix(in srgb, ${accent} 55%, transparent)`
                    : 'var(--cv-border)',
                }}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0 space-y-1">
                    <span
                      className="inline-block px-2 py-0.5 rounded-md text-[10px] font-bold"
                      style={{
                        backgroundColor: pillBg,
                        color: pillFg,
                      }}
                    >
                      {walletCategoryLabel(card.category)}
                    </span>
                    <h2 className="text-base font-bold leading-snug">{card.title}</h2>
                  </div>

                  <div className="flex items-center gap-0.5 shrink-0">
                    {hasExpiry && (
                      <button
                        type="button"
                        onClick={() => handleExportCardIcs(card)}
                        className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
                        style={{ color: 'var(--cv-primary)' }}
                        title="Aggiungi scadenza al Calendario (.ics)"
                        aria-label="Aggiungi scadenza al Calendario (.ics)"
                      >
                        <CalendarPlus size={17} />
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => {
                        setEditingCard(card);
                        setShowEditor(true);
                      }}
                      className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
                      aria-label="Modifica tessera"
                    >
                      <Edit2 size={16} />
                    </button>
                    <button
                      type="button"
                      onClick={() => setPendingDelete(card)}
                      className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg"
                      style={{ color: 'var(--cv-error)' }}
                      aria-label="Elimina tessera"
                    >
                      <Trash2 size={16} />
                    </button>
                  </div>
                </div>

                {card.photoDataUrl && (
                  <img
                    src={card.photoDataUrl}
                    alt={card.title}
                    className="w-full max-h-40 object-cover rounded-xl border"
                    style={{ borderColor: 'var(--cv-border)' }}
                  />
                )}

                <div className="grid grid-cols-2 gap-x-3 gap-y-1 text-xs">
                  {card.holderName && (
                    <p>
                      <span style={{ color: 'var(--cv-on-surface-variant)' }}>Intestatario: </span>
                      <strong>{card.holderName}</strong>
                    </p>
                  )}
                  {card.cardNumber && (
                    <p>
                      <span style={{ color: 'var(--cv-on-surface-variant)' }}>Numero: </span>
                      <strong>{card.cardNumber}</strong>
                    </p>
                  )}
                  {card.issuer && (
                    <p>
                      <span style={{ color: 'var(--cv-on-surface-variant)' }}>Ente: </span>
                      <strong>{card.issuer}</strong>
                    </p>
                  )}
                  {isValidIsoDate(card.issueDateIso) && (
                    <p>
                      <span style={{ color: 'var(--cv-on-surface-variant)' }}>Ottenuta: </span>
                      <strong>{formatDateIt(card.issueDateIso)}</strong>
                    </p>
                  )}
                </div>

                {expiryBadge && (
                  <span
                    className="inline-block px-2.5 py-1 rounded-lg text-[11px] font-bold"
                    style={{ backgroundColor: expiryBadge.bg, color: expiryBadge.fg }}
                  >
                    {expiryBadge.label}
                  </span>
                )}

                {card.notes && (
                  <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    {card.notes}
                  </p>
                )}
              </section>
            );
          })
        )}
      </div>

      {showEditor && (
        <WalletCardEditorModal
          existing={editingCard}
          onClose={() => setShowEditor(false)}
          onSave={async (c) => {
            await onSaveCard(c);
            setShowEditor(false);
          }}
        />
      )}

      {pendingDelete && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
          onClick={() => setPendingDelete(null)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Eliminare questa tessera?"
            className="w-full max-w-sm rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-base font-bold">Eliminare questa tessera?</h3>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              &ldquo;{pendingDelete.title}&rdquo; verrà rimossa dal dispositivo.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPendingDelete(null)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Annulla
              </button>
              <button
                type="button"
                onClick={() => {
                  if (pendingDelete.id !== undefined) onDeleteCard(pendingDelete.id);
                  setPendingDelete(null);
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-bold"
                style={{ backgroundColor: 'var(--cv-error)', color: 'var(--cv-on-error)' }}
              >
                Elimina
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function WalletCardEditorModal({
  existing,
  onClose,
  onSave,
}: {
  existing: WalletCardEntity | null;
  onClose: () => void;
  onSave: (card: WalletCardEntity) => Promise<void>;
}) {
  useModalLock(onClose, true);

  const fileRef = useRef<HTMLInputElement | null>(null);
  const photoReqIdRef = useRef(0);
  const mountedRef = useRef(true);
  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  const [category, setCategory] = useState<WalletCategoryCode>(() =>
    existing ? walletCategoryFromCode(existing.category) : 'TESSERA_SOCCORRITORE'
  );
  const [title, setTitle] = useState(existing?.title ?? '');
  const [holderName, setHolderName] = useState(existing?.holderName ?? '');
  const [cardNumber, setCardNumber] = useState(existing?.cardNumber ?? '');
  const [issuer, setIssuer] = useState(existing?.issuer ?? '');
  const [issueDateIso, setIssueDateIso] = useState(existing?.issueDateIso ?? '');
  const [expiryDateIso, setExpiryDateIso] = useState(existing?.expiryDateIso ?? '');
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [accentColorHex, setAccentColorHex] = useState(existing?.accentColorHex ?? '');
  const [photoDataUrl, setPhotoDataUrl] = useState(existing?.photoDataUrl ?? '');
  const [isProcessingPhoto, setIsProcessingPhoto] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [colorStatus, setColorStatus] = useState<{ text: string; isError: boolean } | null>(null);

  const issueValid = !issueDateIso.trim() || isValidIsoDate(issueDateIso.trim());
  const expiryValid = !expiryDateIso.trim() || isValidIsoDate(expiryDateIso.trim());

  const handlePhotoSelected = async (file: File) => {
    const reqId = ++photoReqIdRef.current;
    setIsProcessingPhoto(true);
    setColorStatus({ text: 'Analisi colore tessera...', isError: false });
    try {
      const { dataUrl, accentColorHex: hex } = await processWalletPhotoFile(file);
      if (!mountedRef.current || reqId !== photoReqIdRef.current) return;
      setPhotoDataUrl(dataUrl);
      if (hex) {
        setAccentColorHex(hex);
        setColorStatus({ text: `Colore estratto automaticamente (${hex})`, isError: false });
      } else {
        setColorStatus({
          text: 'Foto salvata localmente (seleziona un colore se desideri).',
          isError: false,
        });
      }
    } catch {
      if (!mountedRef.current || reqId !== photoReqIdRef.current) return;
      setColorStatus({ text: 'Impossibile elaborare la foto selezionata.', isError: true });
    } finally {
      if (mountedRef.current && reqId === photoReqIdRef.current) {
        setIsProcessingPhoto(false);
      }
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
        aria-label={existing ? 'Modifica tessera' : 'Nuova tessera'}
        className="w-full max-w-lg max-h-[88dvh] rounded-t-3xl sm:rounded-2xl flex flex-col overflow-hidden safe-bottom"
        style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div
          className="px-4 py-3.5 border-b flex items-center justify-between"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <h2 className="text-base font-bold">
            {existing ? 'Modifica tessera' : 'Nuova tessera'}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Chiudi editor tessera"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full"
            style={{ backgroundColor: 'var(--cv-surface-variant)' }}
          >
            <X size={18} />
          </button>
        </div>

        <div className="p-4 space-y-3 overflow-y-auto overscroll-contain flex-1">
          <div>
            <label className="text-[11px] font-medium block mb-1">Categoria</label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value as WalletCategoryCode)}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{
                backgroundColor: 'var(--cv-surface)',
                borderColor: 'var(--cv-border)',
                color: 'var(--cv-on-surface)',
              }}
            >
              {WALLET_CATEGORIES.map((c) => (
                <option key={c.code} value={c.code}>
                  {c.label}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-2">
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => fileRef.current?.click()}
                className="flex-1 py-2.5 px-3 rounded-xl border text-xs font-semibold flex items-center justify-center gap-1.5"
                style={{
                  backgroundColor: 'var(--cv-surface)',
                  borderColor: 'var(--cv-border)',
                }}
              >
                <Camera size={15} />
                Foto tessera &amp; colore HSV
              </button>
              {photoDataUrl && (
                <button
                  type="button"
                  onClick={() => {
                    photoReqIdRef.current += 1;
                    setIsProcessingPhoto(false);
                    setPhotoDataUrl('');
                    setColorStatus(null);
                  }}
                  className="px-3 py-2.5 rounded-xl border text-xs font-semibold"
                  style={{ borderColor: 'var(--cv-border)', color: 'var(--cv-error)' }}
                >
                  Rimuovi foto
                </button>
              )}
              <input
                ref={fileRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (f) void handlePhotoSelected(f);
                  e.target.value = '';
                }}
              />
            </div>

            {photoDataUrl && (
              <img
                src={photoDataUrl}
                alt="Anteprima tessera"
                className="w-full max-h-32 object-cover rounded-xl border"
                style={{ borderColor: 'var(--cv-border)' }}
              />
            )}

            {colorStatus && (
              <p
                className="text-[11px]"
                style={{ color: colorStatus.isError ? 'var(--cv-error)' : 'var(--cv-primary)' }}
              >
                {colorStatus.text}
              </p>
            )}

            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-0.5">
                {QUICK_WALLET_SWATCHES.map((hex) => {
                  const active = accentColorHex.toUpperCase() === hex;
                  return (
                    <button
                      key={hex}
                      type="button"
                      onClick={() => setAccentColorHex(hex)}
                      className="min-w-[36px] min-h-[36px] flex items-center justify-center rounded-full"
                      aria-label={`Colore ${hex}`}
                    >
                      <span
                        className="w-6 h-6 rounded-full block"
                        style={{
                          backgroundColor: hex,
                          outline: active ? '2px solid var(--cv-on-surface)' : '1px solid rgba(128,128,128,0.4)',
                          outlineOffset: active ? '1px' : '0px',
                        }}
                      />
                    </button>
                  );
                })}
              </div>
              {accentColorHex && (
                <button
                  type="button"
                  onClick={() => setAccentColorHex('')}
                  className="text-xs font-semibold"
                  style={{ color: 'var(--cv-primary)' }}
                >
                  Stile base
                </button>
              )}
            </div>
          </div>

          <div>
            <label className="text-[11px] font-medium block mb-1">Titolo documento</label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder={walletCategoryLabel(category)}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            />
          </div>

          <div>
            <label className="text-[11px] font-medium block mb-1">Intestatario (Nome Cognome)</label>
            <input
              type="text"
              value={holderName}
              onChange={(e) => setHolderName(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            />
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="text-[11px] font-medium block mb-1">Numero / Matricola</label>
              <input
                type="text"
                value={cardNumber}
                onChange={(e) => setCardNumber(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              />
            </div>
            <div>
              <label className="text-[11px] font-medium block mb-1">Ente erogatore</label>
              <input
                type="text"
                value={issuer}
                onChange={(e) => setIssuer(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="text-[11px] font-medium block mb-1">Ottenuta (AAAA-MM-GG)</label>
              <input
                type="text"
                value={issueDateIso}
                onChange={(e) => setIssueDateIso(e.target.value)}
                placeholder="2025-05-10"
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{
                  backgroundColor: 'var(--cv-surface)',
                  borderColor: issueValid ? 'var(--cv-border)' : 'var(--cv-error)',
                }}
              />
            </div>
            <div>
              <label className="text-[11px] font-medium block mb-1">Scadenza (AAAA-MM-GG)</label>
              <input
                type="text"
                value={expiryDateIso}
                onChange={(e) => setExpiryDateIso(e.target.value)}
                placeholder="2027-05-10"
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{
                  backgroundColor: 'var(--cv-surface)',
                  borderColor: expiryValid ? 'var(--cv-border)' : 'var(--cv-error)',
                }}
              />
            </div>
          </div>

          {(!issueValid || !expiryValid) && (
            <p className="text-xs" style={{ color: 'var(--cv-error)' }}>
              Inserisci le date nel formato AAAA-MM-GG (es. 2027-06-15)
            </p>
          )}

          <div>
            <label className="text-[11px] font-medium block mb-1">Note opzionali</label>
            <textarea
              rows={2}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            />
          </div>
        </div>

        <div
          className="px-4 py-3 border-t space-y-2"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          {saveError && (
            <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
              {saveError}
            </p>
          )}
          <div className="flex justify-end gap-2">
            <button
              type="button"
              disabled={saving}
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-xs font-semibold border disabled:opacity-50"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              Annulla
            </button>
            <button
              type="button"
              disabled={!issueValid || !expiryValid || isProcessingPhoto || saving}
              onClick={() => {
                if (saving) return;
                setSaving(true);
                setSaveError(null);
                void onSave({
                  id: existing?.id,
                  title: title.trim() || walletCategoryLabel(category),
                  category,
                  holderName: holderName.trim(),
                  cardNumber: cardNumber.trim(),
                  issuer: issuer.trim(),
                  issueDateIso: issueDateIso.trim(),
                  expiryDateIso: expiryDateIso.trim(),
                  notes: notes.trim(),
                  accentColorHex,
                  photoDataUrl: photoDataUrl || undefined,
                }).catch((err) => {
                  const msg =
                    err instanceof Error && err.name === 'QuotaExceededError'
                      ? 'Spazio di archiviazione insufficiente: prova a rimuovere la foto.'
                      : 'Impossibile salvare la tessera su archivio locale.';
                  setSaveError(msg);
                  setSaving(false);
                });
              }}
              className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              {isProcessingPhoto ? 'Attendi...' : saving ? 'Salvataggio...' : 'Salva'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
