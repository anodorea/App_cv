package it.cvto.diario.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.cvto.diario.data.backup.BackupManager
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.StationPreset
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.CvDatabase
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.SECONDARY_TRIP_SEVERITY
import it.cvto.diario.data.db.ServiceBucket
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftGridCategory
import it.cvto.diario.data.db.ShiftStationEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.db.WalletCardEntity
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class AppThemeMode(val code: String, val label: String) {
    SYSTEM("SYSTEM", "Sistema"),
    LIGHT("LIGHT", "Chiaro"),
    DARK("DARK", "Scuro");

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code == code } ?: DARK
    }
}

enum class StatsPeriod(val label: String) {
    TOTAL("Totale"),
    YEAR("Anno"),
    MONTH("Mese")
}

data class AppSettings(
    val anchorDate: LocalDate = ShiftScheduleEngine.DEFAULT_ANCHOR_DATE,
    val showEarlyArrival: Boolean = true,
    val defaultRole: String = CvTorinoCatalog.defaultRoles.first(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val userName: String = "",
    val squadNumber: Int = ShiftScheduleEngine.DEFAULT_SQUAD_NUMBER,
    val onboardingCompleted: Boolean = false
)

data class NextShiftUi(
    val date: LocalDate,
    val kind: ShiftKind,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val savedShift: ShiftWithDetails?,
    val isInProgress: Boolean,
    val remainingMinutes: Long = 0L
)

data class UsageStatItem(
    val label: String,
    val count: Int
)

data class ShiftInterventionsBar(
    val dateIso: String,
    val stationLabel: String,
    val interventionCount: Int,
    val primaryBucket: ServiceBucket?,
    val secondaryBucket: ServiceBucket?
)

data class DetailedStatsUi(
    val totalActiveShifts: Int = 0,
    val yearShifts: Int = 0,
    val baseCount: Int = 0,
    val avanzataCount: Int = 0,
    val secondariCount: Int = 0,
    val unassignedOrAbsentCount: Int = 0,
    val totalInterventions: Int = 0,
    val avgInterventionsPerShift: Float = 0f,
    val avgBaseInterventions: Float = 0f,
    val avgAvanzataInterventions: Float = 0f,
    val shiftBars: List<ShiftInterventionsBar> = emptyList(),
    val callRosso: Int = 0,
    val callGiallo: Int = 0,
    val callVerde: Int = 0,
    val callBianco: Int = 0,
    val returnNero: Int = 0,
    val returnRosso: Int = 0,
    val returnGiallo: Int = 0,
    val returnVerde: Int = 0,
    val returnBianco: Int = 0,
    val baseEquipmentUsage: List<UsageStatItem> = emptyList(),
    val advancedEquipmentUsage: List<UsageStatItem> = emptyList(),
    val procedureUsage: List<UsageStatItem> = emptyList(),
    val pathologyClassUsage: List<UsageStatItem> = emptyList()
)

data class DiarioUiState(
    val settings: AppSettings = AppSettings(),
    val allShifts: List<ShiftWithDetails> = emptyList(),
    val shiftsByDate: Map<LocalDate, List<ShiftWithDetails>> = emptyMap(),
    val customEquipment: List<CustomEquipmentEntity> = emptyList(),
    val walletCards: List<WalletCardEntity> = emptyList(),
    val nextShift: NextShiftUi? = null,
    val stats: DetailedStatsUi = DetailedStatsUi()
)

class DiarioViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("diario_cv_prefs", Context.MODE_PRIVATE)
    private val dao = CvDatabase.getInstance(application).dao()

    private val _settings = MutableStateFlow(loadSettings())

    val uiState: StateFlow<DiarioUiState> = combine(
        _settings,
        dao.observeAllShiftsWithDetails(),
        dao.observeCustomEquipment(),
        dao.observeWalletCards()
    ) { settings, shifts, customEq, walletCards ->
        val today = LocalDate.now()
        val now = LocalDateTime.now()
        val byDate = shifts.groupBy { runCatching { LocalDate.parse(it.shift.dateIso) }.getOrElse { today } }
        val next = computeNextShift(now, settings, byDate)
        val stats = computeStatsForPeriod(
            shifts = shifts,
            customEquipment = customEq,
            period = StatsPeriod.YEAR,
            year = Year.from(today).value,
            yearMonth = YearMonth.from(today)
        )

        DiarioUiState(
            settings = settings,
            allShifts = shifts,
            shiftsByDate = byDate,
            customEquipment = customEq,
            walletCards = walletCards,
            nextShift = next,
            stats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiarioUiState(settings = _settings.value)
    )

    fun observeShift(shiftId: Long): Flow<ShiftWithDetails?> = dao.observeShiftWithDetails(shiftId)

    suspend fun getIntervention(id: Long): InterventionEntity? = dao.getInterventionById(id)

    fun openOrCreateScheduledShift(
        date: LocalDate,
        kind: ShiftKind,
        startTime: LocalTime,
        endTime: LocalTime,
        onReady: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val dateIso = date.toString()
            val existing = dao.findShiftByDateAndKind(dateIso, kind.code)
            if (existing != null) {
                onReady(existing.id)
                return@launch
            }
            val fmt = ShiftScheduleEngine.timeFormatter
            val initialStatus = if (date.isBefore(LocalDate.now()) && kind != ShiftKind.ASSISTENZA) {
                ShiftStatus.SALTATA.code
            } else if (date.isBefore(LocalDate.now())) {
                ShiftStatus.COMPLETATA.code
            } else {
                ShiftStatus.PROGRAMMATA.code
            }
            val newId = dao.insertShift(
                ShiftEntity(
                    dateIso = dateIso,
                    kind = kind.code,
                    startTime = startTime.format(fmt),
                    endTime = endTime.format(fmt),
                    role = _settings.value.defaultRole,
                    status = initialStatus
                )
            )
            onReady(newId)
        }
    }

    fun createShift(
        date: LocalDate,
        kind: ShiftKind,
        startTime: LocalTime,
        endTime: LocalTime,
        supportSquad: String = "",
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val fmt = ShiftScheduleEngine.timeFormatter
            val initialStatus = if (date.isBefore(LocalDate.now()) && kind != ShiftKind.ASSISTENZA) {
                ShiftStatus.SALTATA.code
            } else if (date.isBefore(LocalDate.now())) {
                ShiftStatus.COMPLETATA.code
            } else {
                ShiftStatus.PROGRAMMATA.code
            }
            val newId = dao.insertShift(
                ShiftEntity(
                    dateIso = date.toString(),
                    kind = kind.code,
                    startTime = startTime.format(fmt),
                    endTime = endTime.format(fmt),
                    role = _settings.value.defaultRole,
                    status = initialStatus,
                    supportSquad = supportSquad.trim()
                )
            )
            onCreated(newId)
        }
    }

    fun updateShift(shift: ShiftEntity) {
        viewModelScope.launch {
            dao.updateShift(shift)
        }
    }

    fun createAssistenza(
        date: LocalDate,
        eventName: String,
        postazione: String,
        startTime: LocalTime,
        endTime: LocalTime,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val fmt = ShiftScheduleEngine.timeFormatter
            val cleanEvent = eventName.trim()
            val cleanStation = postazione.trim().ifBlank { "MSB" }
            val initialStatus = if (date.isBefore(LocalDate.now())) {
                ShiftStatus.COMPLETATA.code
            } else {
                ShiftStatus.PROGRAMMATA.code
            }
            val newId = dao.insertShift(
                ShiftEntity(
                    dateIso = date.toString(),
                    kind = ShiftKind.ASSISTENZA.code,
                    startTime = startTime.format(fmt),
                    endTime = endTime.format(fmt),
                    role = _settings.value.defaultRole,
                    status = initialStatus,
                    supportSquad = cleanEvent
                )
            )
            dao.insertStation(
                ShiftStationEntity(
                    shiftId = newId,
                    stationCode = cleanStation,
                    vehicleType = VehicleType.ASSISTENZA.name,
                    location = cleanEvent.ifBlank { "Evento" },
                    sortOrder = 0
                )
            )
            onCreated(newId)
        }
    }

    fun updateAssistenzaStation(
        shift: ShiftEntity,
        existingStation: ShiftStationEntity?,
        postazione: String,
        eventName: String
    ) {
        viewModelScope.launch {
            val cleanEvent = eventName.trim()
            val cleanStation = postazione.trim().ifBlank { "MSB" }
            dao.updateShift(shift.copy(supportSquad = cleanEvent))
            if (existingStation != null) {
                dao.updateStation(
                    existingStation.copy(
                        stationCode = cleanStation,
                        vehicleType = VehicleType.ASSISTENZA.name,
                        location = cleanEvent.ifBlank { "Evento" }
                    )
                )
            } else {
                dao.insertStation(
                    ShiftStationEntity(
                        shiftId = shift.id,
                        stationCode = cleanStation,
                        vehicleType = VehicleType.ASSISTENZA.name,
                        location = cleanEvent.ifBlank { "Evento" },
                        sortOrder = 0
                    )
                )
            }
        }
    }

    fun deleteShift(shift: ShiftEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            dao.deleteShift(shift)
            onDeleted()
        }
    }

    fun markScheduledNightSkipped(
        date: LocalDate,
        kind: ShiftKind,
        startTime: LocalTime,
        endTime: LocalTime
    ) {
        viewModelScope.launch {
            val existing = dao.findShiftByDateAndKind(date.toString(), kind.code)
            if (existing != null) {
                dao.updateShift(existing.copy(status = ShiftStatus.SALTATA.code))
            } else {
                val fmt = ShiftScheduleEngine.timeFormatter
                dao.insertShift(
                    ShiftEntity(
                        dateIso = date.toString(),
                        kind = kind.code,
                        startTime = startTime.format(fmt),
                        endTime = endTime.format(fmt),
                        role = _settings.value.defaultRole,
                        status = ShiftStatus.SALTATA.code
                    )
                )
            }
        }
    }

    fun clearSkippedShift(shift: ShiftEntity, hasDetails: Boolean) {
        viewModelScope.launch {
            if (!hasDetails) {
                dao.deleteShift(shift)
            } else {
                val shiftDate = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull()
                val restoredStatus = if (shiftDate != null && shiftDate.isBefore(LocalDate.now())) {
                    ShiftStatus.COMPLETATA.code
                } else {
                    ShiftStatus.PROGRAMMATA.code
                }
                dao.updateShift(shift.copy(status = restoredStatus))
            }
        }
    }

    fun addPresetStation(
        shiftId: Long,
        preset: StationPreset,
        startTime: String,
        endTime: String,
        checklistDone: Boolean
    ) {
        addCustomStation(
            shiftId = shiftId,
            stationCode = preset.code,
            vehicleType = preset.vehicleType,
            location = preset.location,
            startTime = startTime,
            endTime = endTime,
            checklistDone = checklistDone
        )
    }

    fun addCustomStation(
        shiftId: Long,
        stationCode: String,
        vehicleType: VehicleType,
        location: String,
        startTime: String,
        endTime: String,
        checklistDone: Boolean
    ) {
        val cleanCode = stationCode.trim()
        if (cleanCode.isEmpty()) return
        viewModelScope.launch {
            if (dao.countStationByCode(shiftId, cleanCode) > 0) return@launch
            val order = dao.nextStationOrder(shiftId)
            dao.insertStation(
                ShiftStationEntity(
                    shiftId = shiftId,
                    stationCode = cleanCode,
                    vehicleType = vehicleType.name,
                    location = location.trim(),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    checklistDone = checklistDone,
                    sortOrder = order
                )
            )
            val shift = dao.getShiftById(shiftId)
            val shiftDate = shift?.dateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (shift != null &&
                shift.kind != ShiftKind.ASSISTENZA.code &&
                shiftDate != null &&
                shiftDate.isBefore(LocalDate.now()) &&
                shift.status != ShiftStatus.COMPLETATA.code
            ) {
                dao.updateShift(shift.copy(status = ShiftStatus.COMPLETATA.code))
            }
        }
    }

    fun toggleStationChecklist(station: ShiftStationEntity) {
        viewModelScope.launch {
            dao.updateStation(station.copy(checklistDone = !station.checklistDone))
        }
    }

    fun deleteStation(station: ShiftStationEntity) {
        viewModelScope.launch {
            dao.deleteStation(station)
            val shift = dao.getShiftById(station.shiftId)
            val shiftDate = shift?.dateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (shift != null &&
                shift.kind != ShiftKind.ASSISTENZA.code &&
                shiftDate != null &&
                shiftDate.isBefore(LocalDate.now()) &&
                dao.countStationsForShift(station.shiftId) == 0 &&
                shift.status != ShiftStatus.SALTATA.code
            ) {
                dao.updateShift(shift.copy(status = ShiftStatus.SALTATA.code))
            }
        }
    }

    fun saveIntervention(intervention: InterventionEntity, onSaved: () -> Unit) {
        viewModelScope.launch {
            if (intervention.id == 0L) {
                dao.insertIntervention(intervention)
            } else {
                dao.updateIntervention(intervention)
            }
            onSaved()
        }
    }

    fun deleteIntervention(intervention: InterventionEntity) {
        viewModelScope.launch {
            dao.deleteIntervention(intervention)
        }
    }

    fun addSecondaryTrip(shiftId: Long) {
        viewModelScope.launch {
            dao.insertIntervention(
                InterventionEntity(
                    shiftId = shiftId,
                    stationCode = "Secondari",
                    severity = SECONDARY_TRIP_SEVERITY
                )
            )
        }
    }

    fun addCustomEquipment(name: String, isAdvanced: Boolean) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            dao.insertCustomEquipment(CustomEquipmentEntity(name = clean, isAdvanced = isAdvanced))
        }
    }

    fun deleteCustomEquipment(item: CustomEquipmentEntity) {
        viewModelScope.launch {
            dao.deleteCustomEquipment(item)
        }
    }

    fun saveWalletCard(card: WalletCardEntity) {
        viewModelScope.launch {
            if (card.id == 0L) {
                dao.insertWalletCard(card)
            } else {
                dao.updateWalletCard(card)
            }
        }
    }

    fun deleteWalletCard(card: WalletCardEntity) {
        viewModelScope.launch {
            if (card.photoPath.isNotBlank()) {
                runCatching { File(card.photoPath).delete() }
            }
            dao.deleteWalletCard(card)
        }
    }

    fun updateAnchorDate(newAnchor: LocalDate) {
        prefs.edit().putString(KEY_ANCHOR_DATE, newAnchor.toString()).apply()
        _settings.value = _settings.value.copy(anchorDate = newAnchor)
    }

    fun updateShowEarlyArrival(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_EARLY, enabled).apply()
        _settings.value = _settings.value.copy(showEarlyArrival = enabled)
    }

    fun updateDefaultRole(role: String) {
        prefs.edit().putString(KEY_DEFAULT_ROLE, role).apply()
        _settings.value = _settings.value.copy(defaultRole = role)
    }

    fun updateThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.code).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun updateUserName(name: String) {
        val cleaned = name.trim()
        prefs.edit().putString(KEY_USER_NAME, cleaned).apply()
        _settings.value = _settings.value.copy(userName = cleaned)
    }

    fun updateSquadNumber(squad: Int) {
        val normalized = squad.coerceIn(1, 9)
        val newAnchor = ShiftScheduleEngine.anchorDateForSquad(normalized)
        prefs.edit()
            .putInt(KEY_SQUAD_NUMBER, normalized)
            .putString(KEY_ANCHOR_DATE, newAnchor.toString())
            .apply()
        _settings.value = _settings.value.copy(squadNumber = normalized, anchorDate = newAnchor)
    }

    fun completeOnboarding(userName: String, squadNumber: Int) {
        val cleaned = userName.trim()
        val normalized = squadNumber.coerceIn(1, 9)
        val newAnchor = ShiftScheduleEngine.anchorDateForSquad(normalized)
        prefs.edit()
            .putString(KEY_USER_NAME, cleaned)
            .putInt(KEY_SQUAD_NUMBER, normalized)
            .putString(KEY_ANCHOR_DATE, newAnchor.toString())
            .putBoolean(KEY_ONBOARDING_COMPLETED, true)
            .apply()
        _settings.value = _settings.value.copy(
            userName = cleaned,
            squadNumber = normalized,
            anchorDate = newAnchor,
            onboardingCompleted = true
        )
    }

    suspend fun exportBackupJson(): String {
        val settings = _settings.value
        val shifts = dao.getAllShiftsForBackup()
        val eq = dao.getAllCustomEquipmentForBackup()
        val wallet = dao.getAllWalletCardsForBackup()
        return BackupManager.exportToJson(
            anchorDateIso = settings.anchorDate.toString(),
            showEarlyArrival = settings.showEarlyArrival,
            defaultRole = settings.defaultRole,
            userName = settings.userName,
            squadNumber = settings.squadNumber,
            themeMode = settings.themeMode.code,
            shifts = shifts,
            customEquipment = eq,
            walletCards = wallet
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = runCatching {
        val payload = BackupManager.decodeFromJson(rawJson)
        val models = BackupManager.toRoomModels(payload)
        dao.replaceAllFromBackup(models.shifts, models.customEquipment, models.walletCards)

        val parsedAnchor = runCatching { LocalDate.parse(payload.anchorDateIso) }
            .getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val squad = if (payload.squadNumber in 1..9 && payload.version >= 3) {
            payload.squadNumber
        } else {
            ShiftScheduleEngine.squadNumberForAnchor(parsedAnchor)
        }
        val effectiveAnchor = ShiftScheduleEngine.anchorDateForSquad(squad)
        val restoredUser = payload.userName.trim()
        val restoredTheme = if (payload.version >= 3) {
            AppThemeMode.fromCode(payload.themeMode)
        } else {
            _settings.value.themeMode
        }
        prefs.edit()
            .putString(KEY_ANCHOR_DATE, effectiveAnchor.toString())
            .putInt(KEY_SQUAD_NUMBER, squad)
            .putString(KEY_USER_NAME, restoredUser)
            .putString(KEY_THEME_MODE, restoredTheme.code)
            .putBoolean(KEY_SHOW_EARLY, payload.showEarlyArrival)
            .putString(KEY_DEFAULT_ROLE, payload.defaultRole)
            .putBoolean(KEY_ONBOARDING_COMPLETED, true)
            .apply()
        _settings.value = AppSettings(
            anchorDate = effectiveAnchor,
            showEarlyArrival = payload.showEarlyArrival,
            defaultRole = payload.defaultRole.ifBlank { CvTorinoCatalog.defaultRoles.first() },
            themeMode = restoredTheme,
            userName = restoredUser,
            squadNumber = squad,
            onboardingCompleted = true
        )
        models.shifts.size
    }

    private fun loadSettings(): AppSettings {
        val anchorStr = prefs.getString(KEY_ANCHOR_DATE, null)
        val anchor = runCatching {
            if (anchorStr != null) LocalDate.parse(anchorStr) else ShiftScheduleEngine.DEFAULT_ANCHOR_DATE
        }.getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val showEarly = prefs.getBoolean(KEY_SHOW_EARLY, true)
        val role = prefs.getString(KEY_DEFAULT_ROLE, CvTorinoCatalog.defaultRoles.first())
            ?: CvTorinoCatalog.defaultRoles.first()
        val themeMode = AppThemeMode.fromCode(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.code))
        val userName = prefs.getString(KEY_USER_NAME, "")?.trim().orEmpty()
        val squadNumber = prefs.getInt(KEY_SQUAD_NUMBER, ShiftScheduleEngine.squadNumberForAnchor(anchor))
            .coerceIn(1, 9)
        val effectiveAnchor = ShiftScheduleEngine.anchorDateForSquad(squadNumber)
        val onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false) ||
            prefs.contains(KEY_SQUAD_NUMBER) ||
            prefs.contains(KEY_USER_NAME)
        return AppSettings(
            anchorDate = effectiveAnchor,
            showEarlyArrival = showEarly,
            defaultRole = role,
            themeMode = themeMode,
            userName = userName,
            squadNumber = squadNumber,
            onboardingCompleted = onboardingCompleted
        )
    }

    private fun computeNextShift(
        now: LocalDateTime,
        settings: AppSettings,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): NextShiftUi? {
        val today = now.toLocalDate()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

        for (offset in -1L..45L) {
            val date = today.plusDays(offset)
            val savedForDay = byDate[date].orEmpty()
            val candidates = mutableListOf<NextShiftUi>()

            savedForDay.filter { it.shift.status != ShiftStatus.SALTATA.code && !it.isAssistenza }.forEach { saved ->
                val start = runCatching { LocalTime.parse(saved.shift.startTime, timeFmt) }
                    .getOrElse { LocalTime.of(20, 0) }
                val end = runCatching { LocalTime.parse(saved.shift.endTime, timeFmt) }
                    .getOrElse { LocalTime.of(6, 0) }
                val active = isShiftActiveAt(date, start, end, now)
                val endDt = shiftEndDateTime(date, start, end)
                val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                candidates.add(
                    NextShiftUi(
                        date = date,
                        kind = ShiftKind.fromCode(saved.shift.kind),
                        startTime = start,
                        endTime = end,
                        savedShift = saved,
                        isInProgress = active,
                        remainingMinutes = remaining
                    )
                )
            }

            val autoNight = ShiftScheduleEngine.scheduledNightForDate(date, settings.anchorDate)
            if (autoNight != null) {
                val alreadyHandled = savedForDay.any { it.shift.kind == autoNight.kind.code }
                if (!alreadyHandled) {
                    val active = isShiftActiveAt(date, autoNight.startTime, autoNight.endTime, now)
                    val endDt = shiftEndDateTime(date, autoNight.startTime, autoNight.endTime)
                    val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                    candidates.add(
                        NextShiftUi(
                            date = date,
                            kind = autoNight.kind,
                            startTime = autoNight.startTime,
                            endTime = autoNight.endTime,
                            savedShift = null,
                            isInProgress = active,
                            remainingMinutes = remaining
                        )
                    )
                }
            }

            val valid = candidates
                .filter { cand ->
                    val endDateTime = shiftEndDateTime(cand.date, cand.startTime, cand.endTime)
                    endDateTime.isAfter(now)
                }
                .minByOrNull { it.date.atTime(it.startTime) }

            if (valid != null) return valid
        }
        return null
    }

    private fun isShiftActiveAt(
        date: LocalDate,
        start: LocalTime,
        end: LocalTime,
        now: LocalDateTime
    ): Boolean {
        val startDt = date.atTime(start)
        val endDt = shiftEndDateTime(date, start, end)
        return !now.isBefore(startDt) && now.isBefore(endDt)
    }

    private fun shiftEndDateTime(date: LocalDate, start: LocalTime, end: LocalTime): LocalDateTime {
        val endDate = if (end.isAfter(start)) date else date.plusDays(1)
        return endDate.atTime(end)
    }

    companion object {
        private const val KEY_ANCHOR_DATE = "anchor_date_iso"
        private const val KEY_SHOW_EARLY = "show_early_arrival"
        private const val KEY_DEFAULT_ROLE = "default_role"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_SQUAD_NUMBER = "squad_number"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

        fun computeStatsForPeriod(
            shifts: List<ShiftWithDetails>,
            customEquipment: List<CustomEquipmentEntity>,
            period: StatsPeriod,
            year: Int,
            yearMonth: YearMonth
        ): DetailedStatsUi {
            val today = LocalDate.now()
            val currentYear = Year.from(today).value

            val periodShifts = shifts.filter { bundle ->
                val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: return@filter false
                when (period) {
                    StatsPeriod.TOTAL -> true
                    StatsPeriod.YEAR -> d.year == year
                    StatsPeriod.MONTH -> YearMonth.from(d) == yearMonth
                }
            }

            val guardiePeriod = periodShifts.filterNot { it.isAssistenza }
            val activeShifts = guardiePeriod.filter { it.shift.status != ShiftStatus.SALTATA.code }
            val yearShifts = shifts.filter { it.shift.status != ShiftStatus.SALTATA.code && !it.isAssistenza }.count {
                val d = runCatching { LocalDate.parse(it.shift.dateIso) }.getOrNull()
                d != null && d.year == currentYear && !d.isAfter(today)
            }

            val baseCount = activeShifts.count { it.primaryStatBucket == ServiceBucket.BASE }
            val avanzataCount = activeShifts.count { it.primaryStatBucket == ServiceBucket.AVANZATA }
            val secondariCount = activeShifts.count { it.primaryStatBucket == ServiceBucket.SECONDARI }
            val unassignedOrAbsentCount = guardiePeriod.count {
                it.gridCategory == ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT
            }

            val allInterventions = activeShifts.flatMap { it.interventions }.filterNot { it.isSecondaryTrip }
            val customAdvNames = customEquipment.filter { it.isAdvanced }.map { it.name }.toSet()

            val baseEquipmentCounts = linkedMapOf<String, Int>()
            val advEquipmentCounts = linkedMapOf<String, Int>()
            val procedureCounts = linkedMapOf<String, Int>()
            val classCounts = linkedMapOf<String, Int>()

            allInterventions.forEach { iv ->
                iv.equipmentCsv.split(",").filter { it.isNotBlank() }.forEach { key ->
                    val name = CvTorinoCatalog.equipmentNameForKey(key)
                    if (CvTorinoCatalog.isAdvancedEquipmentKey(key, customAdvNames)) {
                        advEquipmentCounts[name] = (advEquipmentCounts[name] ?: 0) + 1
                    } else {
                        baseEquipmentCounts[name] = (baseEquipmentCounts[name] ?: 0) + 1
                    }
                }
                iv.proceduresCsv.split(",").filter { it.isNotBlank() }.forEach { code ->
                    val label = Codici118Catalog.findProcedure(code)?.let { "${it.code} — ${it.label}" } ?: code
                    procedureCounts[label] = (procedureCounts[label] ?: 0) + 1
                }
                if (iv.presumedClassCode.isNotBlank()) {
                    val clsLabel = Codici118Catalog.findClass(iv.presumedClassCode)?.let { "${it.code} — ${it.label}" }
                        ?: iv.presumedClassCode
                    classCounts[clsLabel] = (classCounts[clsLabel] ?: 0) + 1
                }
            }

            val emergencyShifts = activeShifts.filter {
                it.primaryStatBucket == ServiceBucket.BASE || it.primaryStatBucket == ServiceBucket.AVANZATA
            }
            val baseShifts = activeShifts.filter { it.primaryStatBucket == ServiceBucket.BASE }
            val avanzataShifts = activeShifts.filter { it.primaryStatBucket == ServiceBucket.AVANZATA }

            val avgInterventionsPerShift = if (emergencyShifts.isNotEmpty()) {
                allInterventions.size.toFloat() / emergencyShifts.size.toFloat()
            } else {
                0f
            }
            val avgBaseInterventions = if (baseShifts.isNotEmpty()) {
                baseShifts.sumOf { it.emergencyInterventions.size }.toFloat() / baseShifts.size.toFloat()
            } else {
                0f
            }
            val avgAvanzataInterventions = if (avanzataShifts.isNotEmpty()) {
                avanzataShifts.sumOf { it.emergencyInterventions.size }.toFloat() / avanzataShifts.size.toFloat()
            } else {
                0f
            }
            val shiftBars = emergencyShifts
                .sortedWith(compareBy({ it.shift.dateIso }, { it.shift.id }))
                .map { bundle ->
                    val buckets = bundle.serviceBuckets.filter {
                        it == ServiceBucket.BASE || it == ServiceBucket.AVANZATA
                    }
                    val stLabel = bundle.orderedStations
                        .filter { it.vehicleType != VehicleType.SECONDARI.name }
                        .joinToString("/") { it.stationCode.ifBlank { it.vehicleType } }
                        .ifBlank { "—" }
                    ShiftInterventionsBar(
                        dateIso = bundle.shift.dateIso,
                        stationLabel = stLabel,
                        interventionCount = bundle.emergencyInterventions.size,
                        primaryBucket = buckets.firstOrNull(),
                        secondaryBucket = buckets.getOrNull(1)
                    )
                }

            return DetailedStatsUi(
                totalActiveShifts = activeShifts.size,
                yearShifts = yearShifts,
                baseCount = baseCount,
                avanzataCount = avanzataCount,
                secondariCount = secondariCount,
                unassignedOrAbsentCount = unassignedOrAbsentCount,
                totalInterventions = allInterventions.size,
                avgInterventionsPerShift = avgInterventionsPerShift,
                avgBaseInterventions = avgBaseInterventions,
                avgAvanzataInterventions = avgAvanzataInterventions,
                shiftBars = shiftBars,
                callRosso = allInterventions.count { SeverityCode.fromCode(it.severity) == SeverityCode.ROSSO },
                callGiallo = allInterventions.count { SeverityCode.fromCode(it.severity) == SeverityCode.GIALLO },
                callVerde = allInterventions.count { SeverityCode.fromCode(it.severity) == SeverityCode.VERDE },
                callBianco = allInterventions.count { SeverityCode.fromCode(it.severity) == SeverityCode.BIANCO },
                returnNero = allInterventions.count { ReturnOutcomeCode.fromCode(it.returnOutcome) == ReturnOutcomeCode.NERO },
                returnRosso = allInterventions.count { ReturnOutcomeCode.fromCode(it.returnOutcome) == ReturnOutcomeCode.ROSSO },
                returnGiallo = allInterventions.count { ReturnOutcomeCode.fromCode(it.returnOutcome) == ReturnOutcomeCode.GIALLO },
                returnVerde = allInterventions.count { ReturnOutcomeCode.fromCode(it.returnOutcome) == ReturnOutcomeCode.VERDE },
                returnBianco = allInterventions.count { ReturnOutcomeCode.fromCode(it.returnOutcome) == ReturnOutcomeCode.BIANCO },
                baseEquipmentUsage = baseEquipmentCounts.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { UsageStatItem(it.key, it.value) },
                advancedEquipmentUsage = advEquipmentCounts.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { UsageStatItem(it.key, it.value) },
                procedureUsage = procedureCounts.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { UsageStatItem(it.key, it.value) },
                pathologyClassUsage = classCounts.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { UsageStatItem(it.key, it.value) }
            )
        }
    }
}
