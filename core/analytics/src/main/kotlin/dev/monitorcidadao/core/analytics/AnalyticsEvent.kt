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

    /** Link para fora do app. [destino] `notas_cota` = lista de notas da cota no site da casa. */
    data class AbriuLinkExterno(val pessoaId: String, val destino: String) : AnalyticsEvent {
        override val name = "abriu_link_externo"
        override val params = mapOf("pessoa_id" to pessoaId, "destino" to destino)
    }
}
