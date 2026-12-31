package com.wanderwildwood.fukuyaku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wanderwildwood.fukuyaku.R
import com.wanderwildwood.fukuyaku.Times

/** Whether the phone's font is large enough that three buttons side by side would cut their words. */
@Composable
private fun largeType(): Boolean = LocalDensity.current.fontScale > 1.15f

/** How a medicine is taken: the three kinds as buttons, the chosen one filled; stacked in large type. */
@Composable
fun KindPicker(kind: Kind, onPick: (Kind) -> Unit) {
    // In the order Kind declares them.
    val labels = listOf(
        stringResource(R.string.edit_kind_times),
        stringResource(R.string.edit_kind_hours),
        stringResource(R.string.edit_kind_needed),
    )
    val space = Modifier.padding(vertical = 4.dp)
    if (largeType()) {
        Column(space, verticalArrangement = Arrangement.spacedBy(HOUSE_GAP)) {
            Kind.entries.forEach { k ->
                HouseButton(labels[k.ordinal], { onPick(k) }, Modifier.fillMaxWidth().semantics { selected = k == kind }, on = k == kind)
            }
        }
    } else {
        HouseChoiceRow(labels, kind.ordinal, { onPick(Kind.entries[it]) }, space, compact = true)
    }
}

/** The set times as filled buttons, pressed to change or remove one, and a last button that adds one. */
@Composable
fun TimeChips(times: List<String>, onTime: (Int) -> Unit, onAdd: () -> Unit) {
    val perRow = if (largeType()) 2 else 3
    val add = stringResource(R.string.edit_add_time)
    Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(HOUSE_GAP)) {
        // One past the last time is the add button.
        (0..times.size).chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(HOUSE_GAP)) {
                row.forEach { i ->
                    if (i < times.size) {
                        HouseButton(times[i], { onTime(i) }, Modifier.weight(1f), on = true, compact = true)
                    } else {
                        HouseButton("+", onAdd, Modifier.weight(1f).semantics { contentDescription = add }, compact = true)
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** What is set behind the "Days" row. */
@Composable
fun daysSummary(d: Draft): String {
    val context = LocalContext.current
    return when (d.dayKind) {
        DayKind.EVERY -> stringResource(R.string.edit_days_every)
        DayKind.WEEK ->
            if (d.week.isEmpty()) stringResource(R.string.edit_days_week)
            else d.week.sorted().joinToString(", ") { Words.dayName(context, it) }
        DayKind.EVERY_N ->
            if ((d.everyN.toIntOrNull() ?: 0) !in 1..365) stringResource(R.string.edit_days_every_n)
            else stringResource(R.string.edit_days_value_every_n, d.everyN, Times.day(context, d.from))
    }
}

/** What is set behind the "What is left" row; [days] is how long it lasts, when that can be told. */
@Composable
fun supplySummary(d: Draft, days: Int?): String {
    if (!d.counting) return stringResource(R.string.edit_not_counted)
    val n = d.left.toIntOrNull() ?: return stringResource(R.string.edit_no_count)
    val left = pluralStringResource(R.plurals.left, n, n.toString())
    if (days == null) return left
    return left + " · " + pluralStringResource(R.plurals.about_days, days, days.toString())
}

/** What is set behind the "Pharmacy" or "Doctor" row. */
@Composable
fun whoSummary(name: String, number: String): String =
    listOf(name, number).filter { it.isNotBlank() }.joinToString(", ").ifEmpty { stringResource(R.string.edit_none) }
