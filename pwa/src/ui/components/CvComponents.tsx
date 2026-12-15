import { BarChart3, Calendar, ChevronLeft, Home, Search, X } from 'lucide-react';
import type { CSSProperties, ReactNode } from 'react';

export type MainTabKey = 'home' | 'calendar' | 'stats';

export function CvCompactTopBar({
  backLabel,
  title,
  onBack,
  trailing,
}: {
  backLabel: string;
  title: string;
  onBack: () => void;
  trailing?: ReactNode;
}) {
  return (
    <header
      className="sticky top-0 z-30 safe-top border-b backdrop-blur-md"
      style={{
        backgroundColor: 'color-mix(in srgb, var(--cv-bg) 88%, transparent)',
        borderColor: 'var(--cv-border)',
      }}
    >
      <div className="h-12 px-3 flex items-center justify-between gap-2 max-w-lg mx-auto">
        <button
          type="button"
          onClick={onBack}
          className="flex items-center gap-0.5 py-1.5 pr-2 rounded-lg text-sm font-medium shrink-0 active:opacity-60 transition-opacity"
          style={{ color: 'var(--cv-primary)' }}
        >
          <ChevronLeft size={19} strokeWidth={2.3} />
          <span>{backLabel}</span>
        </button>

        <h1 className="text-[15px] font-bold truncate text-center flex-1">{title}</h1>

        <div className="flex items-center gap-1 shrink-0 min-w-[44px] justify-end">
          {trailing}
        </div>
      </div>
    </header>
  );
}

export function CvSegmentedTabs<T extends string>({
  options,
  selected,
  onSelect,
  className = '',
}: {
  options: ReadonlyArray<{ value: T; label: string }>;
  selected: T;
  onSelect: (value: T) => void;
  className?: string;
}) {
  return (
    <div
      className={`p-1 rounded-xl flex gap-1 ${className}`}
      style={{ backgroundColor: 'var(--cv-surface-variant)' }}
      role="tablist"
    >
      {options.map((opt) => {
        const active = opt.value === selected;
        const compactClass = options.length >= 4 ? 'px-1 text-xs' : 'px-2 text-[13px]';
        return (
          <button
            key={opt.value}
            type="button"
            role="tab"
            aria-selected={active}
            onClick={() => onSelect(opt.value)}
            className={`flex-1 py-2 ${compactClass} rounded-lg font-semibold transition-all whitespace-nowrap truncate`}
            style={{
              backgroundColor: active ? 'var(--cv-selected)' : 'transparent',
              color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface-variant)',
            }}
          >
            {opt.label}
          </button>
        );
      })}
    </div>
  );
}

export function CvSearchField({
  value,
  onChange,
  placeholder,
}: {
  value: string;
  onChange: (next: string) => void;
  placeholder: string;
}) {
  return (
    <div
      className="flex items-center gap-2 px-3 py-2 rounded-xl border"
      style={{
        backgroundColor: 'var(--cv-surface)',
        borderColor: 'var(--cv-border)',
      }}
    >
      <Search size={17} style={{ color: 'var(--cv-on-surface-variant)' }} className="shrink-0" />
      <input
        type="search"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        className="w-full bg-transparent outline-none text-[16px]"
        style={{ color: 'var(--cv-on-surface)' }}
      />
      {value.length > 0 && (
        <button
          type="button"
          onClick={() => onChange('')}
          className="p-1 rounded-full active:opacity-60"
          style={{ color: 'var(--cv-on-surface-variant)' }}
          aria-label="Cancella ricerca"
        >
          <X size={16} />
        </button>
      )}
    </div>
  );
}

export function CvBottomBar({
  activeTab,
  onSelectTab,
}: {
  activeTab: MainTabKey;
  onSelectTab: (tab: MainTabKey) => void;
}) {
  const items: ReadonlyArray<{ key: MainTabKey; label: string; Icon: typeof Home }> = [
    { key: 'home', label: 'Home', Icon: Home },
    { key: 'calendar', label: 'Calendario', Icon: Calendar },
    { key: 'stats', label: 'Statistiche', Icon: BarChart3 },
  ];

  return (
    <nav
      className="fixed bottom-0 inset-x-0 z-30 border-t safe-bottom backdrop-blur-md"
      style={{
        backgroundColor: 'color-mix(in srgb, var(--cv-bg) 92%, transparent)',
        borderColor: 'var(--cv-border)',
      }}
      aria-label="Navigazione principale"
    >
      <div className="max-w-lg mx-auto h-[58px] px-3 flex items-center justify-around">
        {items.map(({ key, label, Icon }) => {
          const active = activeTab === key;
          return (
            <button
              key={key}
              type="button"
              onClick={() => onSelectTab(key)}
              className="flex flex-col items-center justify-center gap-0.5 px-5 py-1.5 rounded-xl transition-all active:scale-95"
              style={{
                color: active ? 'var(--cv-primary)' : 'var(--cv-on-surface-variant)',
                backgroundColor: active
                  ? 'color-mix(in srgb, var(--cv-primary) 12%, transparent)'
                  : 'transparent',
              }}
            >
              <Icon size={20} strokeWidth={active ? 2.4 : 1.9} />
              <span className={`text-[11px] ${active ? 'font-bold' : 'font-medium'}`}>{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}

export function ShiftColorBox({
  primaryColor,
  secondaryColor,
  className = '',
  style,
  onClick,
  ariaLabel,
  children,
}: {
  primaryColor: string;
  secondaryColor?: string | null;
  className?: string;
  style?: CSSProperties;
  onClick?: () => void;
  ariaLabel?: string;
  children?: ReactNode;
}) {
  const hasSplit = Boolean(secondaryColor && secondaryColor !== primaryColor);
  const background = hasSplit
    ? `linear-gradient(135deg, ${primaryColor} 0%, ${primaryColor} 50%, ${secondaryColor} 50%, ${secondaryColor} 100%)`
    : primaryColor;

  if (onClick) {
    return (
      <button
        type="button"
        onClick={onClick}
        aria-label={ariaLabel}
        className={className}
        style={{ background, ...style }}
      >
        {children}
      </button>
    );
  }

  return (
    <div className={className} style={{ background, ...style }}>
      {children}
    </div>
  );
}
