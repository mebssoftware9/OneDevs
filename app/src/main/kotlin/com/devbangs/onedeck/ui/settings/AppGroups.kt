package com.devbangs.onedeck.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devbangs.onedeck.BuildConfig
import com.devbangs.onedeck.R
import com.devbangs.onedeck.settings.AppLanguage
import com.devbangs.onedeck.settings.AppLocale
import com.devbangs.onedeck.settings.AppTheme
import com.devbangs.onedeck.settings.ThemeStore

/**
 * The menus' language and the theme. The language here is the app's own
 * words; the board's language is chosen with the voice, because a family can
 * read the menus in one language while their child talks in another.
 */
@Composable
fun AppSettingsGroup(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var open by remember { mutableStateOf<String?>(null) }
    var language by remember { mutableStateOf(AppLocale.current(context)) }
    SettingsGroup(title = stringResource(R.string.settings_app), modifier = modifier) {
        SettingsRow(
            label = stringResource(R.string.settings_language),
            value = language.flag + "  " + if (language == AppLanguage.System) {
                stringResource(R.string.settings_language_system)
            } else {
                language.label
            },
            expanded = open == "language",
            onClick = { open = if (open == "language") null else "language" },
            icon = R.drawable.ic_translate,
            detail = {
                AppLanguage.entries.forEach { choice ->
                    SettingsChoice(
                        label = if (choice == AppLanguage.System) {
                            stringResource(R.string.settings_language_system)
                        } else {
                            choice.label
                        },
                        selected = choice == language,
                        leading = choice.flag,
                        onClick = {
                            AppLocale.set(context, choice)
                            language = choice
                            // Below 13 a locale is only read when a context is
                            // built, so nothing on screen changes until the
                            // activity is. The platform handles it from 13 up.
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                (context as? android.app.Activity)?.recreate()
                            }
                        },
                    )
                }
            },
        )
        SettingsRow(
            label = stringResource(R.string.settings_theme),
            value = stringResource(ThemeStore.current.label),
            expanded = open == "theme",
            onClick = { open = if (open == "theme") null else "theme" },
            icon = R.drawable.ic_moon,
            detail = {
                AppTheme.entries.forEach { choice ->
                    SettingsChoice(
                        label = stringResource(choice.label),
                        selected = choice == ThemeStore.current,
                        onClick = { ThemeStore.set(context, choice) },
                    )
                }
            },
        )
    }
}

private val AppTheme.label: Int
    get() = when (this) {
        AppTheme.System -> R.string.theme_system
        AppTheme.Light -> R.string.theme_light
        AppTheme.Dark -> R.string.theme_dark
    }

/**
 * What the app does with what is said through it, the version, and
 * third-party notices.
 *
 * The notices are not a courtesy. The symbols are CC BY-SA and ask to be
 * credited wherever they are shown, the OFL requires the font's notice to
 * travel with it, and MIT requires its own in all copies.
 */
@Composable
fun AboutGroup(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val notices = remember {
        runCatching {
            context.assets.open("licenses.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
    SettingsGroup(title = stringResource(R.string.settings_about), modifier = modifier) {
        SettingsRow(
            label = stringResource(R.string.about_privacy),
            caption = stringResource(R.string.about_privacy_body),
            icon = R.drawable.ic_shield_check,
        )
        SettingsRow(
            label = stringResource(R.string.about_version),
            value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            readOnly = true,
            icon = R.drawable.ic_info,
        )
        SettingsRow(
            label = stringResource(R.string.about_licenses),
            expanded = open,
            onClick = { open = !open },
            icon = R.drawable.ic_scroll,
            detail = {
                Text(
                    text = notices,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            },
        )
    }
}
