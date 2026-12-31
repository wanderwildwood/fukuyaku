package com.wanderwildwood.fukuyaku.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import com.wanderwildwood.fukuyaku.data.Backup
import com.wanderwildwood.fukuyaku.data.BackupFiles
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.fukuyaku.R
import com.wanderwildwood.fukuyaku.Times
import com.wanderwildwood.fukuyaku.alarm.Notifier
import com.wanderwildwood.fukuyaku.alarm.Reminders
import com.wanderwildwood.fukuyaku.data.Settings
import com.wanderwildwood.fukuyaku.data.Store
import com.wanderwildwood.fukuyaku.glance.GlanceProvider
import kotlinx.coroutines.delay

private const val SCREEN = "screen"
private const val BACKUP = "backup"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val s = remember { Settings(context) }
    var v by remember { mutableIntStateOf(0) }
    var check by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        check++
        onPauseOrDispose { }
    }
    val problems = rememberProblems(check) { check++ }
    var pickSnooze by remember { mutableStateOf(false) }
    var pickAgain by remember { mutableStateOf(false) }
    // Which row's own page is up; empty for the first page.
    var part by rememberSaveable { mutableStateOf("") }
    fun up() {
        if (part.isEmpty()) onBack() else part = ""
    }
    BackHandler { up() }
    // What the last backup or restore did, in words along the foot. It stays until the next
    // press: on this panel a message on a timer could be gone before it had been read.
    var notice by remember { mutableStateOf<String?>(null) }

    val saveBackup = rememberLauncherForActivityResult(FilesCreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = BackupFiles.save(context, uri)
        notice = context.getString(if (ok) R.string.backup_saved else R.string.backup_not_saved)
    }
    val restoreBackup = rememberLauncherForActivityResult(FilesOpenDocument(writable = false)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val message = when (val r = BackupFiles.restore(context, uri)) {
            is BackupFiles.Result.Done -> context.getString(R.string.restore_done, r.medicines, r.doses)
            is BackupFiles.Result.Refused -> context.getString(
                when (r.kind) {
                    Backup.BackupException.Kind.NOT_A_BACKUP -> R.string.restore_not_ours
                    Backup.BackupException.Kind.NEWER -> R.string.restore_newer
                    Backup.BackupException.Kind.DAMAGED -> R.string.restore_damaged
                },
            )
            BackupFiles.Result.Unreadable -> context.getString(R.string.restore_unreadable)
        }
        notice = message
        v++
    }

    // Read again after every change; [v] is only here to make that happen.
    val snooze = remember(v) { s.snoozeMinutes }
    val again = remember(v) { s.againMinutes }
    val fullScreen = remember(v) { s.fullScreen }
    val glance = remember(v) { s.onLockScreen }
    // The switch only means something with Glance on the phone; left showing while on, so it can be turned off.
    val glanceHere = remember {
        context.packageManager.getLaunchIntentForPackage(GlanceProvider.READER) != null
    }
    val alarmClock = remember(v) { s.asAlarmClock }
    val testAt = remember(v, check) { s.testAt }
    // Once the test has rung, the row goes back to saying what it does.
    LaunchedEffect(testAt) {
        val wait = testAt - System.currentTimeMillis()
        if (testAt > 0 && wait > 0) {
            delay(wait + 1_000L)
            v++
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = {
                    TextMMD(
                        text = stringResource(
                            when (part) {
                                SCREEN -> R.string.settings_screen
                                BACKUP -> R.string.settings_backup_heading
                                else -> R.string.settings_title
                            },
                        ),
                    )
                },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back)) { up() } },
                actions = { if (part.isEmpty()) BarButton(Icons.Info, stringResource(R.string.cd_about), onAbout) },
            )
        },
        bottomBar = { notice?.let { NoticeLine(it) { notice = null } } },
    ) { padding ->
        key(part) {
            PagedColumn(modifier = Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 12.dp)) {
                item { Spacer(Modifier.height(4.dp)) }
                if (part.isEmpty()) problems.forEachIndexed { i, p -> item(key = "problem:$i") { ProblemCard(p) } }

                when (part) {
                    SCREEN -> {
                        item(key = "full") {
                            SwitchRow(stringResource(R.string.settings_full_screen), fullScreen) {
                                s.fullScreen = it
                                v++
                            }
                        }
                        item(key = "alarm_clock") {
                            SwitchRow(stringResource(R.string.settings_alarm_clock), alarmClock, note = stringResource(R.string.settings_alarm_clock_note)) {
                                s.asAlarmClock = it
                                Reminders.reschedule(context)
                                v++
                            }
                        }
                        if (glanceHere || glance) item(key = "glance") {
                            SwitchRow(stringResource(R.string.settings_glance), glance, note = stringResource(R.string.settings_glance_note)) {
                                s.onLockScreen = it
                                GlanceProvider.changed(context)
                                v++
                            }
                        }
                    }
                    BACKUP -> {
                        item(key = "backup") {
                            SettingRow(stringResource(R.string.settings_save_backup), stringResource(R.string.settings_save_backup_note)) {
                                runCatching { saveBackup.launch("medicine-backup-${java.time.LocalDate.now()}.json") }
                            }
                        }
                        item(key = "restore") {
                            ArmedRow(stringResource(R.string.settings_restore), stringResource(R.string.settings_restore_armed)) {
                                runCatching { restoreBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                            }
                        }
                        item(key = "clear") {
                            ArmedRow(stringResource(R.string.settings_clear_log), stringResource(R.string.settings_clear_log_armed)) {
                                Store.get(context).clearLog()
                                Reminders.sync(context)
                            }
                        }
                    }
                    else -> {
                        item(key = "snooze") {
                            OpenRow(stringResource(R.string.settings_snooze), minutes(context, snooze)) { pickSnooze = true }
                        }
                        item(key = "again") {
                            OpenRow(
                                stringResource(R.string.settings_again),
                                if (again <= 0) stringResource(R.string.settings_again_never) else stringResource(R.string.settings_again_after, minutes(context, again)),
                            ) { pickAgain = true }
                        }
                        item(key = "sound") {
                            OpenRow(stringResource(R.string.settings_sound), null) {
                                Notifier.channels(context)
                                runCatching {
                                    context.startActivity(
                                        Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                                            .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, Notifier.DOSES),
                                    )
                                }
                            }
                        }
                        item(key = "test") {
                            OpenRow(
                                stringResource(R.string.settings_test),
                                if (testAt > System.currentTimeMillis()) stringResource(R.string.settings_test_set, Times.time(context, testAt))
                                else stringResource(R.string.settings_test_note),
                                chevron = false,
                            ) {
                                Reminders.test(context)
                                v++
                            }
                        }
                        item(key = "screen") {
                            OpenRow(stringResource(R.string.settings_screen), stringResource(R.string.settings_screen_note)) { part = SCREEN }
                        }
                        if (DarkMode.ownSwitch(context)) item(key = "dark") {
                            SwitchRow(stringResource(R.string.settings_dark), DarkMode.on) {
                                DarkMode.set(context, it)
                            }
                        }
                        item(key = "backup_page") {
                            OpenRow(stringResource(R.string.settings_backup_heading), stringResource(R.string.settings_backup_note)) { part = BACKUP }
                        }
                    }
                }
            }
        }
    }

    if (pickSnooze) {
        OptionsDialog(
            title = stringResource(R.string.settings_snooze),
            options = listOf(5, 10, 15, 30).map { it to minutes(context, it) },
            chosen = snooze,
            onPick = {
                s.snoozeMinutes = it
                v++
            },
            onDismiss = { pickSnooze = false },
        )
    }
    if (pickAgain) {
        OptionsDialog(
            title = stringResource(R.string.settings_again),
            options = listOf(0 to stringResource(R.string.settings_again_never)) +
                listOf(15, 30, 60).map { it to context.getString(R.string.settings_again_after, minutes(context, it)) },
            chosen = again,
            onPick = {
                s.againMinutes = it
                v++
            },
            onDismiss = { pickAgain = false },
        )
    }
}

private fun minutes(context: android.content.Context, n: Int): String =
    context.resources.getQuantityString(R.plurals.minutes, n, n.toString())

/** A short thing to say along the foot, in plain words, until the next press. */
@Composable
internal fun NoticeLine(text: String, horizontal: androidx.compose.ui.unit.Dp = 20.dp, onSeen: () -> Unit) {
    LaunchedEffect(text) {
        NextPress.await()
        onSeen()
    }
    TextMMD(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeen)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = horizontal, vertical = 12.dp),
    )
}
