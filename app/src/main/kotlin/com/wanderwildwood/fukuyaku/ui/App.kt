package com.wanderwildwood.fukuyaku.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.fukuyaku.R

/**
 * The whole app: three tabs (today, the medicines, the log), with a medicine's page and the
 * settings and the log's summary opening over them. A medicine being edited is [NEW] when it is a new one.
 */
@Composable
fun MedicineApp(opening: Long?, onOpened: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var summary by rememberSaveable { mutableStateOf(false) }

    // Where a refill notice or a calendar event asked to go while a medicine's page was open:
    // that page is left first, as Back leaves it (saved, or asked about when it cannot be),
    // so what was typed there is not lost. [leaves] counts the asks.
    var waiting by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaves by rememberSaveable { mutableIntStateOf(0) }
    fun go(target: Long) {
        if (target == LIST) {
            editing = null
            tab = 1
        } else {
            editing = target
        }
    }

    // A medicine deleted since its notice or calendar event was made opens the list instead of
    // an empty page that would save as a new medicine.
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(opening) {
        if (opening != null) {
            settings = false
            summary = false
            val target = if (com.wanderwildwood.fukuyaku.data.Store.get(context).medicine(opening) != null) opening else LIST
            val open = editing
            if (open != null && open != target) {
                waiting = target
                leaves++
            } else {
                go(target)
            }
            onOpened()
        }
    }

    val edit = editing
    when {
        edit != null -> EditScreen(
            id = edit,
            onDone = {
                val next = waiting
                waiting = null
                if (next != null) go(next) else editing = null
            },
            leave = leaves,
        )
        settings -> SettingsScreen(onBack = { settings = false }, onAbout = { about = true })
        summary -> SummaryScreen(onBack = { summary = false })
        else -> {
            BackHandler(enabled = tab != 0) { tab = 0 }
            MainScreen(
                tab = tab,
                onTab = { tab = it },
                onEdit = { editing = it },
                onSettings = { settings = true },
                onSummary = { summary = true },
            )
        }
    }
    if (about) AboutDialog(onDismiss = { about = false })

    // Said once, on the first start: what this is not. About carries the same words for good.
    val appSettings = remember { com.wanderwildwood.fukuyaku.data.Settings(context) }
    var firstRun by rememberSaveable { mutableStateOf(!appSettings.disclaimerSeen) }
    if (firstRun) {
        EInkDialog(onDismiss = {}) {
            TextMMD(
                text = stringResource(R.string.first_run_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            // The words scroll and the button stays: in a wide or large phone font they are taller than
            // the screen, and this page has no other way out.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                TextMMD(
                    text = stringResource(R.string.about_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 10.dp),
                )
                TextMMD(
                    text = stringResource(R.string.about_privacy_short),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            ButtonMMD(
                onClick = { appSettings.disclaimerSeen = true; firstRun = false },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(62.dp),
            ) { TextMMD(text = stringResource(R.string.first_run_ok), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

const val NEW = 0L

/** Not a medicine: the list of medicines, opened when the one asked for is gone. */
private const val LIST = -1L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    tab: Int,
    onTab: (Int) -> Unit,
    onEdit: (Long) -> Unit,
    onSettings: () -> Unit,
    onSummary: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = { TextMMD(text = stringResource(R.string.app_name)) },
                actions = {
                    BarButton(Icons.Settings, stringResource(R.string.cd_settings), onSettings)
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StoneTabs(
                listOf(R.string.tab_today, R.string.tab_medicines, R.string.tab_log).map { stringResource(it) },
                tab,
                onTab,
            )
            when (tab) {
                0 -> TodayScreen(onAdd = { onEdit(NEW) }, onEdit = onEdit)
                1 -> MedicinesScreen(onAdd = { onEdit(NEW) }, onEdit = onEdit)
                else -> LogScreen(onSummary = onSummary)
            }
        }
    }
}
