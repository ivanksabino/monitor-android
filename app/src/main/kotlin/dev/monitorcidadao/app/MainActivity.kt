package dev.monitorcidadao.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.monitorcidadao.core.designsystem.a11y.LocalA11yAnnouncer
import dev.monitorcidadao.domain.Esfera
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import dev.monitorcidadao.core.designsystem.MonitorTheme

/**
 * Guarda a navegação (routers das abas) entre recriações da Activity e faz o trabalho de abertura do
 * app uma vez só: reenvia a fila de Seguir e entrega as reversões para anunciar (D-01).
 */
class ShellViewModel(
    reenviar: suspend () -> List<ReversaoSeguir>,
    aoPedirEsfera: (Esfera) -> Unit = {},
) : ViewModel() {
    val navigation = AppNavigation(aoPedirEsfera = aoPedirEsfera)

    private val _reversoes = Channel<ReversaoSeguir>(Channel.UNLIMITED)
    val reversoes: Flow<ReversaoSeguir> = _reversoes.receiveAsFlow()

    init {
        viewModelScope.launch { reenviar().forEach { _reversoes.send(it) } }
    }
}

/** Anuncia cada reversão do reenvio da fila (ninguém estava na tela esperando a resposta). */
@Composable
internal fun AnunciarReversoesDaFila(reversoes: Flow<ReversaoSeguir>) {
    val announcer = LocalA11yAnnouncer.current
    val resources = LocalResources.current
    LaunchedEffect(reversoes) { reversoes.collect { announcer.announce(it.mensagem(resources)) } }
}

class MainActivity : ComponentActivity() {
    private val shell: ShellViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as MonitorApplication).container
                ShellViewModel(container.reenvioDeSeguir::reenviar, container.esferaDaSessao::escolher)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as MonitorApplication).container
        // Antes de montar as telas: as flags são lidas quando cada ViewModel nasce.
        aplicarExtrasDeDebug(container, intent)
        val factory = AppFactory(container, shell.navigation)
        // Deep link de abertura (monitorcidadao://perfil/{id}); na recriação a pilha já está no ShellViewModel.
        if (savedInstanceState == null) shell.navigation.open(intent?.dataString)
        setContent {
            // Tema da aba Você na raiz: vence o do aparelho (D-37). As barras do sistema acompanham.
            val escuro = rememberTemaEscuro(container.preferencias)
            LaunchedEffect(escuro) { aplicarBarrasDoSistema(escuro) }
            MonitorTheme(darkTheme = escuro) {
                AnunciarReversoesDaFila(shell.reversoes)
                MonitorApp(shell.navigation, factory)
            }
        }
    }

    /**
     * Edge-to-edge com os ícones da status bar e da barra de navegação no contraste do tema do APP (não do aparelho):
     * com "Escuro" forçado num aparelho claro, os ícones ficam claros. Os scrims são os padrões do `enableEdgeToEdge`.
     */
    private fun aplicarBarrasDoSistema(escuro: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { escuro },
            navigationBarStyle = SystemBarStyle.auto(ScrimClaro, ScrimEscuro) { escuro },
        )
    }

    private companion object {
        val ScrimClaro = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val ScrimEscuro = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        aplicarExtrasDeDebug((application as MonitorApplication).container, intent)
        shell.navigation.open(intent.dataString)
    }

    /** Controles de automação por intent extra (D-21), lidos só no build Debug. */
    private fun aplicarExtrasDeDebug(container: AppContainer, intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val extras = ExtrasDeDebug.de(intent?.extras)
        if (!extras.vazio) container.aplicarExtrasDeDebug(extras)
    }
}
