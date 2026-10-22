package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Context
import java.util.UUID

/** Stores only an opaque operation marker, never accounts, amounts, credentials or bank tokens. */
interface SubmissionGuard {
    fun isOutstanding(): Boolean
    fun begin(): String
    fun resolve(marker: String)
    /** Called only after explicit user reconciliation through bank history/status. */
    fun acknowledgeReconciled()
}

class MemorySubmissionGuard : SubmissionGuard {
    private var marker: String? = null
    @Synchronized override fun isOutstanding() = marker != null
    @Synchronized override fun begin(): String {
        if (marker != null) throw unreconciled()
        return UUID.randomUUID().toString().also { marker = it }
    }
    @Synchronized override fun resolve(marker: String) { if (this.marker == marker) this.marker = null }
    @Synchronized override fun acknowledgeReconciled() { marker = null }
}

class PersistentSubmissionGuard(context: Context, scope: String = "money") : SubmissionGuard {
    private val key = if (scope == "money") KEY else "${KEY}_$scope"
    init { require(scope.matches(Regex("[a-z][a-z0-9_]{0,31}"))) }
    private val preferences = context.applicationContext.getSharedPreferences("santacruz_submission_safety", Context.MODE_PRIVATE)
    override fun isOutstanding(): Boolean = synchronized(lock) { preferences.contains(key) }
    override fun begin(): String = synchronized(lock) {
        if (preferences.contains(key)) throw unreconciled()
        val marker = UUID.randomUUID().toString()
        if (!preferences.edit().putString(key, marker).commit()) {
            throw BankApiException("SAFETY_STORAGE", message(R.string.msg_failed_to_save_duplicate_protection_the_operation_will_not))
        }
        marker
    }
    override fun resolve(marker: String) = synchronized(lock) {
        if (preferences.getString(key, null) == marker && !preferences.edit().remove(key).commit()) {
            // A failed commit can already have removed the in-memory value.
            preferences.edit().putString(key, marker).commit()
            throw BankApiException("SAFETY_STORAGE", message(R.string.msg_check_the_results_of_your_movements_before_starting_another))
        }
        Unit
    }
    override fun acknowledgeReconciled() = synchronized(lock) {
        val marker = preferences.getString(key, null)
        if (!preferences.edit().remove(key).commit()) {
            // Preserve the original opaque identity even when the failed removal changed memory.
            marker?.let { preferences.edit().putString(key, it).commit() }
            throw BankApiException("SAFETY_STORAGE", message(R.string.msg_your_review_could_not_be_saved_check_your_movements))
        }
        Unit
    }
    private companion object { const val KEY = "outstanding_operation"; val lock = Any() }
}

private fun unreconciled() = BankApiException("UNKNOWN_OUTCOME", message(R.string.msg_there_is_an_operation_whose_result_you_must_check))
