import { todayIsoDate } from '../schedule/dateUtils.ts';

export type GearMaintenanceTypeCode = 'LAVAGGIO' | 'SANIFICAZIONE' | 'CONTROLLO';

export interface GearMaintenanceTypeInfo {
  code: GearMaintenanceTypeCode;
  label: string;
  pendingLabel: string;
  actionButtonLabel: string;
  lastDonePrefix: string;
  limitReachedMessage: string;
}

export const GEAR_MAINTENANCE_TYPES: Record<GearMaintenanceTypeCode, GearMaintenanceTypeInfo> = {
  LAVAGGIO: {
    code: 'LAVAGGIO',
    label: 'Lavaggio',
    pendingLabel: 'Da lavare',
    actionButtonLabel: '+1 lavaggio',
    lastDonePrefix: 'Ultimo lavaggio',
    limitReachedMessage: 'Limite lavaggi raggiunto — verifica rifrangenza',
  },
  SANIFICAZIONE: {
    code: 'SANIFICAZIONE',
    label: 'Sanificazione',
    pendingLabel: 'Da sanificare',
    actionButtonLabel: '+1 sanificazione',
    lastDonePrefix: 'Ultima sanificazione',
    limitReachedMessage: 'Limite cicli raggiunto — verifica integrità',
  },
  CONTROLLO: {
    code: 'CONTROLLO',
    label: 'Controllo',
    pendingLabel: 'Da controllare',
    actionButtonLabel: '+1 controllo',
    lastDonePrefix: 'Ultimo controllo',
    limitReachedMessage: 'Controllo / sostituzione consigliata',
  },
};

export function gearMaintenanceTypeFromCode(
  code: string | null | undefined
): GearMaintenanceTypeInfo {
  if (code === 'SANIFICAZIONE') return GEAR_MAINTENANCE_TYPES.SANIFICAZIONE;
  if (code === 'CONTROLLO') return GEAR_MAINTENANCE_TYPES.CONTROLLO;
  return GEAR_MAINTENANCE_TYPES.LAVAGGIO;
}

export interface GearChecklistItem {
  id: string;
  label: string;
  checked: boolean;
  linkedDpiIds: string[];
}

export interface DpiWashItem {
  id: string;
  name: string;
  washCount: number;
  maxWashes: number;
  lastWashIso: string;
  maintenanceType: string;
  needsMaintenance: boolean;
}

export interface GearTrackerState {
  checklist: GearChecklistItem[];
  dpiItems: DpiWashItem[];
  schemaVersion: number;
}

export const CURRENT_GEAR_SCHEMA_VERSION = 2;

export function defaultChecklist(): GearChecklistItem[] {
  return [
    { id: 'chk_pantaloni', label: 'Pantaloni', checked: false, linkedDpiIds: ['dpi_pantaloni'] },
    { id: 'chk_gilet', label: 'Gilet', checked: false, linkedDpiIds: ['dpi_gilet'] },
    { id: 'chk_giacca', label: 'Giacca', checked: false, linkedDpiIds: ['dpi_giacca'] },
    { id: 'chk_pile', label: 'Pile', checked: false, linkedDpiIds: ['dpi_pile'] },
  ];
}

export function defaultDpiItems(): DpiWashItem[] {
  return [
    {
      id: 'dpi_pantaloni',
      name: 'Pantaloni',
      washCount: 0,
      maxWashes: 25,
      lastWashIso: '',
      maintenanceType: 'LAVAGGIO',
      needsMaintenance: false,
    },
    {
      id: 'dpi_gilet',
      name: 'Gilet',
      washCount: 0,
      maxWashes: 25,
      lastWashIso: '',
      maintenanceType: 'LAVAGGIO',
      needsMaintenance: false,
    },
    {
      id: 'dpi_giacca',
      name: 'Giacca',
      washCount: 0,
      maxWashes: 25,
      lastWashIso: '',
      maintenanceType: 'LAVAGGIO',
      needsMaintenance: false,
    },
    {
      id: 'dpi_pile',
      name: 'Pile',
      washCount: 0,
      maxWashes: 25,
      lastWashIso: '',
      maintenanceType: 'LAVAGGIO',
      needsMaintenance: false,
    },
  ];
}

export function defaultGearState(): GearTrackerState {
  return {
    checklist: defaultChecklist(),
    dpiItems: defaultDpiItems(),
    schemaVersion: CURRENT_GEAR_SCHEMA_VERSION,
  };
}

export function normalizeGearState(raw: Partial<GearTrackerState> | null | undefined): GearTrackerState {
  if (!raw || typeof raw !== 'object') return defaultGearState();

  const dpiItems: DpiWashItem[] = Array.isArray(raw.dpiItems)
    ? raw.dpiItems
        .filter((d): d is DpiWashItem => Boolean(d && typeof d === 'object' && typeof d.id === 'string'))
        .map((d) => ({
          id: d.id,
          name: typeof d.name === 'string' ? d.name : '',
          washCount:
            typeof d.washCount === 'number' && Number.isFinite(d.washCount)
              ? Math.min(999, Math.max(0, Math.trunc(d.washCount)))
              : 0,
          maxWashes:
            typeof d.maxWashes === 'number' && Number.isFinite(d.maxWashes)
              ? Math.min(500, Math.max(1, Math.trunc(d.maxWashes)))
              : 25,
          lastWashIso: typeof d.lastWashIso === 'string' ? d.lastWashIso : '',
          maintenanceType: gearMaintenanceTypeFromCode(d.maintenanceType).code,
          needsMaintenance: Boolean(d.needsMaintenance),
        }))
    : defaultDpiItems();

  const checklist: GearChecklistItem[] = Array.isArray(raw.checklist)
    ? raw.checklist
        .filter((c): c is GearChecklistItem => Boolean(c && typeof c === 'object' && typeof c.id === 'string'))
        .map((c) => ({
          id: c.id,
          label: typeof c.label === 'string' ? c.label : '',
          checked: Boolean(c.checked),
          linkedDpiIds: Array.isArray(c.linkedDpiIds)
            ? c.linkedDpiIds.filter((id): id is string => typeof id === 'string')
            : [],
        }))
    : defaultChecklist();

  const schemaVersion =
    typeof raw.schemaVersion === 'number' && Number.isFinite(raw.schemaVersion)
      ? Math.trunc(raw.schemaVersion)
      : 1;
  if (schemaVersion >= CURRENT_GEAR_SCHEMA_VERSION) {
    return { checklist, dpiItems, schemaVersion };
  }

  const existingDpiIds = new Set(dpiItems.map((d) => d.id));
  const migratedChecklist = checklist.map((item) => {
    if (item.linkedDpiIds.length > 0) return item;
    let autoLinks: string[] = [];
    if (item.id === 'chk_divisa') {
      autoLinks = ['dpi_pantaloni', 'dpi_polo'].filter((id) => existingDpiIds.has(id));
    } else if (item.id === 'chk_gilet') {
      autoLinks = ['dpi_gilet', 'dpi_giacca'].filter((id) => existingDpiIds.has(id));
    } else if (item.id === 'chk_scarpe') {
      autoLinks = ['dpi_scarpe'].filter((id) => existingDpiIds.has(id));
    } else if (item.id === 'chk_strumenti') {
      autoLinks = ['dpi_strumenti'].filter((id) => existingDpiIds.has(id));
    }
    return autoLinks.length > 0 ? { ...item, linkedDpiIds: autoLinks } : item;
  });

  return {
    checklist: migratedChecklist,
    dpiItems,
    schemaVersion: CURRENT_GEAR_SCHEMA_VERSION,
  };
}

export function newGearId(prefix: string): string {
  const rand = Math.floor(100 + Math.random() * 900);
  return `${prefix}_${Date.now()}_${rand}`;
}

export function toggleGearChecklistItem(
  state: GearTrackerState,
  id: string
): GearTrackerState {
  return {
    ...state,
    checklist: state.checklist.map((item) =>
      item.id === id ? { ...item, checked: !item.checked } : item
    ),
  };
}

export function resetGearChecklist(
  state: GearTrackerState,
  markUsedForMaintenance: boolean = false
): GearTrackerState {
  const usedLinkedIds = new Set<string>();
  if (markUsedForMaintenance) {
    for (const item of state.checklist) {
      if (item.checked) {
        for (const dpiId of item.linkedDpiIds) usedLinkedIds.add(dpiId);
      }
    }
  }
  return {
    ...state,
    checklist: state.checklist.map((item) => ({ ...item, checked: false })),
    dpiItems:
      usedLinkedIds.size === 0
        ? state.dpiItems
        : state.dpiItems.map((dpi) =>
            usedLinkedIds.has(dpi.id) ? { ...dpi, needsMaintenance: true } : dpi
          ),
  };
}

export function saveGearChecklistItem(
  state: GearTrackerState,
  id: string | null,
  label: string,
  linkedDpiIds: string[]
): GearTrackerState {
  const clean = label.trim();
  if (!clean) return state;
  const validDpiIds = new Set(state.dpiItems.map((d) => d.id));
  const sanitizedLinks = Array.from(new Set(linkedDpiIds)).filter((did) => validDpiIds.has(did));
  if (id === null) {
    return {
      ...state,
      checklist: [
        ...state.checklist,
        {
          id: newGearId('chk'),
          label: clean,
          checked: false,
          linkedDpiIds: sanitizedLinks,
        },
      ],
    };
  }
  return {
    ...state,
    checklist: state.checklist.map((item) =>
      item.id === id ? { ...item, label: clean, linkedDpiIds: sanitizedLinks } : item
    ),
  };
}

export function deleteGearChecklistItem(state: GearTrackerState, id: string): GearTrackerState {
  return {
    ...state,
    checklist: state.checklist.filter((item) => item.id !== id),
  };
}

export function incrementDpiWash(
  state: GearTrackerState,
  id: string,
  todayIso: string = todayIsoDate()
): GearTrackerState {
  return {
    ...state,
    dpiItems: state.dpiItems.map((item) =>
      item.id === id
        ? {
            ...item,
            washCount: Math.min(999, item.washCount + 1),
            lastWashIso: todayIso,
            needsMaintenance: false,
          }
        : item
    ),
  };
}

export function decrementDpiWash(state: GearTrackerState, id: string): GearTrackerState {
  return {
    ...state,
    dpiItems: state.dpiItems.map((item) => {
      if (item.id !== id) return item;
      const nextCount = Math.max(0, item.washCount - 1);
      return {
        ...item,
        washCount: nextCount,
        lastWashIso: nextCount === 0 ? '' : item.lastWashIso,
      };
    }),
  };
}

export function toggleDpiNeedsMaintenance(state: GearTrackerState, id: string): GearTrackerState {
  return {
    ...state,
    dpiItems: state.dpiItems.map((item) =>
      item.id === id ? { ...item, needsMaintenance: !item.needsMaintenance } : item
    ),
  };
}

export function saveDpiItem(
  state: GearTrackerState,
  params: {
    id: string | null;
    name: string;
    maxWashes: number;
    washCount: number;
    maintenanceType: string;
    addToChecklist: boolean;
    todayIso?: string;
  }
): GearTrackerState {
  const cleanName = params.name.trim();
  if (!cleanName) return state;
  const normalizedMax = Math.min(500, Math.max(1, Math.trunc(params.maxWashes)));
  const normalizedCount = Math.min(999, Math.max(0, Math.trunc(params.washCount)));
  const safeType = gearMaintenanceTypeFromCode(params.maintenanceType).code;
  const todayIso = params.todayIso ?? todayIsoDate();

  if (params.id === null) {
    const newDpiId = newGearId('dpi');
    const newDpi: DpiWashItem = {
      id: newDpiId,
      name: cleanName,
      washCount: normalizedCount,
      maxWashes: normalizedMax,
      lastWashIso: normalizedCount > 0 ? todayIso : '',
      maintenanceType: safeType,
      needsMaintenance: false,
    };
    const updatedChecklist = params.addToChecklist
      ? [
          ...state.checklist,
          {
            id: newGearId('chk'),
            label: cleanName,
            checked: false,
            linkedDpiIds: [newDpiId],
          },
        ]
      : state.checklist;
    return {
      ...state,
      checklist: updatedChecklist,
      dpiItems: [...state.dpiItems, newDpi],
    };
  }

  return {
    ...state,
    dpiItems: state.dpiItems.map((item) =>
      item.id === params.id
        ? {
            ...item,
            name: cleanName,
            maxWashes: normalizedMax,
            washCount: normalizedCount,
            lastWashIso: normalizedCount === 0 ? '' : item.lastWashIso,
            maintenanceType: safeType,
          }
        : item
    ),
  };
}

export function deleteDpiItem(state: GearTrackerState, id: string): GearTrackerState {
  return {
    ...state,
    checklist: state.checklist.map((chk) =>
      chk.linkedDpiIds.includes(id)
        ? { ...chk, linkedDpiIds: chk.linkedDpiIds.filter((d) => d !== id) }
        : chk
    ),
    dpiItems: state.dpiItems.filter((item) => item.id !== id),
  };
}
