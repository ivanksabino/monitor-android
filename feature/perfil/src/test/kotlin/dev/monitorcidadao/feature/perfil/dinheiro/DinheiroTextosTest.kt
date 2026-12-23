package dev.monitorcidadao.feature.perfil.dinheiro

import dev.monitorcidadao.core.designsystem.format.MonitorFormat
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.Fornecedor
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.OutrosDestinos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.OffsetDateTime

/** Frases da seção Dinheiro com as strings reais (mesmos textos do iOS e do contrato 02-dinheiro.md). */
@RunWith(RobolectricTestRunner::class)
class DinheiroTextosTest {
    private val res = RuntimeEnvironment.getApplication().resources
    private val textos = DinheiroTextos(res, MonitorFormat(res))
    private val cota = AmostrasDinheiro.cota()

    @Test
    fun `cota da Ana como no design`() {
        assertEquals("R$ 112,3 mil", textos.total(cota))
        assertEquals("média de R$ 11,2 mil por mês, de janeiro a outubro", textos.media(cota))
        assertEquals("Outubro: R$ 12,7 mil", textos.tituloDetalhe(cota.meses.last()))
        assertEquals(
            "Maior item: Passagens aéreas. Notas de outubro ainda podem chegar nos próximos meses.",
            textos.restoDoDetalhe(cota.meses.last()),
        )
        assertEquals("Maior item: Passagens aéreas.", textos.restoDoDetalhe(cota.meses[1]))
        assertEquals(listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O"), textos.barras(cota).map { it.sigla })
        assertEquals(1f, textos.barras(cota)[2].proporcao)
        assertEquals("dinheiro_cota_mes_2027-03", textos.barras(cota)[2].testTag)
    }

    @Test
    fun `cota com um mes so fala em janeiro, sem media`() {
        val um = cota.copy(meses = AmostrasDinheiro.meses(ate = 1))
        assertEquals("em janeiro", textos.media(um))
        assertEquals("112,3 mil reais; em janeiro", textos.totalFalado(um))
        assertEquals("Gasto da cota em 2027: só janeiro, 6,1 mil reais.", textos.resumoGrafico(um, 2027))
    }

    @Test
    fun `detalhe sem maior item nem nota nao tem resto`() {
        val mes = MesCota(AnoMes(2027, 2), Dinheiro(979_137), null, " ")
        assertNull(textos.restoDoDetalhe(mes))
        assertEquals("Fevereiro: 9,8 mil reais", textos.detalheFalado(mes))
    }

    @Test
    fun `percentual inteiro meio para cima calculado no app`() {
        assertEquals(43, DinheiroTextos.percentual(Dinheiro(4_811_722), Dinheiro(11_234_018)))
        assertEquals(50, DinheiroTextos.percentual(Dinheiro(1), Dinheiro(2)))
        assertEquals(0, DinheiroTextos.percentual(Dinheiro(1), Dinheiro(0)))
        assertEquals(
            listOf(43, 22, 14, 12, 4, 6),
            textos.categorias(cota).map { it.label.substringAfterLast(", ").removeSuffix("% da cota").toInt() },
        )
    }

    @Test
    fun `plural de notas e destinos`() {
        val umaNota = cota.copy(fornecedores = listOf(Fornecedor("f", "Loja Ltda", "Escritório", 1, Dinheiro(100_000))))
        assertEquals("Escritório · 1 nota", textos.fornecedores(umaNota).single().detalhe)
        assertEquals("Loja Ltda, escritório, 1 nota, 1 mil reais", textos.fornecedores(umaNota).single().label)
        assertEquals("Ver a 1 nota na Câmara", textos.verNotas(1, Casa.Camara))
        assertEquals("Ver as 176 notas no Senado", textos.verNotas(176, Casa.Senado))
        val umDestino = Emendas(Dinheiro(1), Dinheiro(1), 50, emptyList(), OutrosDestinos(1, Dinheiro(40_000_000)))
        assertEquals("Outro destino", textos.destinos(umDestino).single().titulo)
        assertEquals("Outro destino, 400 mil reais pagos", textos.destinos(umDestino).single().label)
    }

    /** D-47: a mesma UF em duas linhas; a identidade é a posição. */
    @Test
    fun `destinos com UF repetida e UF nula`() {
        val linhas = textos.destinos(AmostrasDinheiro.emendas())

        assertEquals(listOf("1", "2", "3", DinheiroTextos.ID_OUTROS), linhas.map { it.id })
        assertEquals(
            listOf("Paraíba · saúde", "Paraíba · educação", "Vários estados · assistência social", "Outros 2 destinos"),
            linhas.map { it.titulo },
        )
        assertEquals("Paraíba, saúde, 2,4 milhões de reais pagos", linhas[0].label)
        assertEquals("Vários estados, assistência social, 100 mil reais pagos", linhas[2].label)
    }

    /** D-42: nome, CPF, categoria, notas, valor. */
    @Test
    fun `fornecedor com e sem CPF`() {
        val linhas = textos.fornecedores(AmostrasDinheiro.parcial().cota!!)

        assertEquals("CPF 111.222.333-00", linhas[1].cpf)
        assertEquals("Divulgação · 9 notas", linhas[1].detalhe)
        assertEquals("Joana Teles Prado, CPF 111.222.333-00, divulgação, 9 notas, 18,2 mil reais", linhas[1].label)
        assertNull(linhas[0].cpf)
        assertEquals("Agência Voa Mais Ltda, passagens, 31 notas, 29,7 mil reais", linhas[0].label)
    }

    @Test
    fun `legenda das emendas em 0, meio e 100 por cento`() {
        val e = AmostrasDinheiro.emendas()
        assertEquals("37% pago. O resto depende do governo federal liberar.", textos.legendaEmendas(e))
        assertEquals("Nada pago ainda. O pagamento depende do governo federal liberar.", textos.legendaEmendas(e.copy(pagoPct = 0)))
        assertEquals("Tudo pago.", textos.legendaEmendas(e.copy(pagoPct = 100)))
    }

    @Test
    fun `patrimonio sem variacao`() {
        assertEquals(
            "Sem variação. Quem declara é a própria candidata; o TSE publica, mas não confere os valores.",
            textos.notaPatrimonio(AmostrasDinheiro.patrimonio(variacaoPct = 0), null),
        )
    }

    @Test
    fun `fontes no visual com ponto medio e falado em lista, frequencia desconhecida so com o que cobre`() {
        assertEquals(
            "Fontes: Câmara dos Deputados (cota, atualizada em 19 de novembro de 2027) · Portal da Transparência (emendas, semanal) · TSE (patrimônio, a cada eleição)",
            textos.fontes(AmostrasDinheiro.fontes),
        )
        val estranha = FonteDado("bens", "Cartório", FonteDado.Frequencia.Desconhecida("mensal"), OffsetDateTime.parse("2027-11-01T06:00:00-03:00"))
        assertEquals("Cartório (bens)", textos.fonte(estranha))
        assertEquals("Mostrando dados salvos de 1º de novembro de 2027", textos.avisoCache(estranha.atualizadoEm))
    }
}
