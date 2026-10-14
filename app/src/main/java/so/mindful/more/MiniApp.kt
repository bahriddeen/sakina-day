package so.mindful.more

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonElement

enum class MiniAppSection { TOOLS, APP }

/** The live line on a mini-app's card, e.g. "1 204 left · 3 of 5 today", and an optional 0..1 ring. */
data class MiniAppStatus(val progress: Float?, @param:StringRes val text: Int, val args: List<Any> = emptyList())

/**
 * One entry of the More hub. A mini-app owns its screens ([screens]), data and notifications; the hub only lists
 * it. Adding one is a new class bound `@IntoSet` in its Hilt module, with no changes to navigation or the bottom bar.
 */
interface MiniApp {
    /** Stable id, also used to open the mini-app from a notification. */
    val id: String
    val order: Int
    val section: MiniAppSection get() = MiniAppSection.TOOLS
    @get:StringRes val title: Int
    @get:StringRes val description: Int
    val icon: ImageVector
    /** Type-safe route of the mini-app's first screen. */
    val route: Any

    fun status(): Flow<MiniAppStatus?> = flowOf(null)

    /** The screen for "<id>/<path>" (a tile, a share, a notification); null opens [route]. */
    fun deepLink(path: String): Any? = null

    /** Adds the mini-app's screens to the app's navigation graph. */
    fun NavGraphBuilder.screens(nav: NavController) {}
}

/** Process-level hooks for a mini-app (bound `@IntoSet`). */
interface MiniAppLifecycle {
    /** On app start: create notification channels and the like. Must be quick. */
    fun onCreate() {}

    /** After app start, boot, an app update or a clock change: re-arm alarms, catch up on missed deadlines. */
    suspend fun restore() {}
}

/** A mini-app's part of the JSON backup, stored under [key] (bound `@IntoSet`). */
interface MiniAppBackup {
    val key: String
    suspend fun export(): JsonElement
    fun isValid(data: JsonElement): Boolean
    /** Replaces the mini-app's data with [data]; null clears it. Runs inside the import transaction. */
    suspend fun restore(data: JsonElement?)
    /** After the import transaction committed, e.g. to re-arm reminders. */
    suspend fun afterRestore() {}
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MiniAppsEntryPoint {
    fun miniApps(): Set<@JvmSuppressWildcards MiniApp>
    fun settings(): so.mindful.data.settings.SettingsRepository
}
