package app.noctorium.android

import androidx.compose.runtime.mutableIntStateOf
import app.noctorium.core.AppState
import app.noctorium.language.Languages

/** Noctorium in the language its settings say, and every text on screen drawn again the moment that changes. */
internal fun speakTheLanguage(state: AppState) {
    val changes = mutableIntStateOf(0)
    Languages.onRead = { changes.intValue }
    Languages.onChange = { changes.intValue++ }
    state.followLanguage()
}
