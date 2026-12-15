import Dexie, { type Table } from 'dexie';
import type {
  CustomEquipmentEntity,
  InterventionEntity,
  ShiftEntity,
  ShiftStationEntity,
  WalletCardEntity,
} from '../models.ts';

export interface MetaRecord {
  key: 'settings' | 'gearTracker' | 'backupReminder';
  value: unknown;
}

export class DiarioCvDatabase extends Dexie {
  shifts!: Table<ShiftEntity, number>;
  shiftStations!: Table<ShiftStationEntity, number>;
  interventions!: Table<InterventionEntity, number>;
  customEquipment!: Table<CustomEquipmentEntity, number>;
  walletCards!: Table<WalletCardEntity, number>;
  meta!: Table<MetaRecord, MetaRecord['key']>;

  constructor() {
    super('diario_cv_torino_db');
    this.version(1).stores({
      shifts: '++id, dateIso, kind, status, [dateIso+kind]',
      shiftStations: '++id, shiftId, stationCode, sortOrder',
      interventions: '++id, shiftId, stationCode, severity',
      customEquipment: '++id, name',
      walletCards: '++id, category, title, expiryDateIso',
      meta: 'key',
    });
  }
}

export const db = new DiarioCvDatabase();
