package dev.monitorcidadao.feature.perfil.dinheiro

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import dev.monitorcidadao.core.designsystem.component.MonthBarItem
import dev.monitorcidadao.core.designsystem.format.MonitorFormat
import dev.monitorcidadao.core.designsystem.format.quantidadePlural
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Cota
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.PatrimonioDeclarado
import dev.monitorcidadao.feature.perfil.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.OffsetDateTime

/**
 * Textos visíveis e acessíveis da seção Dinheiro (telas/02-dinheiro.md), derivados do `DinheiroDaPessoa` e
 * testáveis sem tela. Mesmas frases do iOS (`DinheiroTextos`). Dinheiro visual com
 * [MonitorFormat.moedaCompactaDetalhe]; falado com [MonitorFormat.moedaPorExtensoDetalhe].
 */
class DinheiroTextos(private val res: Resources, private val format: MonitorFormat) {
    private fun visual(valor: Dinheiro) = format.moedaCompactaDetalhe(valor.centavos)
    private fun falado(valor: Dinheiro) = format.moedaPorExtensoDetalhe(valor.centavos)
    private fun s(id: Int, vararg args: Any): String = res.getString(id, *args)

    // --- Seção e estados ---

    val titulo: String get() = s(R.string.perfil_secao_dinheiro)
    val carregando: String get() = s(R.string.dinheiro_carregando)
    val mensagemErro: String get() = s(R.string.dinheiro_erro)
    fun vazio(ano: Int) = s(R.string.dinheiro_vazio, ano)

    /** "Mostrando dados salvos de 19 de novembro de 2027" (D-25). */
    fun avisoCache(data: OffsetDateTime) = s(R.string.dinheiro_aviso_cache, format.dataLonga(data.toLocalDate()))

    // --- Cota ---

    fun tituloCota(ano: Int) = s(R.string.dinheiro_cota_titulo, ano)
    fun cotaVazia(ano: Int) = s(R.string.dinheiro_cota_vazio, ano)
    fun total(cota: Cota) = visual(cota.total)

    private fun mes(m: MesCota) = format.nomeMesMinusculo(m.mes.mes)

    /** "média de R$ 11,2 mil por mês, de janeiro a outubro"; com 1 mês só, "em janeiro" (sem média). */
    fun media(cota: Cota): String {
        val primeiro = cota.meses.firstOrNull() ?: return ""
        val ultimo = cota.meses.last()
        if (cota.meses.size == 1) return s(R.string.dinheiro_cota_um_mes, mes(primeiro))
        return s(R.string.dinheiro_cota_media, visual(cota.mediaMensal), mes(primeiro), mes(ultimo))
    }

    /** Total + média num elemento: "112,3 mil reais; média de 11,2 mil reais por mês, de janeiro a outubro". */
    fun totalFalado(cota: Cota): String {
        val primeiro = cota.meses.firstOrNull() ?: return falado(cota.total)
        val ultimo = cota.meses.last()
        if (cota.meses.size == 1) return s(R.string.dinheiro_cota_total_um_mes_a11y, falado(cota.total), mes(primeiro))
        return s(R.string.dinheiro_cota_total_a11y, falado(cota.total), falado(cota.mediaMensal), mes(primeiro), mes(ultimo))
    }

    /**
     * Resumo do gráfico (imagem): "Gasto da cota por mês em 2027, de janeiro a outubro. Maior em março,
     * 14,2 mil reais; menor em janeiro, 6,1 mil reais."
     */
    fun resumoGrafico(cota: Cota, ano: Int): String {
        val primeiro = cota.meses.firstOrNull() ?: return ""
        val ultimo = cota.meses.last()
        if (cota.meses.size == 1) return s(R.string.dinheiro_cota_grafico_resumo_um_mes, ano, mes(primeiro), falado(primeiro.valor))
        val maior = cota.meses.maxBy { it.valor }
        val menor = cota.meses.minBy { it.valor }
        return s(
            R.string.dinheiro_cota_grafico_resumo,
            ano, mes(primeiro), mes(ultimo), mes(maior), falado(maior.valor), mes(menor), falado(menor.valor),
        )
    }

    val grupoMeses: String get() = s(R.string.dinheiro_cota_meses_grupo)

    /** Barras do gráfico, com a altura relativa ao maior mês. */
    fun barras(cota: Cota): List<MonthBarItem> {
        val maior = cota.meses.maxOfOrNull { it.valor.centavos } ?: 0L
        return cota.meses.map { m ->
            MonthBarItem(
                testTag = DinheiroTags.mes(m.mes.texto),
                sigla = format.siglaMes(m.mes.mes),
                nome = format.nomeMes(m.mes.mes),
                valor = visual(m.valor),
                proporcao = if (maior > 0) m.valor.centavos.toFloat() / maior else 0f,
                accessibilityLabel = rotuloMes(m),
            )
        }
    }

    /** "Março, 14,2 mil reais". */
    fun rotuloMes(m: MesCota) = s(R.string.dinheiro_cota_mes_a11y, format.nomeMes(m.mes.mes), falado(m.valor))

    /** Título do painel: "Outubro: R$ 12,7 mil". */
    fun tituloDetalhe(m: MesCota) = s(R.string.dinheiro_cota_detalhe_titulo, format.nomeMes(m.mes.mes), visual(m.valor))

    /**
     * Corpo do painel (= anúncio da troca de mês): "Maior item: Passagens aéreas. Notas de outubro ainda podem
     * chegar nos próximos meses."; sem `nota`, só o maior item. `null` se o servidor não mandou nada.
     */
    fun restoDoDetalhe(m: MesCota): String? {
        val partes = listOfNotNull(m.maiorItem?.let { s(R.string.dinheiro_cota_detalhe_maior_item, it) }, m.nota)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return partes.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    /** Painel inteiro para o leitor: "Outubro: 12,7 mil reais. Maior item: …". */
    fun detalheFalado(m: MesCota): String {
        val titulo = s(R.string.dinheiro_cota_detalhe_titulo, format.nomeMes(m.mes.mes), falado(m.valor))
        val resto = restoDoDetalhe(m) ?: return titulo
        return s(R.string.dinheiro_cota_detalhe_a11y, titulo, resto)
    }

    // --- Para onde foi / Quem mais recebeu / Emendas (linhas) ---

    /** Uma linha de [dev.monitorcidadao.core.designsystem.component.ValueRow]. [cpf]: "CPF 111.222.333-00" (D-42). */
    data class Linha(val id: String, val titulo: String, val detalhe: String?, val valor: String, val label: String, val fracao: Float?, val cpf: String? = null)

    val tituloCategorias: String get() = s(R.string.dinheiro_categorias_titulo)

    /** Percentual inteiro, meio para cima, calculado no app (`centavos × 100 / total`). */
    fun categorias(cota: Cota): List<Linha> = cota.categorias.map { c ->
        Linha(
            id = c.id,
            titulo = c.nome,
            detalhe = null,
            valor = visual(c.valor),
            label = s(R.string.dinheiro_categoria_a11y, c.nome, falado(c.valor), percentual(c.valor, cota.total)),
            fracao = if (cota.total.centavos > 0) c.valor.centavos.toFloat() / cota.total.centavos else 0f,
        )
    }

    val tituloFornecedores: String get() = s(R.string.dinheiro_fornecedores_titulo)

    private fun notas(n: Int) = res.getQuantityString(R.plurals.dinheiro_notas, quantidadePlural(n), n)

    fun fornecedores(cota: Cota): List<Linha> = cota.fornecedores.map { f ->
        val notas = notas(f.notas)
        val categoria = f.categoria.lowercase(format.locale)
        val cpf = f.cpf?.let { s(R.string.dinheiro_fornecedor_cpf, it) }
        Linha(
            id = f.id,
            titulo = f.nome,
            detalhe = s(R.string.dinheiro_fornecedor_detalhe, f.categoria, notas),
            valor = visual(f.valor),
            label = if (cpf == null) {
                s(R.string.dinheiro_fornecedor_a11y, f.nome, categoria, notas, falado(f.valor))
            } else {
                s(R.string.dinheiro_fornecedor_cpf_a11y, f.nome, cpf, categoria, notas, falado(f.valor))
            },
            fracao = null,
            cpf = cpf,
        )
    }

    /** "Ver as 214 notas na Câmara" / "no Senado" (plural). */
    fun verNotas(total: Int, casa: Casa): String = res.getQuantityString(
        if (casa == Casa.Senado) R.plurals.dinheiro_ver_notas_senado else R.plurals.dinheiro_ver_notas_camara,
        quantidadePlural(total),
        total,
    )

    val tituloEmendas: String get() = s(R.string.dinheiro_emendas_titulo)
    val empenhadoRotulo: String get() = s(R.string.dinheiro_emendas_empenhado)
    val pagoRotulo: String get() = s(R.string.dinheiro_emendas_pago)
    fun valorVisual(valor: Dinheiro) = visual(valor)
    fun emendasVazio(ano: Int) = s(R.string.dinheiro_emendas_vazio, ano)

    /** D-22, valor primeiro: "8,4 milhões de reais, empenhados em emendas". */
    fun empenhadasFalado(e: Emendas) = s(R.string.dinheiro_emendas_empenhadas_a11y, falado(e.empenhadas))

    /** D-22: "3,1 milhões de reais, já pagos". */
    fun pagasFalado(e: Emendas) = s(R.string.dinheiro_emendas_pagas_a11y, falado(e.pagas))

    /** "37% do valor empenhado em emendas já foi pago". */
    fun progressoFalado(e: Emendas) = s(R.string.dinheiro_emendas_progresso_a11y, e.pagoPct)

    /** "37% pago. O resto depende do governo federal liberar."; 0% e 100% com texto próprio. */
    fun legendaEmendas(e: Emendas): String = when {
        e.pagoPct <= 0 -> s(R.string.dinheiro_emendas_legenda_nada)
        e.pagoPct >= 100 -> s(R.string.dinheiro_emendas_legenda_tudo)
        else -> s(R.string.dinheiro_emendas_legenda, e.pagoPct)
    }

    /** Destinos (D-28: somam o **pago**) + "Outros N destinos". Id = posição: a UF pode repetir ou faltar (D-47). */
    fun destinos(e: Emendas): List<Linha> {
        val linhas = e.porDestino.mapIndexed { i, d ->
            Linha(
                id = "${i + 1}",
                titulo = s(R.string.dinheiro_emenda_titulo, d.nome, d.area),
                detalhe = null,
                valor = visual(d.pagas),
                label = s(R.string.dinheiro_emenda_a11y, d.nome, d.area, falado(d.pagas)),
                fracao = null,
            )
        }
        val outros = e.outros ?: return linhas
        val titulo = res.getQuantityString(R.plurals.dinheiro_emendas_outros, quantidadePlural(outros.destinos), outros.destinos)
        return linhas + Linha(ID_OUTROS, titulo, null, visual(outros.pagas), s(R.string.dinheiro_emendas_outros_a11y, titulo, falado(outros.pagas)), null)
    }

    // --- Patrimônio ---

    val tituloPatrimonio: String get() = s(R.string.dinheiro_patrimonio_titulo)
    val patrimonioVazio: String get() = s(R.string.dinheiro_patrimonio_vazio)

    data class Bloco(val eleicao: Int, val legenda: String, val valor: String, val label: String)

    fun blocos(p: PatrimonioDeclarado): List<Bloco> = p.declaracoes.map { d ->
        Bloco(
            eleicao = d.eleicao,
            legenda = s(R.string.dinheiro_patrimonio_eleicao, d.eleicao),
            valor = visual(d.valor),
            label = s(R.string.dinheiro_patrimonio_bloco_a11y, falado(d.valor), d.eleicao),
        )
    }

    /**
     * "Alta de 27%. Quem declara é a própria candidata; o TSE publica, mas não confere os valores."
     * Variação omitida se `null`; "o próprio candidato" para cargo masculino.
     */
    fun notaPatrimonio(p: PatrimonioDeclarado, cargo: Cargo?): String {
        val quemDeclara = s(
            if (cargo != null && ehMasculino(cargo)) {
                R.string.dinheiro_patrimonio_quem_declara_masculino
            } else {
                R.string.dinheiro_patrimonio_quem_declara_feminino
            },
        )
        val variacao = p.variacaoPct ?: return quemDeclara
        val frase = when {
            variacao > 0 -> s(R.string.dinheiro_patrimonio_alta, variacao)
            variacao < 0 -> s(R.string.dinheiro_patrimonio_baixa, -variacao)
            else -> s(R.string.dinheiro_patrimonio_sem_variacao)
        }
        return s(R.string.dinheiro_frase_e_resto, frase, quemDeclara)
    }

    // --- Como ler e fontes ---

    val comoLerTitulo: String get() = s(R.string.dinheiro_como_ler_titulo)

    fun comoLer(casa: Casa) = s(if (casa == Casa.Senado) R.string.dinheiro_como_ler_senado else R.string.dinheiro_como_ler_camara)

    /** "Câmara dos Deputados (cota, atualizada em 19 de novembro de 2027)". */
    fun fonte(f: FonteDado): String {
        val cobre = when (f.cobre) {
            "cota" -> s(R.string.dinheiro_fonte_cobre_cota)
            "emendas" -> s(R.string.dinheiro_fonte_cobre_emendas)
            "patrimonio" -> s(R.string.dinheiro_fonte_cobre_patrimonio)
            else -> f.cobre
        }
        val frequencia = when (f.frequencia) {
            FonteDado.Frequencia.Diaria -> s(R.string.dinheiro_fonte_diaria, format.dataLonga(f.atualizadoEm.toLocalDate()))
            FonteDado.Frequencia.Semanal -> s(R.string.dinheiro_fonte_semanal)
            FonteDado.Frequencia.PorEleicao -> s(R.string.dinheiro_fonte_por_eleicao)
            is FonteDado.Frequencia.Desconhecida -> null
        }
        val detalhe = frequencia?.let { s(R.string.dinheiro_fonte_detalhe, cobre, it) } ?: cobre
        return s(R.string.dinheiro_fonte, f.nome, detalhe)
    }

    /** Visual: "Fontes: A (…) · B (…) · C (…)". */
    fun fontes(fontes: List<FonteDado>) =
        s(R.string.dinheiro_fontes, fontes.joinToString(s(R.string.perfil_numeros_fontes_separador)) { fonte(it) })

    /** Falado sem o "·": "Fontes: A (…), B (…) e C (…)". */
    fun fontesFaladas(fontes: List<FonteDado>) = s(R.string.dinheiro_fontes, format.listaFalada(fontes.map { fonte(it) }))

    companion object {
        /** Id da linha "Outros N destinos" (testTag `dinheiro_emendas_outros`). */
        const val ID_OUTROS = "outros"

        fun ehMasculino(cargo: Cargo): Boolean = when (cargo) {
            Cargo.DeputadoFederal, Cargo.Senador -> true
            Cargo.DeputadaFederal, Cargo.Senadora -> false
        }

        /** Inteiro, meio para cima: `parte × 100 / total` (0 com total 0). */
        fun percentual(parte: Dinheiro, total: Dinheiro): Int {
            if (total.centavos <= 0) return 0
            return BigDecimal.valueOf(parte.centavos).multiply(BigDecimal(100))
                .divide(BigDecimal.valueOf(total.centavos), 0, RoundingMode.HALF_UP).toInt()
        }
    }
}

@Composable
internal fun rememberDinheiroTextos(): DinheiroTextos {
    val res = LocalResources.current
    val format = rememberMonitorFormat()
    return remember(res, format) { DinheiroTextos(res, format) }
}
