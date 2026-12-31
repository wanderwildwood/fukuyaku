package com.wanderwildwood.fukuyaku.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.fukuyaku.R
import com.wanderwildwood.fukuyaku.Times
import com.wanderwildwood.fukuyaku.data.Dose
import com.wanderwildwood.fukuyaku.data.Plan
import com.wanderwildwood.fukuyaku.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * What a medicine's last fortnight looked like, for the summary page. It is one medicine
 * entry, by its id: two entries can share a name and amount (one deleted and added again, or
 * the same medicine once on a schedule and once as needed), so the name alone is not a key.
 */
internal data class Summary(
    val medicineId: Long,
    val name: String,
    /** When its newest dose in the window was due, so the entry in use comes before an older one of the same name. */
    val latest: Long,
    val week: Plan.Tally,
    val month: Plan.Tally,
    val marks: List<Plan.Mark>,
    val asNeededWeek: Int,
)

/**
 * The log: every dose, newest first, by day, each saying under its name what became of it.
 * The totals, sharing and saving are on [SummaryScreen], behind the button at the foot.
 */
@Composable
fun LogScreen(onSummary: () -> Unit) {
    val context = LocalContext.current
    val version by Store.version.collectAsState()
    val doses by produceState<List<Dose>?>(null, version) {
        value = withContext(Dispatchers.IO) { Store.get(context).all() }
    }
    var chosen by remember { mutableStateOf<Dose?>(null) }

    val list = doses
    if (list == null) return
    val now = remember(version) { System.currentTimeMillis() }
    val byDay = remember(list) { list.groupBy { Times.date(it.due) }.toSortedMap(compareByDescending { it }) }

    Column(Modifier.fillMaxSize()) {
        val state = rememberLazyListState()
        PagedColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = state, contentPadding = PaddingValues(start = 20.dp, end = 12.dp), showCutRow = true) {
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
            for ((day, those) in byDay) {
                item(key = "day:$day") { Heading(Times.relativeDay(context, day), Modifier.semantics { heading() }) }
                for (d in those.sortedWith(compareBy({ it.due }, { it.id }))) {
                    item(key = "dose:${d.id}") {
                        DoseRow(
                            time = Times.time(context, d.due),
                            label = d.label,
                            status = Words.status(context, d, now, underItsDay = true),
                            bold = false,
                        ) { chosen = d }
                    }
                }
            }
        }
        // Nothing to add up or to send while the log is empty.
        if (list.isNotEmpty()) {
            HouseButton(
                label = stringResource(R.string.log_summary_open),
                onClick = onSummary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }

    chosen?.let { d -> DoseDialog(d, now, onDismiss = { chosen = null }) }
}

internal fun summaries(doses: List<Dose>, today: LocalDate, zone: ZoneId, now: Long): List<Summary> {
    val tomorrow = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val weekAgo = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
    val monthAgo = today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
    val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
    return doses.filter { it.due >= monthAgo && it.due <= now }
        .groupBy { it.medicineId }
        .map { (medicineId, those) ->
            val newest = those.maxBy { it.due }
            Summary(
                medicineId = medicineId,
                name = newest.label,
                latest = newest.due,
                week = Plan.tally(those, weekAgo, tomorrow),
                month = Plan.tally(those, monthAgo, tomorrow),
                marks = Plan.marks(those, days, zone),
                asNeededWeek = those.count { it.asNeeded && it.due >= weekAgo },
            )
        }
        .sortedWith(compareBy<Summary> { it.name.lowercase() }.thenByDescending { it.latest }.thenBy { it.medicineId })
}
