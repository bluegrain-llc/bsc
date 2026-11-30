package com.santacruz.modern

import android.os.Bundle
import android.content.res.Configuration
import com.santacruz.modern.i18n.AppLanguage
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.santacruz.modern.i18n.AppLanguageProvider
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.SantaCruzTheme
import com.santacruz.modern.ui.cleanupMovementExports
import com.santacruz.modern.ui.FirstUseNotice
import com.santacruz.modern.ui.TermsAcceptanceStore

class MainActivity : AppCompatActivity() {
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.configurationChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cleanupMovementExports(applicationContext)
        com.santacruz.modern.ui.StatementPdfDocument.cleanup(applicationContext)
        enableEdgeToEdge()
        setContent {
            AppLanguageProvider {
                val terms = remember { TermsAcceptanceStore(applicationContext) }
                val smsSettings = remember { com.santacruz.modern.ui.SmsAccessSettings(applicationContext) }
                var smsChosen by remember { mutableStateOf(smsSettings.assistanceChosen()) }
                var termsAccepted by remember { mutableStateOf(terms.hasAccepted()) }
                DisposableEffect(termsAccepted) {
                    if (termsAccepted) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
                }
                SantaCruzTheme {
                    com.santacruz.modern.ui.RecipientQrSaveHost {
                    if (!termsAccepted) FirstUseNotice(onAccepted = {
                        terms.accept().also { saved -> if (saved) termsAccepted = true }
                    })
                    else if (!smsChosen) com.santacruz.modern.ui.FirstSmsAccess { smsChosen = true }
                    else LiveBankScreen(onExit = { finish() })
                    }
                }
            }
        }
    }
}
