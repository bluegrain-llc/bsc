package com.santacruz.modern

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner

/** Only this guarded runner is declared in the separately signed visual instrumentation APK. */
class VisualCandidateRunner : AndroidJUnitRunner() {
    override fun onStart() {
        requireVisualCandidate()
        val selected = InstrumentationRegistry.getArguments().getString("class")
        check(selected in setOf(
            "com.santacruz.modern.BankHomeScreenTest#classicHomeAndReceiptKeepAllFourDocumentActions",
            "com.santacruz.modern.BankHomeScreenTest#signedOutLandingHasOneBrandAndNoToolbarBack",
            "com.santacruz.modern.BankHomeScreenTest#expandedAccountDetailsExposeQrAndReturnToTheSameHome",
            "com.santacruz.modern.AccountSourceScreenTest#accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers",
            "com.santacruz.modern.AccountSourceScreenTest#accountEntryKeepsSamePayerForCardAndServicePayments",
            "com.santacruz.modern.StatementsScreenTest#listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf",
        )) { "Unexpected visual fixture request" }
        super.onStart()
    }
}
