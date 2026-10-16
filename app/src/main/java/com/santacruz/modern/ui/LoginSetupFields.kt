package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.securityQuestionLabel
import kotlinx.serialization.json.JsonElement

@Composable
internal fun LoginSetupFields(passwordRequired: Boolean, questions: List<JsonElement>, busy: Boolean,
    onLoad: () -> Unit, onPassword: (String, String) -> Unit, onQuestions: (List<Pair<JsonElement, String>>) -> Unit) {
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var chosen by remember(questions) { mutableStateOf(List<JsonElement?>(5) { null }) }
    var answers by remember(questions) { mutableStateOf(List(5) { "" }) }
    var reviewing by remember { mutableStateOf(false) }
    LocalizedText(message(if (passwordRequired) R.string.ls_password else R.string.ls_questions), style = MaterialTheme.typography.headlineMedium)
    LocalizedText(message(if (passwordRequired) R.string.ls_password_help else R.string.ls_questions_help))
    if (passwordRequired) {
        OutlinedTextField(old, { old = it }, label = { LocalizedText(message(R.string.ls_old)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("login-setup-old"))
        OutlinedTextField(new, { new = it }, label = { LocalizedText(message(R.string.ls_new)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("login-setup-new"))
        OutlinedTextField(confirm, { confirm = it }, label = { LocalizedText(message(R.string.ls_confirm)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("login-setup-confirm"))
        LargeButton(message(R.string.msg_confirm_change_with_the_bank), {
            val previous = old; val next = new; old = ""; new = ""; confirm = ""; onPassword(previous, next)
        }, Modifier.testTag("login-setup-submit"), enabled = !busy && old.isNotBlank() && new.isNotBlank() && new != old && new == confirm && old.length <= 512 && new.length <= 512)
    } else if (questions.isEmpty()) {
        LargeButton(message(R.string.ls_load_questions), onLoad, enabled = !busy)
    } else if (reviewing) {
        chosen.forEach { LocalizedText(plainBankText(securityQuestionLabel(it!!).orEmpty())) }
        LocalizedText(message(R.string.ls_hidden_answers))
        LargeButton(message(R.string.msg_confirm_change_with_the_bank), {
            val values = chosen.mapIndexed { index, question -> question!! to answers[index] }; answers = List(5) { "" }; reviewing = false; onQuestions(values)
        }, Modifier.testTag("login-setup-submit"), enabled = !busy)
        TextButton(onClick = { reviewing = false }, enabled = !busy) { LocalizedText(message(R.string.msg_back)) }
    } else {
        repeat(5) { index ->
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, enabled = !busy, modifier = Modifier.testTag("login-setup-question-$index")) { LocalizedText(chosen[index]?.let(::securityQuestionLabel) ?: message(R.string.ls_choose_question)) }
                DropdownMenu(expanded, { expanded = false }) {
                    questions.forEach { question -> DropdownMenuItem(text = { LocalizedText(plainBankText(securityQuestionLabel(question).orEmpty())) },
                        enabled = question !in chosen || chosen[index] == question,
                        onClick = { chosen = chosen.mapIndexed { i, old -> if (i == index) question else old }; expanded = false }) }
                }
            }
            OutlinedTextField(answers[index], { value -> answers = answers.mapIndexed { i, old -> if (i == index) value else old } },
                label = { LocalizedText(message(R.string.msg_security_response)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("login-setup-answer-$index"))
        }
        LargeButton(message(R.string.msg_review_change), { reviewing = true }, Modifier.testTag("login-setup-review"), enabled = !busy && chosen.none { it == null } && chosen.distinct().size == 5 && answers.all { it.isNotBlank() && it.length <= 100 })
    }
}
