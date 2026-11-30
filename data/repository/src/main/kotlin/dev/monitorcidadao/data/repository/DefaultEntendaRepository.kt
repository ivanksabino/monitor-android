package dev.monitorcidadao.data.repository

import dev.monitorcidadao.core.database.dao.ConteudoDao
import dev.monitorcidadao.core.database.entity.ConteudoEntity
import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.data.api.Endpoints
import dev.monitorcidadao.data.api.dto.EntendaDto
import dev.monitorcidadao.data.api.dto.LeituraDto
import dev.monitorcidadao.data.repository.mapping.paraDominio
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.Leitura
import dev.monitorcidadao.domain.repository.EntendaRepository
import dev.monitorcidadao.domain.repository.PoliticaRede
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import java.util.concurrent.TimeUnit

/**
 * Entenda: o documento e cada leitura ficam na tabela `conteudo` (chave = rota da API, JSON no formato do contrato)
 * por [validadeMs] (7 dias). Cache vencido, ilegível ou de banco com falha = sem cache. A tela recebe o valor
 * revalidado direto (não observa o banco), então gravar é melhor esforço, como na bancada.
 */
class DefaultEntendaRepository(
    private val http: HTTPClient,
    private val dao: ConteudoDao,
    private val relogio: Relogio = System::currentTimeMillis,
    private val validadeMs: Long = VALIDADE_MS,
) : EntendaRepository {

    override suspend fun entendaSalvo(): ConteudoEntenda? = ler(ROTA_ENTENDA, EntendaDto.serializer())?.paraDominio()

    override suspend fun revalidarEntenda(politica: PoliticaRede): ConteudoEntenda {
        val dto = comErroDeApp { http.send(Endpoints.entenda(politica == PoliticaRede.IgnorarCache)) }
        gravar(ROTA_ENTENDA, EntendaDto.serializer(), dto)
        return dto.paraDominio()
    }

    override suspend fun leituraSalva(id: String): Leitura? = ler(rotaLeitura(id), LeituraDto.serializer())?.paraDominio(id)

    override suspend fun revalidarLeitura(id: String, politica: PoliticaRede): Leitura {
        val dto = comErroDeApp { http.send(Endpoints.leitura(id, politica == PoliticaRede.IgnorarCache)) }
        gravar(rotaLeitura(id), LeituraDto.serializer(), dto)
        return dto.paraDominio(id)
    }

    private suspend fun <T> ler(rota: String, serializer: KSerializer<T>): T? = try {
        dao.ler(rota)
            ?.takeIf { relogio() - it.salvoEm in 0..validadeMs }
            ?.let { NetworkJson.decodeFromString(serializer, it.json) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null // cache ilegível = sem cache
    }

    private suspend fun <T> gravar(rota: String, serializer: KSerializer<T>, valor: T) {
        try {
            dao.salvar(ConteudoEntity(rota, NetworkJson.encodeToString(serializer, valor), relogio()))
            dao.apagarAntigos(relogio() - validadeMs)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // segue sem cache
        }
    }

    companion object {
        /** 04-entenda.md § Estados: o conteúdo editorial fica em cache por 7 dias. */
        val VALIDADE_MS: Long = TimeUnit.DAYS.toMillis(7)

        /** Chaves da tabela `conteudo` = rota da API (sem a base). */
        const val ROTA_ENTENDA = "/v1/entenda"

        fun rotaLeitura(id: String) = "/v1/entenda/leituras/$id"
    }
}
