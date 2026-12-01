package app.phonehome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val SPOKEN = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val WEEKDAYS = listOf("M", "T", "W", "T", "F", "S", "S")

/** The six weeks the grid shows for a month, Monday first, so its height never changes. */
fun gridDays(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    return List(42) { start.plusDays(it.toLong()) }
}

/**
 * The month grid that opens from the agenda's day label (asked for on 1 Dec 2026, after the
 * browser home page's calendar): a dot under each day with events or tasks, today in the
 * accent colour, the day being shown on a tinted square. Days from the months either side
 * are dimmer but still work.
 */
@Composable
fun DayPicker(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    busy: Set<LocalDate>,
    onMonth: (YearMonth) -> Unit,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalLauncherTheme.current
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(month.atDay(1).format(MONTH), style = txt(14.sp, 500), modifier = Modifier.weight(1f))
            Step("‹", "Previous month") { onMonth(month.minusMonths(1)) }
            Step("›", "Next month") { onMonth(month.plusMonths(1)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)) {
            WEEKDAYS.forEach { Text(it, style = txt(10.sp, 500, Faint), modifier = Modifier.weight(1f).alpha(0.9f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        gridDays(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { d ->
                    val outside = YearMonth.from(d) != month
                    val isToday = d == today
                    val isSelected = d == selected
                    val has = d in busy
                    Column(
                        Modifier.weight(1f).height(42.dp).padding(2.dp).clip(rounded(10.dp))
                            .then(if (isSelected) Modifier.background(theme.accent.copy(alpha = 0.22f)) else Modifier)
                            .clickable(role = Role.Button) { onPick(d) }
                            .semantics {
                                contentDescription = d.format(SPOKEN) + (if (isToday) ", today" else "") + (if (has) ", has events" else "")
                                this.selected = isSelected
                            }
                            .alpha(if (outside && !isSelected) 0.35f else 1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            d.dayOfMonth.toString(),
                            style = txt(14.sp, if (isToday) 700 else 400, if (isToday) theme.accentLight else Palette.Text.copy(alpha = 0.85f)),
                        )
                        Spacer(Modifier.height(3.dp))
                        // The dot keeps its room on empty days, so every row is the same height.
                        Box(Modifier.size(4.dp).clip(circle()).background(if (has) theme.accentLight else androidx.compose.ui.graphics.Color.Transparent))
                    }
                }
            }
        }
    }
}

@Composable
private fun Step(text: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(circle()).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = txt(20.sp, 400, Muted)) }
}
