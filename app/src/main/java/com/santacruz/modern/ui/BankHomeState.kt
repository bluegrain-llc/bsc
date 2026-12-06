package com.santacruz.modern.ui

import androidx.compose.runtime.*
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Transaction

/** One memory-only owner for destination and recent-activity presentation state. */
@Stable
internal class BankHomeState {
    var detailsExpanded by mutableStateOf(false)
    var historyFromHome by mutableStateOf(false)
    var destination by mutableStateOf(BankDestination.HOME)
    var homeAccount by mutableStateOf<Account?>(null)
    var homeTransferSource by mutableStateOf<Account?>(null)
    var activityRevision by mutableIntStateOf(0)
    var recentAccountKey by mutableStateOf<Pair<String, Currency>?>(null)
    var recentActivity by mutableStateOf<List<Transaction>>(emptyList())
    var activityLoading by mutableStateOf(false)
    var activityError by mutableStateOf<CharSequence?>(null)
    var accountsRefreshing by mutableStateOf(false)

    fun clear() {
        detailsExpanded = false
        historyFromHome = false
        destination = BankDestination.HOME
        homeAccount = null
        homeTransferSource = null
        recentActivity = emptyList()
        recentAccountKey = null
        activityError = null
        accountsRefreshing = false
        activityLoading = false
        activityRevision++
    }
}
