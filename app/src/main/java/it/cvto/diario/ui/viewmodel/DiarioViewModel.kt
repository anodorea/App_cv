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
import it.cvto.diario.data.catalog.VolontarioRole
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
import it.cvto.diario.data.gear.DpiWashItem
import it.cvto.diario.data.gear.GearChecklistItem
import it.cvto.diario.data.gear.GearMaintenanceType
import it.cvto.diario.data.gear.GearTrackerState
import it.cvto.diario.data.gear.GearTrackerStore
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.notifications.ShiftReminderManager
import it.cvto.diario.notifications.WalletExpiryReminderManager
import it.cvto.diario.widget.NextShiftWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class AppThemeMode(val code: String, val label: String) {
    SYSTEM("SYSTEM", "Sistema"),
    LIGHT("LIGHT", "Chiaro"),
    DARK("DARK", "Scuro");

    private fun computeNextAssistenza(
        now: LocalDateTime,
        shifts: List<ShiftWithDetails>
    ): NextAssistenzaUi? {
        val timeFmt = ShiftScheduleEngine.timeFormatter
        var best: NextAssistenzaUi? = null
        var bestStart: LocalDateTime? = null

        for (bundle in shifts) {
            if (!bundle.isAssistenza || bundle.shift.status == ShiftStatus.SALTATA.code) continue
            val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: continue
            val start = runCatching { LocalTime.parse(bundle.shift.startTime, timeFmt) }
                .getOrElse { LocalTime.of(8, 0) }
            val end = runCatching { LocalTime.parse(bundle.shift.endTime, timeFmt) }
                .getOrElse { LocalTime.of(18, 0) }
            val startDt = d.atTime(start)
            val endDt = NextShiftResolver.shiftEndDateTime(d, start, end)
            if (!endDt.isAfter(now)) continue

            if (bestStart == null || startDt.isBefore(bestStart)) {
                val active = NextShiftResolver.isShiftActiveAt(d, start, end, now)
                val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                bestStart = startDt
                best = NextAssistenzaUi(
                    shiftId = bundle.shift.id,
                    date = d,
                    startTime = start,
                    endTime = end,
                    eventName = bundle.eventName.ifBlank { "Assistenza sanitaria" },
                    location = bundle.eventLocation,
                    stationCode = bundle.orderedStations.firstOrNull()?.stationCode.orEmpty(),
                    isInProgress = active,
                    remainingMinutes = remaining
                )
            }
        }
        return best
    }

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

enum class HomeSummaryPeriod(val code: String, val label: String) {
    TOTAL("TOTAL", "Totale"),
    LAST_YEAR("LAST_YEAR", "Ultimo anno"),
    LAST_MONTH("LAST_MONTH", "Ultimo mese");

    fun startDate(today: LocalDate): LocalDate? = when (this) {
        TOTAL -> null
        LAST_YEAR -> today.minusYears(1).plusDays(1)
        LAST_MONTH -> today.minusMonths(1).plusDays(1)
    }

    private fun computeNextAssistenza(
        now: LocalDateTime,
        shifts: List<ShiftWithDetails>
    ): NextAssistenzaUi? {
        val timeFmt = ShiftScheduleEngine.timeFormatter
        var best: NextAssistenzaUi? = null
        var bestStart: LocalDateTime? = null

        for (bundle in shifts) {
            if (!bundle.isAssistenza || bundle.shift.status == ShiftStatus.SALTATA.code) continue
            val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: continue
            val start = runCatching { LocalTime.parse(bundle.shift.startTime, timeFmt) }
                .getOrElse { LocalTime.of(8, 0) }
            val end = runCatching { LocalTime.parse(bundle.shift.endTime, timeFmt) }
                .getOrElse { LocalTime.of(18, 0) }
            val startDt = d.atTime(start)
            val endDt = NextShiftResolver.shiftEndDateTime(d, start, end)
            if (!endDt.isAfter(now)) continue

            if (bestStart == null || startDt.isBefore(bestStart)) {
                val active = NextShiftResolver.isShiftActiveAt(d, start, end, now)
                val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                bestStart = startDt
                best = NextAssistenzaUi(
                    shiftId = bundle.shift.id,
                    date = d,
                    startTime = start,
                    endTime = end,
                    eventName = bundle.eventName.ifBlank { "Assistenza sanitaria" },
                    location = bundle.eventLocation,
                    stationCode = bundle.orderedStations.firstOrNull()?.stationCode.orEmpty(),
                    isInProgress = active,
                    remainingMinutes = remaining
                )
            }
        }
        return best
    }

    companion object {
        fun fromCode(code: String?): HomeSummaryPeriod =
            entries.firstOrNull { it.code == code } ?: TOTAL
    }
}

data class AppSettings(
    val anchorDate: LocalDate = ShiftScheduleEngine.DEFAULT_ANCHOR_DATE,
    val showEarlyArrival: Boolean = true,
    val defaultRole: String = VolontarioRole.MILITE.code,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val userName: String = "",
    val squadNumber: Int = ShiftScheduleEngine.DEFAULT_SQUAD_NUMBER,
    val onboardingCompleted: Boolean = false,
    val preShiftNotifyEnabled: Boolean = false,
    val preShiftNotifyMinutes: Int = NextShiftResolver.DEFAULT_PRE_SHIFT_MINUTES,
    val tppExtraHours: Int = 0,
    val tppStartDateIso: String = "",
    val expiryNotifyEnabled: Boolean = false,
    val expiryNotifyDays: Int = WalletExpiryReminderManager.DEFAULT_LEAD_DAYS,
    val homeSummaryPeriod: HomeSummaryPeriod = HomeSummaryPeriod.TOTAL
)

data class TppProgressUi(
    val completedMinutesFromShifts: Long = 0L,
    val countedShifts: Int = 0,
    val extraHours: Int = 0,
    val targetHours: Int = 100
) {
    val totalMinutes: Long
        get() = (completedMinutesFromShifts + extraHours.toLong() * 60L).coerceAtLeast(0L)

    val totalHoursFormatted: String
        get() {
            val h = totalMinutes / 60L
            val m = totalMinutes % 60L
            return if (m > 0L) "${h}h ${m}m" else "${h}h"
        }

    val progressFraction: Float
        get() = (totalMinutes.toFloat() / (targetHours * 60f)).coerceIn(0f, 1f)

    val remainingMinutes: Long
        get() = (targetHours.toLong() * 60L - totalMinutes).coerceAtLeast(0L)

    val isCompleted: Boolean
        get() = totalMinutes >= targetHours.toLong() * 60L
}

data class NextShiftUi(
    val date: LocalDate,
    val kind: ShiftKind,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val savedShift: ShiftWithDetails?,
    val isInProgress: Boolean,
    val remainingMinutes: Long = 0L
)

data class NextAssistenzaUi(
    val shiftId: Long,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val eventName: String,
    val location: String,
    val stationCode: String,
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
    val gearState: GearTrackerState = GearTrackerStore.defaultState(),
    val currentDate: LocalDate = LocalDate.now(),
    val nextShift: NextShiftUi? = null,
    val nextAssistenza: NextAssistenzaUi? = null,
    val stats: DetailedStatsUi = DetailedStatsUi(),
    val tppProgress: TppProgressUi = TppProgressUi()
)

private data class ScheduleTriggerPrefs(
    val squadNumber: Int,
    val preShiftNotifyEnabled: Boolean,
    val preShiftNotifyMinutes: Int
)

private data class ExpiryTriggerPrefs(
    val enabled: Boolean,
    val leadDays: Int
)

private data class BaseStateBundle(
    val settings: AppSettings,
    val shifts: List<ShiftWithDetails>,
    val byDate: Map<LocalDate, List<ShiftWithDetails>>,
    val customEq: List<CustomEquipmentEntity>,
    val walletCards: List<WalletCardEntity>,
    val gearState: GearTrackerState,
    val computedDate: LocalDate,
    val stats: DetailedStatsUi,
    val tppProgress: TppProgressUi
)

class DiarioViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(NextShiftResolver.PREFS_NAME, Context.MODE_PRIVATE)
    private val dao = CvDatabase.getInstance(application).dao()

    private val _settings = MutableStateFlow(loadSettings())
    private val _gearState = MutableStateFlow(GearTrackerStore.load(prefs))

    @Volatile
    private var lastNextShiftHint: NextShiftUi? = null

    @Volatile
    private var lastNextAssistenzaHint: NextAssistenzaUi? = null

    private val clockFlow: Flow<LocalDateTime> = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            val nextHint = lastNextShiftHint
            val nextAssHint = lastNextAssistenzaHint
            val nearMinute = (nextHint != null && (nextHint.isInProgress ||
                ChronoUnit.MINUTES.between(now, nextHint.date.atTime(nextHint.startTime)) in 0L..120L)) ||
                (nextAssHint != null && (nextAssHint.isInProgress ||
                    ChronoUnit.MINUTES.between(now, nextAssHint.date.atTime(nextAssHint.startTime)) in 0L..120L))
            val sleepMillis = if (nearMinute) {
                val msToNextMin = 60_000L - (System.currentTimeMillis() % 60_000L)
                msToNextMin.coerceIn(1_000L, 60_000L)
            } else {
                val midnight = now.toLocalDate().plusDays(1).atTime(0, 0, 5)
                val msToMidnight = ChronoUnit.MILLIS.between(now, midnight).coerceAtLeast(1_000L)
                minOf(15L * 60_000L, msToMidnight)
            }
            delay(sleepMillis)
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val triggerPrefs = _settings
                .map { s ->
                    ScheduleTriggerPrefs(
                        squadNumber = s.squadNumber,
                        preShiftNotifyEnabled = s.preShiftNotifyEnabled,
                        preShiftNotifyMinutes = s.preShiftNotifyMinutes
                    )
                }
                .distinctUntilChanged()

            combine(triggerPrefs, dao.observeAllShiftsWithDetails()) { tp, shifts ->
                tp to shifts
            }.collectLatest { (tp, shifts) ->
                val ctx = getApplication<Application>()
                ShiftReminderManager.reschedule(
                    context = ctx,
                    enabled = tp.preShiftNotifyEnabled,
                    leadMinutes = tp.preShiftNotifyMinutes,
                    squadNumber = tp.squadNumber,
                    shifts = shifts
                )
                NextShiftWidgetProvider.updateAll(
                    context = ctx,
                    squadNumber = tp.squadNumber,
                    shifts = shifts
                )
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            val expiryPrefs = _settings
                .map { s -> ExpiryTriggerPrefs(s.expiryNotifyEnabled, s.expiryNotifyDays) }
                .distinctUntilChanged()

            combine(expiryPrefs, dao.observeWalletCards()) { ep, cards ->
                ep to cards
            }.collectLatest { (ep, cards) ->
                WalletExpiryReminderManager.reschedule(
                    context = getApplication(),
                    enabled = ep.enabled,
                    leadDays = ep.leadDays,
                    cards = cards
                )
            }
        }
    }

    private val baseDataFlow: Flow<BaseStateBundle> = combine(
        _settings,
        combine(
            dao.observeAllShiftsWithDetails(),
            dao.observeCustomEquipment(),
            dao.observeWalletCards(),
            ::Triple
        ),
        _gearState
    ) { settings, dbTuple, gearState ->
        val (shifts, customEq, walletCards) = dbTuple
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val byDate = shifts.groupBy { runCatching { LocalDate.parse(it.shift.dateIso) }.getOrElse { today } }
        val stats = computeStatsForHomePeriod(
            shifts = shifts,
            customEquipment = customEq,
            period = settings.homeSummaryPeriod,
            today = today
        )
        val tppProgress = computeTppProgress(
            shifts = shifts,
            extraHours = settings.tppExtraHours,
            startDateIso = settings.tppStartDateIso,
            now = now
        )
        BaseStateBundle(
            settings = settings,
            shifts = shifts,
            byDate = byDate,
            customEq = customEq,
            walletCards = walletCards,
            gearState = gearState,
            computedDate = today,
            stats = stats,
            tppProgress = tppProgress
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<DiarioUiState> = combine(
        baseDataFlow,
        clockFlow
    ) { base, now ->
        val today = now.toLocalDate()
        val next = computeNextShift(now, base.settings, base.byDate)
        val nextAssistenza = computeNextAssistenza(now, base.shifts)
        lastNextShiftHint = next
        lastNextAssistenzaHint = nextAssistenza
        val effectiveStats = if (today == base.computedDate) {
            base.stats
        } else {
            computeStatsForHomePeriod(
                shifts = base.shifts,
                customEquipment = base.customEq,
                period = base.settings.homeSummaryPeriod,
                today = today
            )
        }
        val effectiveTpp = computeTppProgress(
            shifts = base.shifts,
            extraHours = base.settings.tppExtraHours,
            startDateIso = base.settings.tppStartDateIso,
            now = now
        )

        DiarioUiState(
            settings = base.settings,
            allShifts = base.shifts,
            shiftsByDate = base.byDate,
            customEquipment = base.customEq,
            walletCards = base.walletCards,
            gearState = base.gearState,
            currentDate = today,
            nextShift = next,
            nextAssistenza = nextAssistenza,
            stats = effectiveStats,
            tppProgress = effectiveTpp
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiarioUiState(settings = _settings.value, gearState = _gearState.value)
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
        location: String = "",
        postazione: String,
        startTime: LocalTime,
        endTime: LocalTime,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val fmt = ShiftScheduleEngine.timeFormatter
            val cleanEvent = eventName.trim()
            val cleanLocation = location.trim()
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
                    location = cleanLocation,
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
        eventName: String,
        location: String = ""
    ) {
        viewModelScope.launch {
            val cleanEvent = eventName.trim()
            val cleanLocation = location.trim()
            val cleanStation = postazione.trim().ifBlank { "MSB" }
            dao.updateShift(shift.copy(supportSquad = cleanEvent))
            if (existingStation != null) {
                dao.updateStation(
                    existingStation.copy(
                        stationCode = cleanStation,
                        vehicleType = VehicleType.ASSISTENZA.name,
                        location = cleanLocation
                    )
                )
            } else {
                dao.insertStation(
                    ShiftStationEntity(
                        shiftId = shift.id,
                        stationCode = cleanStation,
                        vehicleType = VehicleType.ASSISTENZA.name,
                        location = cleanLocation,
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

    private fun addCustomStation(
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

    fun saveWalletCard(card: WalletCardEntity) {
        viewModelScope.launch {
            if (card.id == 0L) {
                dao.insertWalletCard(card)
            } else {
                val previous = dao.getWalletCardById(card.id)
                dao.updateWalletCard(card)
                val oldPath = previous?.photoPath.orEmpty()
                if (oldPath.isNotBlank() && oldPath != card.photoPath) {
                    withContext(Dispatchers.IO) {
                        runCatching { File(oldPath).delete() }
                    }
                }
            }
        }
    }

    fun deleteWalletCard(card: WalletCardEntity) {
        viewModelScope.launch {
            if (card.photoPath.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching { File(card.photoPath).delete() }
                }
            }
            dao.deleteWalletCard(card)
        }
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
        val normalized = ShiftScheduleEngine.normalizeSquadNumber(squad)
        val newAnchor = ShiftScheduleEngine.anchorDateForSquad(normalized)
        prefs.edit()
            .putInt(KEY_SQUAD_NUMBER, normalized)
            .putString(KEY_ANCHOR_DATE, newAnchor.toString())
            .apply()
        _settings.value = _settings.value.copy(squadNumber = normalized, anchorDate = newAnchor)
    }

    fun updateHomeSummaryPeriod(period: HomeSummaryPeriod) {
        prefs.edit().putString(KEY_HOME_SUMMARY_PERIOD, period.code).apply()
        _settings.value = _settings.value.copy(homeSummaryPeriod = period)
    }

    fun updatePreShiftNotifications(
        enabled: Boolean,
        minutesBefore: Int = _settings.value.preShiftNotifyMinutes
    ) {
        val normalizedMinutes = minutesBefore.coerceIn(15, 720)
        prefs.edit()
            .putBoolean(NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_ENABLED, enabled)
            .putInt(NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_MINUTES, normalizedMinutes)
            .apply()
        _settings.value = _settings.value.copy(
            preShiftNotifyEnabled = enabled,
            preShiftNotifyMinutes = normalizedMinutes
        )
    }

    fun updateUserRole(role: VolontarioRole) {
        prefs.edit().putString(KEY_DEFAULT_ROLE, role.code).apply()
        _settings.value = _settings.value.copy(defaultRole = role.code)
    }

    fun updateTppConfig(extraHours: Int, startDateIso: String) {
        val normalizedHours = extraHours.coerceIn(0, 200)
        val cleanStart = startDateIso.trim().let { raw ->
            if (raw.isBlank()) ""
            else runCatching { LocalDate.parse(raw).toString() }.getOrDefault("")
        }
        prefs.edit()
            .putInt(KEY_TPP_EXTRA_HOURS, normalizedHours)
            .putString(KEY_TPP_START_DATE_ISO, cleanStart)
            .apply()
        _settings.value = _settings.value.copy(
            tppExtraHours = normalizedHours,
            tppStartDateIso = cleanStart
        )
    }

    fun updateExpiryNotifications(
        enabled: Boolean,
        daysBefore: Int = _settings.value.expiryNotifyDays
    ) {
        val normalizedDays = daysBefore.coerceIn(1, 180)
        prefs.edit()
            .putBoolean(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_ENABLED, enabled)
            .putInt(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_DAYS, normalizedDays)
            .apply()
        _settings.value = _settings.value.copy(
            expiryNotifyEnabled = enabled,
            expiryNotifyDays = normalizedDays
        )
    }

    private fun updateGearState(transform: (GearTrackerState) -> GearTrackerState) {
        val next = transform(_gearState.value)
        GearTrackerStore.save(prefs, next)
        _gearState.value = next
    }

    fun toggleGearChecklistItem(id: String) {
        updateGearState { current ->
            current.copy(
                checklist = current.checklist.map { item ->
                    if (item.id == id) item.copy(checked = !item.checked) else item
                }
            )
        }
    }

    fun resetGearChecklist(markUsedForMaintenance: Boolean = false) {
        updateGearState { current ->
            val usedLinkedIds = if (markUsedForMaintenance) {
                current.checklist
                    .asSequence()
                    .filter { it.checked }
                    .flatMap { it.linkedDpiIds.asSequence() }
                    .toSet()
            } else {
                emptySet()
            }
            current.copy(
                checklist = current.checklist.map { it.copy(checked = false) },
                dpiItems = if (usedLinkedIds.isEmpty()) {
                    current.dpiItems
                } else {
                    current.dpiItems.map { item ->
                        if (item.id in usedLinkedIds) item.copy(needsMaintenance = true) else item
                    }
                }
            )
        }
    }

    fun saveGearChecklistItem(id: String?, label: String, linkedDpiIds: List<String>) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        updateGearState { current ->
            val validDpiIds = current.dpiItems.map { it.id }.toSet()
            val sanitizedLinks = linkedDpiIds.distinct().filter { it in validDpiIds }
            if (id == null) {
                current.copy(
                    checklist = current.checklist + GearChecklistItem(
                        id = GearTrackerStore.newId("chk"),
                        label = clean,
                        checked = false,
                        linkedDpiIds = sanitizedLinks
                    )
                )
            } else {
                current.copy(
                    checklist = current.checklist.map { item ->
                        if (item.id == id) {
                            item.copy(label = clean, linkedDpiIds = sanitizedLinks)
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun deleteGearChecklistItem(id: String) {
        updateGearState { current ->
            current.copy(checklist = current.checklist.filterNot { it.id == id })
        }
    }

    fun incrementDpiWash(id: String) {
        val todayIso = LocalDate.now().toString()
        updateGearState { current ->
            current.copy(
                dpiItems = current.dpiItems.map { item ->
                    if (item.id == id) {
                        item.copy(
                            washCount = (item.washCount + 1).coerceAtMost(999),
                            lastWashIso = todayIso,
                            needsMaintenance = false
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun decrementDpiWash(id: String) {
        updateGearState { current ->
            current.copy(
                dpiItems = current.dpiItems.map { item ->
                    if (item.id == id) {
                        val nextCount = (item.washCount - 1).coerceAtLeast(0)
                        item.copy(
                            washCount = nextCount,
                            lastWashIso = if (nextCount == 0) "" else item.lastWashIso
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun toggleDpiNeedsMaintenance(id: String) {
        updateGearState { current ->
            current.copy(
                dpiItems = current.dpiItems.map { item ->
                    if (item.id == id) item.copy(needsMaintenance = !item.needsMaintenance) else item
                }
            )
        }
    }

    fun saveDpiItem(
        id: String?,
        name: String,
        maxWashes: Int,
        washCount: Int,
        maintenanceType: String,
        addToChecklist: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val normalizedMax = maxWashes.coerceIn(1, 500)
        val normalizedCount = washCount.coerceIn(0, 999)
        val safeType = GearMaintenanceType.fromCode(maintenanceType).code
        updateGearState { current ->
            if (id == null) {
                val newDpiId = GearTrackerStore.newId("dpi")
                val newDpi = DpiWashItem(
                    id = newDpiId,
                    name = cleanName,
                    washCount = normalizedCount,
                    maxWashes = normalizedMax,
                    lastWashIso = if (normalizedCount > 0) LocalDate.now().toString() else "",
                    maintenanceType = safeType,
                    needsMaintenance = false
                )
                val updatedChecklist = if (addToChecklist) {
                    current.checklist + GearChecklistItem(
                        id = GearTrackerStore.newId("chk"),
                        label = cleanName,
                        checked = false,
                        linkedDpiIds = listOf(newDpiId)
                    )
                } else {
                    current.checklist
                }
                current.copy(
                    checklist = updatedChecklist,
                    dpiItems = current.dpiItems + newDpi
                )
            } else {
                current.copy(
                    dpiItems = current.dpiItems.map { item ->
                        if (item.id == id) {
                            item.copy(
                                name = cleanName,
                                maxWashes = normalizedMax,
                                washCount = normalizedCount,
                                lastWashIso = if (normalizedCount == 0) "" else item.lastWashIso,
                                maintenanceType = safeType
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun deleteDpiItem(id: String) {
        updateGearState { current ->
            current.copy(
                checklist = current.checklist.map { chk ->
                    if (id in chk.linkedDpiIds) {
                        chk.copy(linkedDpiIds = chk.linkedDpiIds.filterNot { it == id })
                    } else {
                        chk
                    }
                },
                dpiItems = current.dpiItems.filterNot { it.id == id }
            )
        }
    }

    fun completeOnboarding(userName: String, squadNumber: Int) {
        val cleaned = userName.trim()
        val normalized = ShiftScheduleEngine.normalizeSquadNumber(squadNumber)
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
            preShiftNotifyEnabled = settings.preShiftNotifyEnabled,
            preShiftNotifyMinutes = settings.preShiftNotifyMinutes,
            tppExtraHours = settings.tppExtraHours,
            tppStartDateIso = settings.tppStartDateIso,
            expiryNotifyEnabled = settings.expiryNotifyEnabled,
            expiryNotifyDays = settings.expiryNotifyDays,
            homeSummaryPeriod = settings.homeSummaryPeriod.code,
            shifts = shifts,
            customEquipment = eq,
            walletCards = wallet,
            gearTracker = _gearState.value
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = runCatching {
        val payload = BackupManager.decodeFromJson(rawJson)
        val models = BackupManager.toRoomModels(payload)
        dao.replaceAllFromBackup(models.shifts, models.customEquipment, models.walletCards)

        val parsedAnchor = runCatching { LocalDate.parse(payload.anchorDateIso) }
            .getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val squad = if (
            (payload.squadNumber in 1..9 || payload.squadNumber == ShiftScheduleEngine.SATURDAY_SQUAD_NUMBER) &&
            payload.version >= 3
        ) {
            ShiftScheduleEngine.normalizeSquadNumber(payload.squadNumber)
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
        val restoredNotifyEnabled = payload.preShiftNotifyEnabled
        val restoredNotifyMinutes = payload.preShiftNotifyMinutes.coerceIn(15, 720)
        val restoredRole = VolontarioRole.fromCode(payload.defaultRole).code
        val restoredTppHours = payload.tppExtraHours.coerceIn(0, 200)
        val restoredTppStart = payload.tppStartDateIso.trim().let { raw ->
            if (raw.isBlank()) "" else runCatching { LocalDate.parse(raw).toString() }.getOrDefault("")
        }
        val restoredExpiryEnabled = payload.expiryNotifyEnabled
        val restoredExpiryDays = payload.expiryNotifyDays.coerceIn(1, 180)
        val restoredHomePeriod = if (payload.version >= 3) {
            HomeSummaryPeriod.fromCode(payload.homeSummaryPeriod)
        } else {
            HomeSummaryPeriod.TOTAL
        }
        prefs.edit()
            .putString(KEY_ANCHOR_DATE, effectiveAnchor.toString())
            .putInt(KEY_SQUAD_NUMBER, squad)
            .putString(KEY_USER_NAME, restoredUser)
            .putString(KEY_THEME_MODE, restoredTheme.code)
            .putBoolean(KEY_SHOW_EARLY, payload.showEarlyArrival)
            .putString(KEY_DEFAULT_ROLE, restoredRole)
            .putBoolean(KEY_ONBOARDING_COMPLETED, true)
            .putBoolean(NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_ENABLED, restoredNotifyEnabled)
            .putInt(NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_MINUTES, restoredNotifyMinutes)
            .putInt(KEY_TPP_EXTRA_HOURS, restoredTppHours)
            .putString(KEY_TPP_START_DATE_ISO, restoredTppStart)
            .putBoolean(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_ENABLED, restoredExpiryEnabled)
            .putInt(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_DAYS, restoredExpiryDays)
            .putString(KEY_HOME_SUMMARY_PERIOD, restoredHomePeriod.code)
            .apply()
        _settings.value = AppSettings(
            anchorDate = effectiveAnchor,
            showEarlyArrival = payload.showEarlyArrival,
            defaultRole = restoredRole,
            themeMode = restoredTheme,
            userName = restoredUser,
            squadNumber = squad,
            onboardingCompleted = true,
            preShiftNotifyEnabled = restoredNotifyEnabled,
            preShiftNotifyMinutes = restoredNotifyMinutes,
            tppExtraHours = restoredTppHours,
            tppStartDateIso = restoredTppStart,
            expiryNotifyEnabled = restoredExpiryEnabled,
            expiryNotifyDays = restoredExpiryDays,
            homeSummaryPeriod = restoredHomePeriod
        )
        payload.gearTracker?.let { restoredGear ->
            val normalized = GearTrackerStore.normalize(restoredGear)
            GearTrackerStore.save(prefs, normalized)
            _gearState.value = normalized
        }
        models.shifts.size
    }

    private fun loadSettings(): AppSettings {
        val anchorStr = prefs.getString(KEY_ANCHOR_DATE, null)
        val anchor = runCatching {
            if (anchorStr != null) LocalDate.parse(anchorStr) else ShiftScheduleEngine.DEFAULT_ANCHOR_DATE
        }.getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val showEarly = prefs.getBoolean(KEY_SHOW_EARLY, true)
        val role = VolontarioRole.fromCode(
            prefs.getString(KEY_DEFAULT_ROLE, VolontarioRole.MILITE.code)
        ).code
        val themeMode = AppThemeMode.fromCode(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.code))
        val userName = prefs.getString(KEY_USER_NAME, "")?.trim().orEmpty()
        val squadNumber = ShiftScheduleEngine.normalizeSquadNumber(
            prefs.getInt(KEY_SQUAD_NUMBER, ShiftScheduleEngine.squadNumberForAnchor(anchor))
        )
        val effectiveAnchor = ShiftScheduleEngine.anchorDateForSquad(squadNumber)
        val onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false) ||
            prefs.contains(KEY_SQUAD_NUMBER) ||
            prefs.contains(KEY_USER_NAME)
        val notifyEnabled = prefs.getBoolean(NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_ENABLED, false)
        val notifyMinutes = prefs.getInt(
            NextShiftResolver.KEY_PRE_SHIFT_NOTIFY_MINUTES,
            NextShiftResolver.DEFAULT_PRE_SHIFT_MINUTES
        ).coerceIn(15, 720)
        val tppExtraHours = prefs.getInt(KEY_TPP_EXTRA_HOURS, 0).coerceIn(0, 200)
        val tppStartDateIso = prefs.getString(KEY_TPP_START_DATE_ISO, "")?.trim().orEmpty()
        val expiryEnabled = prefs.getBoolean(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_ENABLED, false)
        val expiryDays = prefs.getInt(
            WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_DAYS,
            WalletExpiryReminderManager.DEFAULT_LEAD_DAYS
        ).coerceIn(1, 180)
        val homeSummaryPeriod = HomeSummaryPeriod.fromCode(
            prefs.getString(KEY_HOME_SUMMARY_PERIOD, HomeSummaryPeriod.TOTAL.code)
        )
        return AppSettings(
            anchorDate = effectiveAnchor,
            showEarlyArrival = showEarly,
            defaultRole = role,
            themeMode = themeMode,
            userName = userName,
            squadNumber = squadNumber,
            onboardingCompleted = onboardingCompleted,
            preShiftNotifyEnabled = notifyEnabled,
            preShiftNotifyMinutes = notifyMinutes,
            tppExtraHours = tppExtraHours,
            tppStartDateIso = tppStartDateIso,
            expiryNotifyEnabled = expiryEnabled,
            expiryNotifyDays = expiryDays,
            homeSummaryPeriod = homeSummaryPeriod
        )
    }

    private fun computeNextShift(
        now: LocalDateTime,
        settings: AppSettings,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): NextShiftUi? {
        val resolved = NextShiftResolver.resolveCurrentOrNext(
            now = now,
            squadNumber = settings.squadNumber,
            byDate = byDate
        ) ?: return null
        return NextShiftUi(
            date = resolved.date,
            kind = resolved.kind,
            startTime = resolved.startTime,
            endTime = resolved.endTime,
            savedShift = resolved.savedShift,
            isInProgress = resolved.isInProgress,
            remainingMinutes = resolved.remainingMinutes
        )
    }

    private fun computeNextAssistenza(
        now: LocalDateTime,
        shifts: List<ShiftWithDetails>
    ): NextAssistenzaUi? {
        val timeFmt = ShiftScheduleEngine.timeFormatter
        var best: NextAssistenzaUi? = null
        var bestStart: LocalDateTime? = null

        for (bundle in shifts) {
            if (!bundle.isAssistenza || bundle.shift.status == ShiftStatus.SALTATA.code) continue
            val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: continue
            val start = runCatching { LocalTime.parse(bundle.shift.startTime, timeFmt) }
                .getOrElse { LocalTime.of(8, 0) }
            val end = runCatching { LocalTime.parse(bundle.shift.endTime, timeFmt) }
                .getOrElse { LocalTime.of(18, 0) }
            val startDt = d.atTime(start)
            val endDt = NextShiftResolver.shiftEndDateTime(d, start, end)
            if (!endDt.isAfter(now)) continue

            if (bestStart == null || startDt.isBefore(bestStart)) {
                val active = NextShiftResolver.isShiftActiveAt(d, start, end, now)
                val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                bestStart = startDt
                best = NextAssistenzaUi(
                    shiftId = bundle.shift.id,
                    date = d,
                    startTime = start,
                    endTime = end,
                    eventName = bundle.eventName.ifBlank { "Assistenza sanitaria" },
                    location = bundle.eventLocation,
                    stationCode = bundle.orderedStations.firstOrNull()?.stationCode.orEmpty(),
                    isInProgress = active,
                    remainingMinutes = remaining
                )
            }
        }
        return best
    }

    companion object {
        private const val KEY_ANCHOR_DATE = NextShiftResolver.KEY_ANCHOR_DATE
        private const val KEY_SHOW_EARLY = "show_early_arrival"
        private const val KEY_DEFAULT_ROLE = "default_role"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_SQUAD_NUMBER = NextShiftResolver.KEY_SQUAD_NUMBER
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_TPP_EXTRA_HOURS = "tpp_extra_hours"
        private const val KEY_TPP_START_DATE_ISO = "tpp_start_date_iso"
        private const val KEY_HOME_SUMMARY_PERIOD = "home_summary_period"

        fun computeTppProgress(
            shifts: List<ShiftWithDetails>,
            extraHours: Int,
            startDateIso: String,
            now: LocalDateTime = LocalDateTime.now()
        ): TppProgressUi {
            val today = now.toLocalDate()
            val startFilter = startDateIso.takeIf { it.isNotBlank() }?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            }
            var totalShiftMinutes = 0L
            var counted = 0
            val timeFmt = ShiftScheduleEngine.timeFormatter
            for (bundle in shifts) {
                if (bundle.isAssistenza || bundle.shift.status == ShiftStatus.SALTATA.code) continue
                val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: continue
                if (d.isAfter(today)) continue
                if (startFilter != null && d.isBefore(startFilter)) continue
                val start = runCatching { LocalTime.parse(bundle.shift.startTime, timeFmt) }.getOrNull() ?: continue
                val end = runCatching { LocalTime.parse(bundle.shift.endTime, timeFmt) }.getOrNull() ?: continue
                val endDt = NextShiftResolver.shiftEndDateTime(d, start, end)
                if (endDt.isAfter(now) && bundle.shift.status != ShiftStatus.COMPLETATA.code) continue
                val mins = ChronoUnit.MINUTES.between(d.atTime(start), endDt).coerceAtLeast(0L)
                totalShiftMinutes += mins
                counted++
            }
            return TppProgressUi(
                completedMinutesFromShifts = totalShiftMinutes,
                countedShifts = counted,
                extraHours = extraHours.coerceIn(0, 200),
                targetHours = 100
            )
        }

        fun computeStatsForHomePeriod(
            shifts: List<ShiftWithDetails>,
            customEquipment: List<CustomEquipmentEntity>,
            period: HomeSummaryPeriod,
            today: LocalDate = LocalDate.now()
        ): DetailedStatsUi {
            val startDate = period.startDate(today)
            val periodShifts = if (startDate == null) {
                shifts
            } else {
                shifts.filter { bundle ->
                    val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull()
                        ?: return@filter false
                    !d.isBefore(startDate) && !d.isAfter(today)
                }
            }
            return computeStatsFromFilteredShifts(
                periodShifts = periodShifts,
                allShifts = shifts,
                customEquipment = customEquipment,
                today = today
            )
        }

        fun computeStatsForPeriod(
            shifts: List<ShiftWithDetails>,
            customEquipment: List<CustomEquipmentEntity>,
            period: StatsPeriod,
            year: Int,
            yearMonth: YearMonth,
            today: LocalDate = LocalDate.now()
        ): DetailedStatsUi {
            val periodShifts = shifts.filter { bundle ->
                val d = runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull() ?: return@filter false
                when (period) {
                    StatsPeriod.TOTAL -> true
                    StatsPeriod.YEAR -> d.year == year
                    StatsPeriod.MONTH -> YearMonth.from(d) == yearMonth
                }
            }
            return computeStatsFromFilteredShifts(
                periodShifts = periodShifts,
                allShifts = shifts,
                customEquipment = customEquipment,
                today = today
            )
        }

        private fun computeStatsFromFilteredShifts(
            periodShifts: List<ShiftWithDetails>,
            allShifts: List<ShiftWithDetails>,
            customEquipment: List<CustomEquipmentEntity>,
            today: LocalDate
        ): DetailedStatsUi {
            val currentYear = Year.from(today).value

            val guardiePeriod = periodShifts.filterNot { it.isAssistenza }
            val activeShifts = guardiePeriod.filter { it.shift.status != ShiftStatus.SALTATA.code }
            val yearShifts = allShifts.filter { it.shift.status != ShiftStatus.SALTATA.code && !it.isAssistenza }.count {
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
