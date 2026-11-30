package dev.monitorcidadao.domain.repository

import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.Leitura

/**
 * Conteúdo editorial do Entenda (`GET /v1/entenda` e `GET /v1/entenda/leituras/{id}`): fica no aparelho por 7 dias
 * (tabela `conteudo`, chave = rota) e é servido antes da rede (stale-while-revalidate), com os mesmos nomes de método
 * do [PessoaRepository] (D-12). Cache com mais de 7 dias conta como ausente.
 */
interface EntendaRepository {
    /** Documento salvo há no máximo 7 dias (`null` = nunca baixado, vencido ou ilegível). */
    suspend fun entendaSalvo(): ConteudoEntenda?

    /**
     * Busca na rede, grava no cache e devolve a versão nova.
     * @throws AppException
     */
    suspend fun revalidarEntenda(politica: PoliticaRede = PoliticaRede.Padrao): ConteudoEntenda

    /** Página de leitura salva há no máximo 7 dias (`null` = não está no aparelho). */
    suspend fun leituraSalva(id: String): Leitura?

    /**
     * Busca a página na rede, grava no cache e devolve. Id inexistente → [dev.monitorcidadao.domain.AppError.NaoEncontrado].
     * @throws AppException
     */
    suspend fun revalidarLeitura(id: String, politica: PoliticaRede = PoliticaRede.Padrao): Leitura
}
