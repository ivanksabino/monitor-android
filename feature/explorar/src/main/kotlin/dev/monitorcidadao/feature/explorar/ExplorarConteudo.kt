package dev.monitorcidadao.feature.explorar

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.domain.UF

// Conteúdo fixo desta entrega (prancha "5 · Híbrido — Explorar"): temas e listas são vitrine e abrem "Em breve"
// (listas reais e lista por tema chegam na F1.5). Sem contagem nem data até lá (D-43).
// [slug]: sufixo estável do testID, o mesmo do iOS.

/** Tema: nome + "Em breve". A cor da borda é decorativa (o nome basta, cor nunca sozinha). */
internal enum class Tema(val slug: String, @StringRes val nome: Int) {
    Saude("saude", R.string.explorar_tema_saude),
    Educacao("educacao", R.string.explorar_tema_educacao),
    Transporte("transporte", R.string.explorar_tema_transporte),
    Seguranca("seguranca", R.string.explorar_tema_seguranca),
    MeioAmbiente("meio_ambiente", R.string.explorar_tema_meio_ambiente),
    Impostos("impostos", R.string.explorar_tema_impostos),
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

/**
 * Lista para fiscalizar: título sem data + fonte + "em breve" (D-43). As listas "da bancada" levam a UF escolhida
 * ("Deputados da Paraíba"). Ordem só pelo critério do título (nada de "ranking de melhores").
 */
internal enum class ListaFiscalizar(val slug: String, @StringRes val titulo: Int) {
    Faltas("faltas_outubro", R.string.explorar_lista_faltas),
    Gastos("gastos_cota", R.string.explorar_lista_gastos),
    Projetos("projetos_semana", R.string.explorar_lista_projetos),
    Emendas("emendas_bancada", R.string.explorar_lista_emendas),
}

/** Partes da linha de fonte (visual com " · ", falada com ", "), terminando em "em breve". */
@Composable
internal fun ListaFiscalizar.fonte(uf: UF): List<String> {
    val daUf = rememberMonitorFormat().ufComPreposicao(uf.sigla)
    return when (this) {
        ListaFiscalizar.Faltas -> listOf(
            stringResource(R.string.explorar_fonte_deputados_da_uf, daUf),
            stringResource(R.string.explorar_fonte_camara),
            stringResource(R.string.explorar_fonte_em_breve),
        )
        ListaFiscalizar.Gastos -> listOf(
            stringResource(R.string.explorar_fonte_deputados_da_uf, daUf),
            stringResource(R.string.explorar_fonte_camara),
            stringResource(R.string.explorar_fonte_em_breve),
        )
        ListaFiscalizar.Projetos -> listOf(
            stringResource(R.string.explorar_fonte_camara_e_senado),
            stringResource(R.string.explorar_fonte_em_breve),
        )
        ListaFiscalizar.Emendas -> listOf(
            stringResource(R.string.explorar_fonte_por_area_da_bancada, daUf),
            stringResource(R.string.explorar_fonte_portal_transparencia),
            stringResource(R.string.explorar_fonte_em_breve),
        )
    }
}
