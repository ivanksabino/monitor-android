package dev.monitorcidadao.core.analytics

import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AnalyticsTest {
    @Test
    fun `fan-out entrega a todos mesmo se um sink falhar`() {
        val recorder = RecordingAnalyticsSink()
        val analytics = Analytics(listOf(AnalyticsSink { error("sdk quebrado") }, recorder))

        analytics.track(AnalyticsEvent.Seguiu("cam-1001"))

        assertEquals(listOf(AnalyticsEvent.Seguiu("cam-1001")), recorder.events)
    }

    @Test
    fun `log sink formata nome e parametros ordenados`() {
        val lines = mutableListOf<String>()
        LogAnalyticsSink(lines::add).track(AnalyticsEvent.TrocouSegmento(Tela.Perfil, "numeros"))
        assertEquals(listOf("[analytics] trocou_segmento {segmento=numeros, tela=perfil}"), lines)
    }

    /** Mesmo catálogo do iOS (D-02): nomes e chaves de parâmetro. */
    @Test
    fun `catalogo igual ao do iOS`() {
        val eventos = listOf(
            AnalyticsEvent.TelaVista(Tela.Perfil),
            AnalyticsEvent.Seguiu("x"),
            AnalyticsEvent.DeixouDeSeguir("x"),
            AnalyticsEvent.FalhaAoSeguir("x"),
            AnalyticsEvent.TrocouSegmento(Tela.Perfil, "resumo"),
            AnalyticsEvent.TrocouSecao(Tela.Perfil, "posts"),
            AnalyticsEvent.AbriuExplicacao("x"),
            AnalyticsEvent.CompartilhouPerfil("x"),
            AnalyticsEvent.CompartilhouPost("x"),
            AnalyticsEvent.AbriuAlertas("x"),
            AnalyticsEvent.CarregouPagina(Tela.Perfil, 2),
            AnalyticsEvent.ErroDeRede(Tela.Perfil, "x"),
            AnalyticsEvent.SelecionouMesCota("x", "2027-03"),
            AnalyticsEvent.AbriuLinkExterno("x", "notas_cota"),
        )
        assertEquals(
            listOf(
                "tela_vista" to setOf("tela"),
                "seguiu" to setOf("pessoa_id"),
                "deixou_de_seguir" to setOf("pessoa_id"),
                "falha_ao_seguir" to setOf("pessoa_id"),
                "trocou_segmento" to setOf("tela", "segmento"),
                "trocou_secao" to setOf("tela", "secao"),
                "abriu_explicacao" to setOf("post_id"),
                "compartilhou_perfil" to setOf("pessoa_id"),
                "compartilhou_post" to setOf("post_id"),
                "abriu_alertas" to setOf("pessoa_id"),
                "carregou_pagina" to setOf("tela", "pagina"),
                "erro_de_rede" to setOf("tela", "codigo"),
                "selecionou_mes_cota" to setOf("pessoa_id", "mes"),
                "abriu_link_externo" to setOf("pessoa_id", "destino"),
            ),
            eventos.map { it.name to it.params.keys },
        )
        assertEquals("2", AnalyticsEvent.CarregouPagina(Tela.Perfil, 2).params["pagina"])
        assertEquals("2027-03", AnalyticsEvent.SelecionouMesCota("x", "2027-03").params["mes"])
        assertEquals("notas_cota", AnalyticsEvent.AbriuLinkExterno("x", "notas_cota").params["destino"])
    }

    /** 03-explorar.md: eventos do Explorar, sem o termo da busca. */
    @Test
    fun `eventos do Explorar com os parametros do contrato e nunca o termo`() {
        assertEquals("bancada", Tela.Bancada.key)
        assertEquals("explorar", Tela.Explorar.key)
        val eventos = listOf(
            AnalyticsEvent.ExplorarBusca(tamanhoTermo = 3, resultados = 1),
            AnalyticsEvent.ExplorarMudouUf("PE"),
            AnalyticsEvent.ExplorarCasa("senado"),
            AnalyticsEvent.ExplorarAbriuPerfil(OrigemPerfilExplorar.ListaCompleta),
        )
        assertEquals(
            listOf(
                "explorar_busca" to mapOf("tamanho_termo" to "3", "resultados" to "1"),
                "explorar_mudou_uf" to mapOf("uf" to "PE"),
                "explorar_casa" to mapOf("casa" to "senado"),
                "explorar_abriu_perfil" to mapOf("origem" to "lista_completa"),
            ),
            eventos.map { it.name to it.params },
        )
    }

    /** 04-entenda.md § Analytics. */
    @Test
    fun `eventos do Entenda com os parametros do contrato`() {
        assertEquals("entenda", Tela.Entenda.key)
        assertEquals(
            listOf(
                "entenda_esfera" to mapOf("esfera" to "estadual"),
                "entenda_leitura" to mapOf("id" to "quem-resolve"),
                "entenda_foi_explorar" to emptyMap(),
            ),
            listOf(AnalyticsEvent.EntendaEsfera("estadual"), AnalyticsEvent.EntendaLeitura("quem-resolve"), AnalyticsEvent.EntendaFoiExplorar)
                .map { it.name to it.params },
        )
    }

    /** 05-voce.md e 06-participe.md § Analytics. */
    @Test
    fun `eventos do Voce e do Participe com os parametros do contrato`() {
        assertEquals(listOf("voce", "participe"), listOf(Tela.Voce.key, Tela.Participe.key))
        assertEquals(
            listOf(
                "voce_notificacao" to mapOf("tipo" to "gastos", "ligado" to "false"),
                "voce_modo_dados" to mapOf("ligado" to "true"),
                "voce_tema" to mapOf("tema" to "escuro"),
                "voce_apagou_dados" to emptyMap(),
                "voce_leitura" to mapOf("id" to "como-usamos-ia"),
                "voce_foi_inicio" to emptyMap(),
                "abriu_link_externo" to mapOf("destino" to "camara_enquete"),
                "abriu_link_externo" to mapOf("pessoa_id" to "cam-1001", "destino" to "notas_cota"),
            ),
            listOf(
                AnalyticsEvent.VoceNotificacao("gastos", ligado = false),
                AnalyticsEvent.VoceModoDados(ligado = true),
                AnalyticsEvent.VoceTema("escuro"),
                AnalyticsEvent.VoceApagouDados,
                AnalyticsEvent.VoceLeitura("como-usamos-ia"),
                AnalyticsEvent.VoceFoiInicio,
                AnalyticsEvent.AbriuLinkExterno(pessoaId = null, destino = "camara_enquete"),
                AnalyticsEvent.AbriuLinkExterno("cam-1001", "notas_cota"),
            ).map { it.name to it.params },
        )
    }
}
