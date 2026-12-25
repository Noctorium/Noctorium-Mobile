package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.domain.ProviderType
import app.noctorium.playlists.SmartOrder
import app.noctorium.playlists.SmartPlaylists
import app.noctorium.playlists.SmartRule
import app.noctorium.playlists.SmartRuleKind
import app.noctorium.playlists.SmartRules

private val SMART_SERVICES = listOf(
    ProviderType.YOUTUBE_MUSIC, ProviderType.SOUNDCLOUD, ProviderType.SPOTIFY, ProviderType.BANDCAMP,
    ProviderType.APPLE_MUSIC, ProviderType.DEEZER, ProviderType.TIDAL, ProviderType.LOCAL,
)

/** A new rule of [kind], with a sensible value to start from. The desktop's, kept the same. */
private fun SmartRuleKind.fresh(): SmartRule = when (this) {
    SmartRuleKind.PLAYED_WITHIN_DAYS, SmartRuleKind.NOT_PLAYED_WITHIN_DAYS -> SmartRule(this, 30)
    SmartRuleKind.NEW_WITHIN_DAYS -> SmartRule(this, 7)
    SmartRuleKind.PLAYED_AT_LEAST -> SmartRule(this, 3)
    SmartRuleKind.SHORTER_THAN_SECONDS -> SmartRule(this, 150)
    SmartRuleKind.LONGER_THAN_SECONDS -> SmartRule(this, 360)
    SmartRuleKind.SERVICE -> SmartRule(this, text = ProviderType.YOUTUBE_MUSIC.name)
    else -> SmartRule(this)
}

/**
 * Makes a smart playlist, or changes one's rules: its name and the ready-made ones (when making one), every rule
 * or any, each rule with its one value, how many songs at most, and their order. Answers nulls when cancelled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SmartPlaylistDialog(title: String, initialName: String, initial: SmartRules, readyMade: Boolean, finish: (String?, SmartRules?) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var rules by remember { mutableStateOf(initial) }
    SkinnedAlertDialog(
        onDismissRequest = { finish(null, null) },
        title = title,
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (readyMade) {
                    OutlinedTextField(name, { name = it.take(120) }, label = { Text(t("Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Chips(t("Start from"), SmartPlaylists.READY_MADE, null, { it.first }) { (made, madeRules) -> name = made; rules = madeRules }
                }
                Chips(t("Songs that match"), listOf(true, false), rules.matchAll, { if (it) t("Every rule") else t("Any rule") }) { rules = rules.copy(matchAll = it) }
                rules.rules.forEachIndexed { index, rule ->
                    RuleRow(rule, { changed -> rules = rules.copy(rules = rules.rules.toMutableList().also { it[index] = changed }) }) {
                        rules = rules.copy(rules = rules.rules.filterIndexed { at, _ -> at != index })
                    }
                }
                AddRule { kind -> rules = rules.copy(rules = rules.rules + kind.fresh()) }
                Chips(t("At most"), listOf(25, 50, 100, 200, SmartPlaylists.MAX_LIMIT), rules.limit, { "$it" }) { rules = rules.copy(limit = it) }
                Chips(t("In order"), SmartOrder.entries, rules.order, SmartOrder::label) { rules = rules.copy(order = it) }
                Text(
                    t("Chosen from the songs played on this phone and the songs in your playlists, again each time it is opened."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        },
        confirmButton = { Button({ finish(name, rules) }, enabled = name.isNotBlank()) { Text(if (readyMade) t("Create") else t("Save")) } },
        dismissButton = { OutlinedButton({ finish(null, null) }) { Text(t("Cancel")) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(label: String, choices: List<T>, chosen: T?, name: (T) -> String, choose: (T) -> Unit) {
    Column {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.forEach { choice -> FilterChip(choice == chosen, { choose(choice) }, { Text(name(choice), fontSize = 12.sp) }) }
        }
    }
}

@Composable
private fun RuleRow(rule: SmartRule, change: (SmartRule) -> Unit, remove: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(rule.kind.label.replace("…", "").trim(), Modifier.weight(1f), fontSize = 13.sp)
            IconButton(remove, Modifier.size(32.dp)) { Icon(Glyph.CLOSE.image, t("Remove this rule"), Modifier.size(16.dp)) }
        }
        when (rule.kind) {
            SmartRuleKind.LIKED, SmartRuleKind.NOT_LIKED -> Unit
            SmartRuleKind.ARTIST -> OutlinedTextField(rule.text, { change(rule.copy(text = it.take(80))) }, singleLine = true, placeholder = { Text(t("Name")) }, modifier = Modifier.fillMaxWidth())
            SmartRuleKind.SERVICE -> {
                var open by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton({ open = true }) { Text(runCatching { ProviderType.valueOf(rule.text).displayName }.getOrDefault(rule.text)) }
                    DropdownMenu(open, { open = false }) {
                        SMART_SERVICES.forEach { service -> DropdownMenuItem({ Text(service.displayName) }, { open = false; change(rule.copy(text = service.name)) }) }
                    }
                }
            }
            else -> OutlinedTextField(
                rule.number.toString(),
                { typed -> change(rule.copy(number = typed.filter(Char::isDigit).take(5).toIntOrNull() ?: 0)) },
                singleLine = true,
                modifier = Modifier.width(120.dp),
            )
        }
    }
}

@Composable
private fun AddRule(add: (SmartRuleKind) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }) { Icon(Glyph.ADD.image, null, Modifier.size(18.dp)); Text(t("Add a rule")) }
        DropdownMenu(open, { open = false }) {
            SmartRuleKind.entries.forEach { kind -> DropdownMenuItem({ Text(kind.label) }, { open = false; add(kind) }) }
        }
    }
}
