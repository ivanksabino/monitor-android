package dev.monitorcidadao.feature.explorar

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.format.quantidadePlural
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.domain.UF

// Conteúdo fixo desta entrega (prancha "5 · Híbrido — Explorar"): temas e listas são vitrine e abrem "Em breve"
// (listas reais e lista por tema chegam na F1.5). Números fictícios. [slug]: sufixo estável do testID, o mesmo do iOS.

/** Tema: nome + "38 projetos andando". A cor da borda é decorativa (o nome basta, cor nunca sozinha). */
internal enum class Tema(val slug: String, @StringRes val nome: Int, val projetos: Int) {
    Saude("saude", R.string.explorar_tema_saude, 38),
    Educacao("educacao", R.string.explorar_tema_educacao, 27),
    Transporte("transporte", R.string.explorar_tema_transporte, 19),
    Seguranca("seguranca", R.string.explorar_tema_seguranca, 33),
    MeioAmbiente("meio_ambiente", R.string.explorar_tema_meio_ambiente, 14),
    Impostos("impostos", R.string.explorar_tema_impostos, 22),
}

/** Cor da borda esquerda do tema, com variante no escuro (a do protótipo some sobre `bg/surface` escuro). */
@Composable
internal fun Tema.cor(): Color {
    val c = Monitor.colors
    return when (this) {
        Tema.Saude -> c.accent
        Tema.Educacao -> if (c.isDark) Color(0xFF5FB8BF) else Color(0xFF0F5C63)
        Tema.Transporte -> c.signalNao
        Tema.Seguranca -> if (c.isDark) Color(0xFFB49CE8) else Color(0xFF4B2C83)
        Tema.MeioAmbiente -> if (c.isDark) Color(0xFF9BC85A) else Color(0xFF3F6212)
        Tema.Impostos -> c.ink
    }
}

@Composable
internal fun Tema.projetosTexto(): String =
    androidx.compose.ui.platform.LocalResources.current
        .getQuantityString(R.plurals.explorar_tema_projetos, quantidadePlural(projetos), projetos)

/**
 * Lista para fiscalizar: título + fonte e atualização. As listas "da bancada" levam a UF escolhida
 * ("Deputados da Paraíba"). Ordem só pelo critério do título (nada de "ranking de melhores").
 */
internal enum class ListaFiscalizar(val slug: String, @StringRes val titulo: Int) {
    Faltas("faltas_outubro", R.string.explorar_lista_faltas),
    Gastos("gastos_cota", R.string.explorar_lista_gastos),
    Projetos("projetos_semana", R.string.explorar_lista_projetos),
    Emendas("emendas_bancada", R.string.explorar_lista_emendas),
}

/** Partes da linha de fonte (visual com " · ", falada com ", "); [falada] troca a abreviação "2 h" por "2 horas". */
@Composable
internal fun ListaFiscalizar.fonte(uf: UF, falada: Boolean = false): List<String> {
    val daUf = rememberMonitorFormat().ufComPreposicao(uf.sigla)
    return when (this) {
        ListaFiscalizar.Faltas -> listOf(
            stringResource(R.string.explorar_fonte_deputados_da_uf, daUf),
            stringResource(R.string.explorar_fonte_camara),
            stringResource(R.string.explorar_fonte_atualizado_hoje),
        )
        ListaFiscalizar.Gastos -> listOf(
            stringResource(R.string.explorar_fonte_deputados_da_uf, daUf),
            stringResource(R.string.explorar_fonte_camara),
            stringResource(R.string.explorar_fonte_atualizado_ontem),
        )
        ListaFiscalizar.Projetos -> listOf(
            stringResource(R.string.explorar_fonte_camara_e_senado),
            stringResource(if (falada) R.string.explorar_fonte_atualizado_2h_falado else R.string.explorar_fonte_atualizado_2h),
        )
        ListaFiscalizar.Emendas -> listOf(
            stringResource(R.string.explorar_fonte_por_municipio_da_uf, daUf),
            stringResource(R.string.explorar_fonte_portal_transparencia),
            stringResource(R.string.explorar_fonte_atualizado_segunda),
        )
    }
}
