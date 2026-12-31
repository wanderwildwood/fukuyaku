package com.wanderwildwood.fukuyaku.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.fukuyaku.R
import com.wanderwildwood.fukuyaku.Times
import com.wanderwildwood.fukuyaku.alarm.Reminders
import com.wanderwildwood.fukuyaku.data.Datebook
import com.wanderwildwood.fukuyaku.data.Medicine
import com.wanderwildwood.fukuyaku.data.MedicineLink
import com.wanderwildwood.fukuyaku.data.Plan
import com.wanderwildwood.fukuyaku.data.Store
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * A medicine's page, new or existing: its name, how much and when it is taken in the page; the
 * days, what is left, its pharmacy, its doctor and notes each behind a row of their own, where
 * Back returns to the form. Back on the form saves it, as Save does. When it cannot be saved yet the page says
 * why, and a second Back within six seconds leaves without saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(id: Long, onDone: () -> Unit, leave: Int = 0) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val original = remember(id) { if (id == NEW) null else store.medicine(id) }
    val start = remember(original) { Draft.of(original) }
    var d by rememberSaveable(id, stateSaver = Draft.saver) { mutableStateOf(start) }
    // A new medicine saved on the way to the calendar has its number from then on, so Back
    // saves that same medicine again instead of adding a second.
    var savedId by rememberSaveable(id) { mutableStateOf(0L) }
    fun base(): Medicine? = original ?: savedId.takeIf { it != 0L }?.let { store.medicine(it) }
    var problem by remember { mutableStateOf<Int?>(null) }
    // What a button here did, or could not do, in words along the foot until the next press:
    // on this panel a message on a timer could be gone before it had been read.
    var notice by remember { mutableStateOf<String?>(null) }
    var leaving by rememberArmedFlag(disarmOnBack = false)
    var pickTime by remember { mutableStateOf<Int?>(null) }
    var pickHoursFrom by remember { mutableStateOf(false) }
    var pickFrom by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Which of the rows' own pages is up; empty for the form itself.
    var part by rememberSaveable(id) { mutableStateOf("") }
    // Counts failed saves, so the page scrolls up to the reason each time, even from the foot.
    var refused by remember { mutableIntStateOf(0) }
    LaunchedEffect(refused) {
        if (refused > 0) listState.scrollToItem(0)
    }
    // A picker takes the keys, so the field that had them lets go first; otherwise the Name
    // field gets them back, and the keyboard with it, when the picker closes.
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun letGo() {
        focus.clearFocus(force = true)
        keyboard?.hide()
    }

    // A pharmacy or doctor set from Contacts while this page was open underneath comes into
    // the page, unless that one was changed by hand here meanwhile, so Back does not undo it.
    var seen by remember(id) { mutableStateOf(original?.let { Pharmacy.of(it) to Doctor.of(it) }) }
    LifecycleResumeEffect(id) {
        val fresh = original?.let { store.medicine(it.id) }
        val now = fresh?.let { Pharmacy.of(it) to Doctor.of(it) }
        val was = seen
        if (now != null && was != null && now != was) {
            if (now.first != was.first && Pharmacy.of(d) == was.first) d = Pharmacy.into(d, now.first)
            if (now.second != was.second && Doctor.of(d) == was.second) d = Doctor.into(d, now.second)
            seen = now
        }
        onPauseOrDispose { }
    }
    // The count as this page first read it, kept across a restart of the app: doses marked
    // taken meanwhile (from a reminder) come into the page, unless the count was changed here
    // by hand, so Back does not write the old count over them.
    var seenLeft by rememberSaveable(id) { mutableStateOf(original?.left?.toString().orEmpty()) }
    LifecycleResumeEffect(id) {
        val fresh = original?.let { store.medicine(it.id) }?.left?.toString().orEmpty()
        if (original != null && fresh != seenLeft) {
            if (d.left == seenLeft) d = d.copy(left = fresh)
            seenLeft = fresh
        }
        onPauseOrDispose { }
    }
    // Whether Datebook is there to take the refill, asked again each time the page comes back,
    // so Datebook put on or taken off meanwhile is seen.
    var datebook by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        datebook = Datebook.isThere(context)
        onPauseOrDispose { }
    }

    fun save(): Boolean {
        val p = d.problem()
        if (p != null) {
            problem = p
            refused++
            return false
        }
        val saved = Reminders.save(context, d.toMedicine(base()))
        if (original == null) savedId = saved
        return true
    }

    fun back() {
        when {
            d == start -> onDone()
            leaving -> onDone()
            save() -> onDone()
            else -> leaving = true
        }
    }
    fun show(p: String) {
        letGo()
        leaving = false
        part = p
    }
    BackHandler { if (part.isEmpty()) back() else show("") }
    // Another medicine asked for from outside (a refill notice, a calendar event): this page is
    // left as Back leaves it. Only a new ask counts, not one made before this page opened.
    // An ask from outside never takes the leave-without-saving path, however often it comes:
    // only a Back press here throws away what was typed.
    var heard by rememberSaveable(id) { mutableIntStateOf(leave) }
    LaunchedEffect(leave) {
        if (leave != heard) {
            heard = leave
            when {
                d == start -> onDone()
                save() -> onDone()
                else -> {
                    // The reason is shown on the form, so that is what comes up.
                    part = ""
                    leaving = true
                }
            }
        }
    }

    // One picker for both: which of them it was opened for is kept across the trip out.
    var picking by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val lookup = ContactsContract.Contacts.getLookupUri(c.getLong(2), c.getString(3))
                    val who = Who(c.getString(0).orEmpty(), c.getString(1).orEmpty(), lookup?.toString().orEmpty())
                    d = if (picking == DOCTOR) Doctor.into(d, who) else Pharmacy.into(d, who)
                }
            }
        }.onFailure {
            notice = context.getString(R.string.pharmacy_unreadable)
        }
    }

    fun open(intent: Intent, failure: Int) {
        runCatching { context.startActivity(intent) }
            .onFailure { notice = context.getString(failure) }
    }

    fun choose() {
        runCatching {
            pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
        }.onFailure {
            notice = context.getString(R.string.no_contacts)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = {
                    TextMMD(
                        text = when (part) {
                            DAYS -> stringResource(R.string.edit_days)
                            SUPPLY -> stringResource(R.string.edit_supply)
                            PHARMACY -> stringResource(R.string.edit_pharmacy)
                            DOCTOR -> stringResource(R.string.edit_doctor)
                            NOTES -> stringResource(R.string.edit_notes)
                            else -> original?.name ?: stringResource(R.string.edit_new_title)
                        },
                    )
                },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back)) { if (part.isEmpty()) back() else show("") } },
            )
        },
        bottomBar = { notice?.let { NoticeLine(it) { notice = null } } },
    ) { padding ->
        val page = Modifier.padding(padding).fillMaxSize()
        val margins = PaddingValues(start = 20.dp, end = 12.dp)
        if (part.isNotEmpty()) key(part) {
            PagedColumn(modifier = page, contentPadding = margins, showCutRow = true) {
                when (part) {
                    DAYS -> {
                        item(key = "d1") { ChoiceRow(stringResource(R.string.edit_days_every), d.dayKind == DayKind.EVERY) { d = d.copy(dayKind = DayKind.EVERY) } }
                        item(key = "d2") { ChoiceRow(stringResource(R.string.edit_days_week), d.dayKind == DayKind.WEEK) { d = d.copy(dayKind = DayKind.WEEK) } }
                        if (d.dayKind == DayKind.WEEK) {
                            item(key = "week") { WeekPicker(d.week) { d = d.copy(week = it) } }
                        }
                        item(key = "d3") { ChoiceRow(stringResource(R.string.edit_days_every_n), d.dayKind == DayKind.EVERY_N) { d = d.copy(dayKind = DayKind.EVERY_N) } }
                        if (d.dayKind == DayKind.EVERY_N) {
                            item(key = "every n") {
                                Field(stringResource(R.string.edit_every_n), d.everyN, { d = d.copy(everyN = it.filter(Char::isDigit).take(3)) }, number = true)
                            }
                            item(key = "from") {
                                SettingRow(stringResource(R.string.edit_starting), Times.day(context, d.from)) { letGo(); pickFrom = true }
                            }
                        }
                    }
                    SUPPLY -> {
                        item(key = "counting") {
                            SwitchRow(stringResource(R.string.edit_counting), d.counting) { d = d.copy(counting = it) }
                        }
                        if (d.counting) {
                            item(key = "left") {
                                Field(stringResource(R.string.edit_left), d.left, { d = d.copy(left = it.filter(Char::isDigit).take(5)) }, number = true)
                            }
                            item(key = "per dose") {
                                Field(stringResource(R.string.edit_per_dose), d.perDose, { d = d.copy(perDose = it.filter(Char::isDigit).take(3)) }, number = true)
                            }
                            item(key = "warn") {
                                Field(stringResource(R.string.edit_warn_at), d.warnAt, { d = d.copy(warnAt = it.filter(Char::isDigit).take(5)) }, number = true, hint = stringResource(R.string.edit_warn_hint))
                            }
                            val counted = if (d.problem() == null) d.toMedicine(base()) else null
                            val days = counted?.let { Plan.daysLeft(it) }
                            if (counted != null && days != null) {
                                item(key = "lasts") {
                                    Column(Modifier.padding(vertical = 8.dp)) {
                                        TextMMD(
                                            text = context.resources.getQuantityString(R.plurals.lasts_about, days, days.toString(), Times.day(context, LocalDate.now().plusDays(days.toLong()))),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        // Only to Datebook, and only while it is there: another calendar app
                                        // may crash on the event in its own process, out of our reach.
                                        if (datebook) OutlinedButtonMMD(
                                            onClick = {
                                                // Nothing in this hand-off may take the page down: every step is
                                                // caught, the form is saved first, and if Datebook does not open
                                                // it is said so in words with the date copied instead.
                                                val on = LocalDate.now().plusDays(maxOf(0, days - 3).toLong())
                                                val title = context.getString(R.string.refill_event_title, counted.name)
                                                val text = context.resources.getQuantityString(R.plurals.refill_event_text, counted.left ?: 0, (counted.left ?: 0).toString(), Times.day(context, LocalDate.now()))
                                                runCatching { save() }
                                                val handed = runCatching {
                                                    // A plain timed event, 09:00 for half an hour.
                                                    val begin = on.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                                    // The medicine's number, saved just above, so the event can lead back to it.
                                                    val linked = original?.id ?: savedId
                                                    context.startActivity(
                                                        Datebook.request()
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            .putExtra(CalendarContract.Events.TITLE, title)
                                                            .putExtra(CalendarContract.Events.DESCRIPTION, text)
                                                            .putExtra(CalendarContract.Events.EVENT_LOCATION, "")
                                                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                                                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 30 * 60_000L)
                                                            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false)
                                                            .let { if (linked > 0) MedicineLink.put(context, it, linked) else it },
                                                    )
                                                }.isSuccess
                                                if (!handed) {
                                                    copyRefillDate(context, title, Times.day(context, on))
                                                    notice = context.getString(R.string.datebook_failed)
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                        ) { TextMMD(text = stringResource(R.string.refill_to_calendar), style = MaterialTheme.typography.bodySmall) }
                                        if (datebook) Spacer(Modifier.height(8.dp))
                                        // The way that cannot fail, and the way without Datebook: the date
                                        // is copied, to paste into a note or any calendar by hand.
                                        OutlinedButtonMMD(
                                            onClick = {
                                                val on = LocalDate.now().plusDays(maxOf(0, days - 3).toLong())
                                                copyRefillDate(context, context.getString(R.string.refill_event_title, counted.name), Times.day(context, on))
                                                notice = context.getString(R.string.refill_date_copied)
                                            },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                        ) { TextMMD(text = stringResource(R.string.refill_copy_date), style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                        }
                    }
                    PHARMACY -> whoSection(
                        key = PHARMACY,
                        who = Pharmacy.of(d),
                        onChange = { d = Pharmacy.into(d, it) },
                        onChoose = { picking = PHARMACY; choose() },
                        textBody = { context.getString(R.string.pharmacy_text_body, d.toMedicine(base()).label) },
                        open = ::open,
                    )
                    DOCTOR -> whoSection(
                        key = DOCTOR,
                        who = Doctor.of(d),
                        onChange = { d = Doctor.into(d, it) },
                        onChoose = { picking = DOCTOR; choose() },
                        textBody = { context.getString(R.string.doctor_text_body, d.toMedicine(base()).label) },
                        open = ::open,
                    )
                    NOTES -> item(key = "notes") {
                        Field(stringResource(R.string.edit_notes_label), d.notes, { d = d.copy(notes = it) }, hint = stringResource(R.string.edit_notes_hint), singleLine = false)
                    }
                }
            }
        } else PagedColumn(modifier = page, state = listState, contentPadding = margins, showCutRow = true) {
            problem?.let { p ->
                item(key = "problem") {
                    TextMMD(
                        text = stringResource(p) + if (leaving) " " + stringResource(R.string.edit_back_again) else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            item(key = "name") {
                Field(stringResource(R.string.edit_name), d.name, { d = d.copy(name = it); problem = null }, hint = stringResource(R.string.edit_name_hint), large = true)
            }
            item(key = "amount") {
                Field(stringResource(R.string.edit_amount), d.amount, { d = d.copy(amount = it) }, hint = stringResource(R.string.edit_amount_hint), words = false)
            }

            item(key = "when") { Heading(stringResource(R.string.edit_when), Modifier.semantics { heading() }) }
            item(key = "kind") { KindPicker(d.kind) { d = d.copy(kind = it) } }

            when (d.kind) {
                Kind.TIMES -> item(key = "times") {
                    TimeChips(
                        times = d.times.map { Times.time(context, it) },
                        onTime = { letGo(); pickTime = it },
                        onAdd = { letGo(); pickTime = -1 },
                    )
                }
                Kind.HOURS -> {
                    item(key = "hours") {
                        Field(stringResource(R.string.edit_hours), d.hours, { d = d.copy(hours = it.filter(Char::isDigit).take(3)) }, number = true)
                    }
                    item(key = "hours from") {
                        OpenRow(stringResource(R.string.edit_first_dose), Times.time(context, d.hoursFrom)) { letGo(); pickHoursFrom = true }
                    }
                    item(key = "hours note") {
                        TextMMD(text = stringResource(R.string.edit_hours_note), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Kind.NEEDED -> item(key = "needed note") {
                    TextMMD(
                        text = stringResource(R.string.edit_needed_note),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            item(key = "rule") { DottedRule(Modifier.padding(top = 8.dp), start = 0.dp) }
            if (d.kind == Kind.TIMES) {
                item(key = "row:days") {
                    OpenRow(stringResource(R.string.edit_days), daysSummary(d)) { show(DAYS) }
                    DottedRule(start = 0.dp)
                }
            }
            item(key = "row:supply") {
                val counted = if (d.counting && d.problem() == null) d.toMedicine(base()) else null
                OpenRow(stringResource(R.string.edit_supply), supplySummary(d, counted?.let { Plan.daysLeft(it) })) { show(SUPPLY) }
                DottedRule(start = 0.dp)
            }
            item(key = "row:pharmacy") {
                OpenRow(stringResource(R.string.edit_pharmacy), whoSummary(d.pharmacyName, d.pharmacyNumber)) { show(PHARMACY) }
                DottedRule(start = 0.dp)
            }
            item(key = "row:doctor") {
                OpenRow(stringResource(R.string.edit_doctor), whoSummary(d.doctorName, d.doctorNumber)) { show(DOCTOR) }
                DottedRule(start = 0.dp)
            }
            item(key = "row:notes") {
                OpenRow(stringResource(R.string.edit_notes), d.notes.trim().replace('\n', ' ').ifEmpty { stringResource(R.string.edit_none) }) { show(NOTES) }
                DottedRule(start = 0.dp)
            }

            if (original != null && d.kind != Kind.NEEDED) {
                item(key = "paused") {
                    SwitchRow(stringResource(R.string.edit_paused), d.paused, note = stringResource(R.string.edit_paused_note)) { d = d.copy(paused = it) }
                }
            }

            item(key = "save") {
                ButtonMMD(
                    onClick = { if (save()) onDone() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(52.dp),
                ) { TextMMD(text = stringResource(R.string.save), style = MaterialTheme.typography.bodyMedium) }
            }

            if (original != null) {
                item(key = "delete") {
                    ArmedRow(stringResource(R.string.edit_delete), stringResource(R.string.edit_delete_armed)) {
                        Reminders.delete(context, original.id)
                        onDone()
                    }
                }
            }
        }
    }

    pickTime?.let { i ->
        val initial = if (i >= 0) d.times[i] else d.times.maxOrNull()?.plusHours(4)?.takeIf { it.isAfter(d.times.max()) } ?: LocalTime.of(8, 0)
        TimeDialog(
            initial = initial,
            onPick = { t ->
                d = d.copy(times = (if (i >= 0) d.times.mapIndexed { j, old -> if (j == i) t else old } else d.times + t).distinct().sorted())
                problem = null
            },
            onDismiss = { pickTime = null },
            onRemove = if (i >= 0) {
                { d = d.copy(times = d.times.filterIndexed { j, _ -> j != i }) }
            } else {
                null
            },
        )
    }
    if (pickHoursFrom) {
        TimeDialog(d.hoursFrom, onPick = { d = d.copy(hoursFrom = it) }, onDismiss = { pickHoursFrom = false })
    }
    if (pickFrom) {
        DateDialog(d.from, onPick = { d = d.copy(from = it) }, onDismiss = { pickFrom = false })
    }
}

private const val DAYS = "days"
private const val SUPPLY = "supply"
private const val NOTES = "notes"
private const val PHARMACY = "pharmacy"
private const val DOCTOR = "doctor"

/** A pharmacy or a doctor as the page holds it: a name, a number, and maybe a Contacts entry. */
private data class Who(val name: String, val number: String, val contact: String)

private object Pharmacy {
    fun of(m: Medicine) = Who(m.pharmacyName, m.pharmacyNumber, m.pharmacyContact)
    fun of(d: Draft) = Who(d.pharmacyName, d.pharmacyNumber, d.pharmacyContact)
    fun into(d: Draft, w: Who) = d.copy(pharmacyName = w.name, pharmacyNumber = w.number, pharmacyContact = w.contact)
}

private object Doctor {
    fun of(m: Medicine) = Who(m.doctorName, m.doctorNumber, m.doctorContact)
    fun of(d: Draft) = Who(d.doctorName, d.doctorNumber, d.doctorContact)
    fun into(d: Draft, w: Who) = d.copy(doctorName = w.name, doctorNumber = w.number, doctorContact = w.contact)
}

/**
 * The pharmacy's or the doctor's page: name and number, typed or chosen from
 * Contacts; Call and Text once there is a number; Open in Contacts when it came from there.
 * Typing over a chosen contact lets go of the entry it came from.
 */
private fun LazyListScope.whoSection(
    key: String,
    who: Who,
    onChange: (Who) -> Unit,
    onChoose: () -> Unit,
    textBody: () -> String,
    open: (Intent, Int) -> Unit,
) {
    item(key = "$key name") {
        Field(stringResource(R.string.edit_pharmacy_name), who.name, { onChange(who.copy(name = it, contact = "")) })
    }
    item(key = "$key number") {
        Field(stringResource(R.string.edit_pharmacy_number), who.number, { onChange(who.copy(number = it, contact = "")) }, phone = true)
    }
    item(key = "$key buttons") {
        Column(Modifier.padding(vertical = 4.dp)) {
            OutlinedButtonMMD(
                onClick = onChoose,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { TextMMD(text = stringResource(R.string.pharmacy_choose), style = MaterialTheme.typography.bodySmall) }
            if (who.number.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    OutlinedButtonMMD(
                        onClick = { open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(who.number))), R.string.no_dialer) },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { TextMMD(text = stringResource(R.string.pharmacy_call), style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButtonMMD(
                        onClick = {
                            open(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(who.number))).putExtra("sms_body", textBody()),
                                R.string.no_messaging,
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { TextMMD(text = stringResource(R.string.pharmacy_text), style = MaterialTheme.typography.bodySmall) }
                }
            }
            if (who.contact.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButtonMMD(
                    onClick = { open(Intent(Intent.ACTION_VIEW, Uri.parse(who.contact)), R.string.no_contacts) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { TextMMD(text = stringResource(R.string.pharmacy_open_contact), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/** The seven days, each pressed on or off; a chosen day is filled. */
@Composable
private fun WeekPicker(chosen: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val context = LocalContext.current
    // Monday first, as ISO counts them; a week that starts on Sunday reads the same set.
    val days = DayOfWeek.entries
    HouseMultiChoiceRow(
        options = days.map { Words.dayName(context, it).take(2) },
        selected = days.indices.filter { days[it] in chosen }.toSet(),
        onChange = { picked -> onChange(days.filterIndexed { i, _ -> i in picked }.toSet()) },
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        compact = true,
    )
}

/** The refill reminder as text on the clipboard, for a note or any other calendar. */
private fun copyRefillDate(context: android.content.Context, title: String, day: String) {
    runCatching {
        val clip = context.getSystemService(android.content.ClipboardManager::class.java)
        clip.setPrimaryClip(android.content.ClipData.newPlainText(title, "$title: $day"))
    }
}
