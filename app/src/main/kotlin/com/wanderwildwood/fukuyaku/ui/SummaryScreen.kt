package com.wanderwildwood.fukuyaku.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.fukuyaku.R
import com.wanderwildwood.fukuyaku.data.Dose
import com.wanderwildwood.fukuyaku.data.Export
import com.wanderwildwood.fukuyaku.data.Plan
import com.wanderwildwood.fukuyaku.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * How each medicine has gone over the last week and month, and the log to take away: shared as
 * text (into a note, a message, an email) or saved as a CSV file for a spreadsheet or a doctor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version by Store.version.collectAsState()
    val zone = ZoneId.systemDefault()
    val doses by produceState<List<Dose>?>(null, version) {
        value = withContext(Dispatchers.IO) { Store.get(context).all() }
    }
    // Whether the file was saved, in words along the foot, until the next press.
    var notice by remember { mutableStateOf<String?>(null) }
    BackHandler { onBack() }

    val save = rememberLauncherForActivityResult(FilesCreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val all = Store.get(context).all()
        val doctors = Export.doctorsById(Store.get(context).medicines())
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(Export.csv(all, zone, doctors).toByteArray()) }
                ?: error("no stream")
        }.onSuccess {
            notice = context.getString(R.string.log_saved)
        }.onFailure {
            notice = context.getString(R.string.log_not_saved)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = { TextMMD(text = stringResource(R.string.summary_title)) },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back), onBack) },
            )
        },
        bottomBar = { notice?.let { NoticeLine(it) { notice = null } } },
    ) { padding ->
        val list = doses ?: return@Scaffold
        val now = remember(version) { System.currentTimeMillis() }
        val today = LocalDate.now(zone)
        val summaries = remember(list) { summaries(list, today, zone, now) }
        PagedColumn(modifier = Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 12.dp), showCutRow = true) {
            if (list.isEmpty()) {
                item(key = "empty") {
                    TextMMD(
                        text = stringResource(R.string.log_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                return@PagedColumn
            }
            for (s in summaries) {
                item(key = "sum:${s.medicineId}") { SummaryBlock(s) }
            }
            item(key = "export") {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HouseButton(
                        label = stringResource(R.string.log_share),
                        onClick = {
                            val store = Store.get(context)
                            val text = Export.text(store.all(), zone, Words.export(context), Export.doctorLines(store.medicines()))
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_title))
                                .putExtra(Intent.EXTRA_TITLE, context.getString(R.string.export_title))
                                .putExtra(Intent.EXTRA_TEXT, text)
                            runCatching { context.startActivity(Intent.createChooser(send, context.getString(R.string.log_share))) }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    HouseButton(
                        label = stringResource(R.string.log_save_csv),
                        onClick = {
                            runCatching { save.launch("medicine-log-$today.csv") }
                                .onFailure { notice = context.getString(R.string.log_not_saved) }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryBlock(s: Summary) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        TextMMD(text = s.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        if (s.month.due > 0) {
            TextMMD(text = tallyText(context, R.string.log_week, s.week), style = MaterialTheme.typography.labelSmall)
            TextMMD(text = tallyText(context, R.string.log_month, s.month), style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(6.dp))
            Strip(s.marks)
        }
        if (s.asNeededWeek > 0 || s.month.due == 0) {
            TextMMD(
                text = context.resources.getQuantityString(R.plurals.log_as_needed_week, s.asNeededWeek, s.asNeededWeek.toString()),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private fun tallyText(context: Context, period: Int, t: Plan.Tally): String {
    val head = context.getString(period, t.taken.toString(), t.due.toString())
    val rest = listOfNotNull(
        t.skipped.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.log_skipped, it, it.toString()) },
        t.notMarked.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.log_not_marked, it, it.toString()) },
    )
    return (listOf(head) + rest).joinToString(" · ")
}

/**
 * Fourteen days, oldest on the left: a filled square for a day every dose was taken, an open
 * one for a day that was not, and a short line where nothing was due.
 */
@Composable
private fun Strip(marks: List<Plan.Mark>) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (m in marks) {
            when (m) {
                Plan.Mark.ALL -> Box(Modifier.size(16.dp).background(ink, RoundedCornerShape(2.dp)))
                Plan.Mark.SOME -> Box(Modifier.size(16.dp).border(BorderStroke(2.dp, ink), RoundedCornerShape(2.dp)))
                Plan.Mark.NONE -> Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 8.dp, height = 2.dp).background(ink))
                }
            }
        }
    }
}
