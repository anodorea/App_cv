package it.cvto.diario.navigation

sealed class AppRoute(val route: String) {
    data object Onboarding : AppRoute("onboarding")
    data object Home : AppRoute("home")
    data object Calendar : AppRoute("calendar")
    data object Stats : AppRoute("stats")
    data object Wallet : AppRoute("wallet")
    data object Settings : AppRoute("settings")
    data object Profile : AppRoute("profile")
    data object Tpp : AppRoute("tpp")
    data object GearTracker : AppRoute("gear_tracker")
    data object Info : AppRoute("info")
    data object CodiciReference : AppRoute("codici_reference")

    data object ShiftDetail : AppRoute("shift/{shiftId}") {
        fun build(shiftId: Long): String = "shift/$shiftId"
    }

    data object InterventionForm : AppRoute("intervention/{shiftId}?interventionId={interventionId}") {
        fun buildNew(shiftId: Long): String = "intervention/$shiftId?interventionId=-1"
        fun buildEdit(shiftId: Long, interventionId: Long): String =
            "intervention/$shiftId?interventionId=$interventionId"
    }
}
