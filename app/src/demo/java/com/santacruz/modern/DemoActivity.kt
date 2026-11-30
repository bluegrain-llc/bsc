package com.santacruz.modern

import android.os.Bundle
import android.content.res.Configuration
import com.santacruz.modern.i18n.AppLanguage
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.santacruz.modern.i18n.AppLanguageProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.*
import com.santacruz.modern.ui.FirstUseNotice
import com.santacruz.modern.ui.TermsAcceptanceStore
import com.santacruz.modern.ui.BankingApp
import com.santacruz.modern.ui.SantaCruzTheme

/** Offline distribution preview with no live banking entry. */
class DemoActivity : AppCompatActivity() {
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.configurationChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppLanguageProvider { SantaCruzTheme { com.santacruz.modern.ui.RecipientQrSaveHost {
            val terms = remember { TermsAcceptanceStore(applicationContext) }
            var accepted by remember { mutableStateOf(terms.hasAccepted()) }
            if (accepted) BankingApp(viewModel())
            else FirstUseNotice(onAccepted = { terms.accept().also { saved -> if (saved) accepted = true } })
        } } } }
    }
}
