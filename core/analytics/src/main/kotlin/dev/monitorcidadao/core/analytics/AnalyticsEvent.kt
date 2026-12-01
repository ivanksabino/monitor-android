package dev.monitorcidadao.core.analytics

/** Telas com nome estável para analytics (não muda com tradução). */
enum class Tela(val key: String) {
    Inicio("inicio"),
    Explorar("explorar"),
    Entenda("entenda"),
    Participe("participe"),
    Voce("voce"),
    Perfil("perfil"),
    Post("post"),
    /** Lista completa da bancada ("Ver todos" do Explorar). */
    Bancada("bancada"),
}

/** De onde o Explorar abriu um Perfil (`explorar_abriu_perfil`). Mesmos casos e valores do iOS. */
enum class OrigemPerfilExplorar(val chave: String) {
    /** Card "Sua bancada em Brasília". */
    Bancada("bancada"),

    /** Resultado da busca. */
    Busca("busca"),

    /** Tela "Bancada" (Ver todos). */
    ListaCompleta("lista_completa"),
}

/**
 * Catálogo tipado de eventos. Novo evento = novo caso aqui; nome e parâmetros ficam num só lugar.
 * O catálogo do iOS (`AnalyticsEvent`) é o canônico (D-02): mesmos nomes, mesmos parâmetros.
 * Ids são strings opacas (Analytics não depende do Domain), sem dado pessoal do usuário.
 */
sealed interface AnalyticsEvent {
    val name: String
    val params: Map<String, String> get() = emptyMap()

    data class TelaVista(val tela: Tela) : AnalyticsEvent {
        override val name = "tela_vista"
        override val params = mapOf("tela" to tela.key)
    }

    data class Seguiu(val pessoaId: String) : AnalyticsEvent {
        override val name = "seguiu"
        override val params = mapOf("pessoa_id" to pessoaId)
    }

    data class DeixouDeSeguir(val pessoaId: String) : AnalyticsEvent {
        override val name = "deixou_de_seguir"
        override val params = mapOf("pessoa_id" to pessoaId)
    }

    /** O servidor recusou e o Seguir voltou ao estado anterior. */
    data class FalhaAoSeguir(val pessoaId: String) : AnalyticsEvent {
        override val name = "falha_ao_seguir"
        override val params = mapOf("pessoa_id" to pessoaId)
    }

    data class TrocouSegmento(val tela: Tela, val segmento: String) : AnalyticsEvent {
        override val name = "trocou_segmento"
        override val params = mapOf("tela" to tela.key, "segmento" to segmento)
    }

    data class TrocouSecao(val tela: Tela, val secao: String) : AnalyticsEvent {
        override val name = "trocou_secao"
        override val params = mapOf("tela" to tela.key, "secao" to secao)
    }

    data class AbriuExplicacao(val postId: String) : AnalyticsEvent {
        override val name = "abriu_explicacao"
        override val params = mapOf("post_id" to postId)
    }

    data class CompartilhouPerfil(val pessoaId: String) : AnalyticsEvent {
        override val name = "compartilhou_perfil"
        override val params = mapOf("pessoa_id" to pessoaId)
    }

    data class CompartilhouPost(val postId: String) : AnalyticsEvent {
        override val name = "compartilhou_post"
        override val params = mapOf("post_id" to postId)
    }

    data class AbriuAlertas(val pessoaId: String) : AnalyticsEvent {
        override val name = "abriu_alertas"
        override val params = mapOf("pessoa_id" to pessoaId)
    }

    data class CarregouPagina(val tela: Tela, val pagina: Int) : AnalyticsEvent {
        override val name = "carregou_pagina"
        override val params = mapOf("tela" to tela.key, "pagina" to pagina.toString())
    }

    data class ErroDeRede(val tela: Tela, val codigo: String) : AnalyticsEvent {
        override val name = "erro_de_rede"
        override val params = mapOf("tela" to tela.key, "codigo" to codigo)
    }

    /** Toque num mês do gráfico da cota (seção Dinheiro). [mes] em `AAAA-MM`. */
    data class SelecionouMesCota(val pessoaId: String, val mes: String) : AnalyticsEvent {
        override val name = "selecionou_mes_cota"
        override val params = mapOf("pessoa_id" to pessoaId, "mes" to mes)
    }

    /**
     * Link para fora do app. [destino] `notas_cota` = lista de notas da cota no site da casa (com [pessoaId]);
     * `camara_enquete` | `senado_ecidadania` = canais oficiais do Participe (sem pessoa: o parâmetro não vai).
     */
    data class AbriuLinkExterno(val pessoaId: String?, val destino: String) : AnalyticsEvent {
        override val name = "abriu_link_externo"
        override val params = buildMap {
            pessoaId?.let { put("pessoa_id", it) }
            put("destino", destino)
        }
    }

    // --- Explorar (03-explorar.md § Analytics) ---

    /**
     * Busca que chegou a resultado. Só o TAMANHO do termo e o número de resultados: o termo em si nunca entra
     * (dado sensível, opinião política).
     */
    data class ExplorarBusca(val tamanhoTermo: Int, val resultados: Int) : AnalyticsEvent {
        override val name = "explorar_busca"
        override val params = mapOf("tamanho_termo" to tamanhoTermo.toString(), "resultados" to resultados.toString())
    }

    /** Trocou "Seu estado". [uf] = sigla (`PE`). */
    data class ExplorarMudouUf(val uf: String) : AnalyticsEvent {
        override val name = "explorar_mudou_uf"
        override val params = mapOf("uf" to uf)
    }

    /** Trocou o segmentado Câmara | Senado. [casa] = `camara` | `senado`. */
    data class ExplorarCasa(val casa: String) : AnalyticsEvent {
        override val name = "explorar_casa"
        override val params = mapOf("casa" to casa)
    }

    /** Abriu um Perfil a partir do Explorar. */
    data class ExplorarAbriuPerfil(val origem: OrigemPerfilExplorar) : AnalyticsEvent {
        override val name = "explorar_abriu_perfil"
        override val params = mapOf("origem" to origem.chave)
    }

    // --- Entenda (04-entenda.md § Analytics) ---

    /** Trocou o segmentado Federal | Estadual | Municipal (só toque do usuário). [esfera] = `federal` | `estadual` | `municipal`. */
    data class EntendaEsfera(val esfera: String) : AnalyticsEvent {
        override val name = "entenda_esfera"
        override val params = mapOf("esfera" to esfera)
    }

    /** Abriu uma página de leitura do "Para saber mais". [id] = id da leitura (conteúdo editorial, não é dado pessoal). */
    data class EntendaLeitura(val id: String) : AnalyticsEvent {
        override val name = "entenda_leitura"
        override val params = mapOf("id" to id)
    }

    /** Tocou o link de um card que leva à aba Explorar ("Ver a bancada do seu estado"). */
    data object EntendaFoiExplorar : AnalyticsEvent {
        override val name = "entenda_foi_explorar"
    }

    // --- Você (05-voce.md § Analytics). Booleano vai como "true" | "false". ---

    /** Interruptor de aviso. [tipo] = `votos` | `gastos` | `resumo`. */
    data class VoceNotificacao(val tipo: String, val ligado: Boolean) : AnalyticsEvent {
        override val name = "voce_notificacao"
        override val params = mapOf("tipo" to tipo, "ligado" to ligado.toString())
    }

    data class VoceModoDados(val ligado: Boolean) : AnalyticsEvent {
        override val name = "voce_modo_dados"
        override val params = mapOf("ligado" to ligado.toString())
    }

    /** Escolheu um tema no seletor. [tema] = `auto` | `claro` | `escuro`. */
    data class VoceTema(val tema: String) : AnalyticsEvent {
        override val name = "voce_tema"
        override val params = mapOf("tema" to tema)
    }

    /** Confirmou "Apagar dados deste aparelho" e os dados foram apagados. */
    data object VoceApagouDados : AnalyticsEvent {
        override val name = "voce_apagou_dados"
    }

    /** Abriu uma página do "Sobre". [id] = id da leitura (`fontes-e-metodologia`, `como-usamos-ia`). */
    data class VoceLeitura(val id: String) : AnalyticsEvent {
        override val name = "voce_leitura"
        override val params = mapOf("id" to id)
    }

    /** Tocou "N pessoas que você segue" (vai para a aba Início). */
    data object VoceFoiInicio : AnalyticsEvent {
        override val name = "voce_foi_inicio"
    }
}
