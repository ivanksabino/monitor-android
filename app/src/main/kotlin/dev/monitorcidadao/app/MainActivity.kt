package dev.monitorcidadao.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import dev.monitorcidadao.core.designsystem.MonitorTheme

/** Guarda a navegação (routers das abas) entre recriações da Activity. */
class ShellViewModel : ViewModel() {
    val navigation = AppNavigation()
}

class MainActivity : ComponentActivity() {
    private val shell: ShellViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as MonitorApplication).container
        // Antes de montar as telas: as flags são lidas quando cada ViewModel nasce.
        aplicarExtrasDeDebug(container, intent)
        val factory = AppFactory(container)
        // Deep link de abertura (monitorcidadao://perfil/{id}); na recriação a pilha já está no ShellViewModel.
        if (savedInstanceState == null) shell.navigation.abrir(intent?.dataString)
        setContent {
            MonitorTheme {
                MonitorApp(shell.navigation, factory)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        aplicarExtrasDeDebug((application as MonitorApplication).container, intent)
        shell.navigation.abrir(intent.dataString)
    }

    /** Controles de automação por intent extra (D-21), lidos só no build Debug. */
    private fun aplicarExtrasDeDebug(container: AppContainer, intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val extras = ExtrasDeDebug.de(intent?.extras)
        if (!extras.vazio) container.aplicarExtrasDeDebug(extras)
    }
}
