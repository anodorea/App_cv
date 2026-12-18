import { BarChart3, Calendar, ChevronLeft, Home, Search, X } from 'lucide-react';
import { useEffect, useState, type CSSProperties, type ReactNode } from 'react';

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
  const activeIdx = options.findIndex((o) => o.value === selected);
  const count = Math.max(1, options.length);

  return (
    <div
      className={`p-1 rounded-xl ${className}`}
      style={{ backgroundColor: 'var(--cv-surface-variant)' }}
      role="tablist"
    >
      <div
        className="relative grid"
        style={{ gridTemplateColumns: `repeat(${count}, minmax(0, 1fr))` }}
      >
        <div
          aria-hidden="true"
          className="absolute inset-y-0 left-0 rounded-lg pointer-events-none transition-transform"
          style={{
            width: `${100 / count}%`,
            transform: `translate3d(${Math.max(0, activeIdx) * 100}%, 0, 0)`,
            opacity: activeIdx >= 0 ? 1 : 0,
            backgroundColor: 'var(--cv-selected)',
            transitionDuration: '250ms',
            transitionTimingFunction: 'var(--cv-ease-ios)',
          }}
        />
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
              className={`relative z-10 py-2 ${compactClass} rounded-lg font-semibold transition-colors duration-200 active:scale-[0.98] whitespace-nowrap truncate`}
              style={{
                color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface-variant)',
              }}
            >
              {opt.label}
            </button>
          );
        })}
      </div>
    </div>
  );
}

export function CvCollapsible({
  open,
  children,
  className = '',
}: {
  open: boolean;
  children: ReactNode;
  className?: string;
}) {
  const [shouldRender, setShouldRender] = useState(open);
  const [visualOpen, setVisualOpen] = useState(open);

  useEffect(() => {
    if (open) {
      setShouldRender(true);
      let raf2 = 0;
      const raf1 = window.requestAnimationFrame(() => {
        raf2 = window.requestAnimationFrame(() => {
          setVisualOpen(true);
        });
      });
      return () => {
        window.cancelAnimationFrame(raf1);
        if (raf2) window.cancelAnimationFrame(raf2);
      };
    }

    setVisualOpen(false);
    const timer = window.setTimeout(() => {
      setShouldRender(false);
    }, 320);
    return () => {
      window.clearTimeout(timer);
    };
  }, [open]);

  return (
    <div className={`cv-accordion ${className}`} data-open={visualOpen ? 'true' : 'false'}>
      <div className="cv-accordion-inner">{shouldRender ? children : null}</div>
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
  const activeIdx = Math.max(
    0,
    items.findIndex((item) => item.key === activeTab),
  );

  return (
    <div className="fixed inset-x-0 safe-bottom-dock z-30 px-4 pointer-events-none flex justify-center">
      <nav
        className="pointer-events-auto w-full max-w-[360px] rounded-full p-[5px] cv-floating-dock"
        aria-label="Navigazione principale"
      >
        <div className="relative grid grid-cols-3 items-center">
          <div
            aria-hidden="true"
            className="absolute inset-y-0 left-0 w-1/3 rounded-full transition-transform pointer-events-none"
            style={{
              transform: `translate3d(${activeIdx * 100}%, 0, 0)`,
              backgroundColor: 'var(--cv-dock-pill)',
              transitionDuration: '320ms',
              transitionTimingFunction: 'var(--cv-ease-ios)',
            }}
          />
          {items.map(({ key, label, Icon }) => {
            const active = activeTab === key;
            return (
              <button
                key={key}
                type="button"
                onClick={() => onSelectTab(key)}
                aria-current={active ? 'page' : undefined}
                className="relative z-10 h-12 flex flex-col items-center justify-center gap-0.5 rounded-full select-none transition-transform duration-150 active:scale-95"
                style={{
                  color: active ? 'var(--cv-dock-active-text)' : 'var(--cv-dock-inactive-text)',
                }}
              >
                <Icon
                  size={20}
                  strokeWidth={active ? 2.35 : 1.9}
                  className={`transition-transform duration-200 ${active ? 'scale-105' : 'scale-100'}`}
                />
                <span className={`text-[11px] leading-none ${active ? 'font-bold' : 'font-medium'}`}>
                  {label}
                </span>
              </button>
            );
          })}
        </div>
      </nav>
    </div>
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
