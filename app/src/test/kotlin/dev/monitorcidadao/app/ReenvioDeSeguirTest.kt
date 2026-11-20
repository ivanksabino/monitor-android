package dev.monitorcidadao.app

import androidx.compose.ui.test.junit4.createComposeRule
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.FakeSeguindoRepository
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.repository.EnvioSeguir
import dev.monitorcidadao.domain.usecase.SeguirPessoa
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** D-01: na abertura do app a fila de Seguir é reenviada e cada reversão vira o anúncio do Perfil. */
@RunWith(RobolectricTestRunner::class)
class ReenvioDeSeguirTest {
    val rule = createComposeRule()

    @get:Rule
    val regras: RuleChain = RuleChain.outerRule(RegistrarComponentActivity()).around(rule)

    private val seguindo = FakeSeguindoRepository()
    private val reenvio = ReenvioDeSeguir(SeguirPessoa(seguindo), seguindo)
    private val resources = RuntimeEnvironment.getApplication().resources

    /** Pedido offline que ficou na fila: o aparelho já mostra o estado pedido, o servidor ainda não. */
    private fun naFila(seguir: Boolean) = runBlocking {
        seguindo.marcar(Amostras.resumo(), seguir)
        seguindo.enfileirar(EnvioSeguir(Amostras.anaId, seguir), estadoNoServidor = !seguir)
    }

    @Test
    fun `servidor recusa seguir pendente e anuncia com o texto do Perfil`() = runBlocking {
        naFila(seguir = true)
        seguindo.respostaDoServidor = AppError.ServidorIndisponivel

        val reversoes = reenvio.reenviar()

        assertEquals(listOf(ReversaoSeguir("Ana Ribeiro", queriaSeguir = true)), reversoes)
        assertEquals("Não foi possível seguir Ana Ribeiro. Tente de novo.", reversoes.single().mensagem(resources))
        assertTrue(seguindo.filaAtual.isEmpty())
    }

    @Test
    fun `deixar de seguir recusado usa o verbo certo`() = runBlocking {
        naFila(seguir = false)
        seguindo.respostaDoServidor = AppError.ServidorIndisponivel

        val reversao = reenvio.reenviar().single()

        assertEquals("Não foi possível deixar de seguir Ana Ribeiro. Tente de novo.", reversao.mensagem(resources))
    }

    @Test
    fun `envio aceito ou ainda sem conexao nao anuncia`() = runBlocking {
        naFila(seguir = true)
        seguindo.respostas += AppError.SemConexao
        assertTrue(reenvio.reenviar().isEmpty())
        assertEquals(1, seguindo.filaAtual.size) // continua na fila para a próxima abertura

        assertTrue(reenvio.reenviar().isEmpty()) // agora o servidor aceita
        assertTrue(seguindo.filaAtual.isEmpty())
    }

    @Test
    fun `cada reversao e anunciada pelo anunciador do app`() {
        val falas = mutableListOf<String>()
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = true, announcer = { falas += it }) {
                AnunciarReversoesDaFila(flowOf(ReversaoSeguir("Ana Ribeiro", queriaSeguir = true)))
            }
        }
        rule.waitForIdle()
        assertEquals(listOf("Não foi possível seguir Ana Ribeiro. Tente de novo."), falas)
    }
}
