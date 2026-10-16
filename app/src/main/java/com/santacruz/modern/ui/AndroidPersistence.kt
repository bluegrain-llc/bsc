package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.SharedPreferences
import com.santacruz.modern.data.Persistence

/** One committed JSON value keeps the demonstration ledger and receipts in the same write. */
class AndroidPersistence(private val preferences: SharedPreferences) : Persistence {
    override fun read(): String? = preferences.getString(STATE_KEY, null)
    override fun write(value: String) {
        checkMessage(preferences.edit().putString(STATE_KEY, value).commit()) { message(R.string.msg_test_data_could_not_be_saved) }
    }
    companion object { const val STATE_KEY = "bank_state_v1" }
}
