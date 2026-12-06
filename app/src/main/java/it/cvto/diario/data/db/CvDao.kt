package it.cvto.diario.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CvDao {

    @Transaction
    @Query("SELECT * FROM shifts ORDER BY dateIso DESC, startTime DESC, id DESC")
    fun observeAllShiftsWithDetails(): Flow<List<ShiftWithDetails>>

    @Transaction
    @Query("SELECT * FROM shifts WHERE id = :shiftId")
    fun observeShiftWithDetails(shiftId: Long): Flow<ShiftWithDetails?>

    @Query("SELECT * FROM shifts WHERE dateIso = :dateIso AND kind = :kind LIMIT 1")
    suspend fun findShiftByDateAndKind(dateIso: String, kind: String): ShiftEntity?

    @Query("SELECT * FROM shifts WHERE id = :id LIMIT 1")
    suspend fun getShiftById(id: Long): ShiftEntity?

    @Insert
    suspend fun insertShift(shift: ShiftEntity): Long

    @Update
    suspend fun updateShift(shift: ShiftEntity)

    @Delete
    suspend fun deleteShift(shift: ShiftEntity)

    @Query("SELECT COUNT(*) FROM shift_stations WHERE shiftId = :shiftId")
    suspend fun countStationsForShift(shiftId: Long): Int

    @Query("SELECT COUNT(*) FROM shift_stations WHERE shiftId = :shiftId AND UPPER(TRIM(stationCode)) = UPPER(TRIM(:stationCode))")
    suspend fun countStationByCode(shiftId: Long, stationCode: String): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM shift_stations WHERE shiftId = :shiftId")
    suspend fun nextStationOrder(shiftId: Long): Int

    @Insert
    suspend fun insertStation(station: ShiftStationEntity): Long

    @Update
    suspend fun updateStation(station: ShiftStationEntity)

    @Delete
    suspend fun deleteStation(station: ShiftStationEntity)

    @Query("SELECT * FROM interventions WHERE id = :id LIMIT 1")
    suspend fun getInterventionById(id: Long): InterventionEntity?

    @Insert
    suspend fun insertIntervention(intervention: InterventionEntity): Long

    @Update
    suspend fun updateIntervention(intervention: InterventionEntity)

    @Delete
    suspend fun deleteIntervention(intervention: InterventionEntity)

    @Query("SELECT * FROM custom_equipment ORDER BY name ASC")
    fun observeCustomEquipment(): Flow<List<CustomEquipmentEntity>>

    @Insert
    suspend fun insertCustomEquipment(item: CustomEquipmentEntity): Long

    @Delete
    suspend fun deleteCustomEquipment(item: CustomEquipmentEntity)

    @Query("SELECT * FROM wallet_cards ORDER BY category ASC, title ASC")
    fun observeWalletCards(): Flow<List<WalletCardEntity>>

    @Query("SELECT * FROM wallet_cards WHERE id = :id LIMIT 1")
    suspend fun getWalletCardById(id: Long): WalletCardEntity?

    @Insert
    suspend fun insertWalletCard(card: WalletCardEntity): Long

    @Update
    suspend fun updateWalletCard(card: WalletCardEntity)

    @Delete
    suspend fun deleteWalletCard(card: WalletCardEntity)

    @Transaction
    @Query("SELECT * FROM shifts ORDER BY dateIso ASC, id ASC")
    suspend fun getAllShiftsForBackup(): List<ShiftWithDetails>

    @Query("SELECT * FROM custom_equipment ORDER BY id ASC")
    suspend fun getAllCustomEquipmentForBackup(): List<CustomEquipmentEntity>

    @Query("SELECT * FROM wallet_cards ORDER BY id ASC")
    suspend fun getAllWalletCardsForBackup(): List<WalletCardEntity>

    @Query("DELETE FROM shifts")
    suspend fun deleteAllShifts()

    @Query("DELETE FROM custom_equipment")
    suspend fun deleteAllCustomEquipment()

    @Query("DELETE FROM wallet_cards")
    suspend fun deleteAllWalletCards()

    @Transaction
    suspend fun replaceAllFromBackup(
        shifts: List<ShiftWithDetails>,
        equipment: List<CustomEquipmentEntity>,
        walletCards: List<WalletCardEntity>
    ) {
        deleteAllShifts()
        deleteAllCustomEquipment()
        deleteAllWalletCards()

        equipment.forEach { item ->
            insertCustomEquipment(item.copy(id = 0L))
        }

        walletCards.forEach { card ->
            insertWalletCard(card.copy(id = 0L))
        }

        shifts.forEach { bundle ->
            val newShiftId = insertShift(bundle.shift.copy(id = 0L))
            bundle.orderedStations.forEachIndexed { index, station ->
                insertStation(
                    station.copy(
                        id = 0L,
                        shiftId = newShiftId,
                        sortOrder = index
                    )
                )
            }
            bundle.orderedInterventions.forEach { intervention ->
                insertIntervention(
                    intervention.copy(
                        id = 0L,
                        shiftId = newShiftId
                    )
                )
            }
        }
    }
}
