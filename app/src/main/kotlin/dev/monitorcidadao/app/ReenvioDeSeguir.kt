package dev.monitorcidadao.app

import android.content.res.Resources
import dev.monitorcidadao.domain.repository.SeguindoRepository
import dev.monitorcidadao.domain.usecase.ResultadoSeguir
import dev.monitorcidadao.domain.usecase.SeguirPessoa
import dev.monitorcidadao.feature.perfil.R as PerfilR

/** Envio da fila que o servidor recusou na abertura do app: o estado voltou e ninguém estava na tela. */
data class ReversaoSeguir(val nome: String, val queriaSeguir: Boolean) {
    /** Mesma frase do Perfil: "Não foi possível seguir Ana Ribeiro. Tente de novo." / "…deixar de seguir…". */
    fun mensagem(resources: Resources): String = resources.getString(
        if (queriaSeguir) PerfilR.string.perfil_seguir_falhou else PerfilR.string.perfil_deixar_de_seguir_falhou,
        nome,
    )
}

/**
 * Na abertura do app, reenvia a fila de Seguir ([SeguirPessoa.reenviarPendentes]) e devolve as
 * reversões para anunciar (D-01, como o `sincronizarAoAbrir`/`anunciarReversoesDaFila` do iOS).
 * Sem conexão o pedido continua na fila para a próxima abertura; falha inesperada não derruba o app.
 */
class ReenvioDeSeguir(
    private val seguirPessoa: SeguirPessoa,
    private val seguindo: SeguindoRepository,
) {
    suspend fun reenviar(): List<ReversaoSeguir> {
        val resultados = try {
            seguirPessoa.reenviarPendentes()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        return resultados.filterIsInstance<ResultadoSeguir.Revertido>().mapNotNull { revertido ->
            val nome = runCatching { seguindo.seguido(revertido.pessoa)?.nome }.getOrNull() ?: return@mapNotNull null
            // O estado que voltou é o contrário do que a pessoa pediu.
            ReversaoSeguir(nome, queriaSeguir = !revertido.seguindo)
        }
    }
}
