package uz.sakina.notify

import androidx.compose.ui.graphics.toArgb
import uz.sakina.appicon.AppIcons
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.ui.theme.ThemeCatalog

/**
 * The colour Android tints a notification's moon with: the colour of the chosen app icon (dark or light tile
 * alike), so notifications match the icon on the home screen. Each icon's moon is its theme's light-mode accent;
 * the system adjusts it for contrast when the shade is dark.
 */
suspend fun SettingsRepository.notificationColor(): Int =
    ThemeCatalog.byKey(AppIcons.byKey(current().appIcon).theme).light.primary.toArgb()
