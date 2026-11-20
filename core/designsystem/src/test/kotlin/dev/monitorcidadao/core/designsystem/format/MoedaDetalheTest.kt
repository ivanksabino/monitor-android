package dev.monitorcidadao.core.designsystem.format

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Variante "com detalhe" da seção Dinheiro (02-dinheiro.md § Formatação de dinheiro): a mesma tabela de casos
 * do contrato nas duas plataformas, mais os meses do gráfico.
 */
@RunWith(RobolectricTestRunner::class)
class MoedaDetalheTest {
    private val format = MonitorFormat(RuntimeEnvironment.getApplication().resources)

    private fun caso(centavos: Long, visual: String, falado: String) {
        assertEquals("visual de $centavos", visual, format.moedaCompactaDetalhe(centavos))
        assertEquals("falado de $centavos", falado, format.moedaPorExtensoDetalhe(centavos))
    }

    @Test
    fun `tabela do contrato`() {
        caso(11_234_018, "R$ 112,3 mil", "112,3 mil reais")
        caso(15_400_090, "R$ 154 mil", "154 mil reais")
        caso(124_000_000, "R$ 1,24 mi", "1,24 milhão de reais")
        caso(90_000_000, "R$ 900 mil", "900 mil reais")
        caso(99_996_000, "R$ 1 mi", "1 milhão de reais")
    }

    @Test
    fun `abaixo de mil em reais inteiros`() {
        caso(95_000, "R$ 950", "950 reais")
        caso(100, "R$ 1", "1 real")
        caso(0, "R$ 0", "0 reais")
        caso(95_050, "R$ 951", "951 reais")
        // 999,96 reais arredonda para mil e troca de escala.
        caso(99_996, "R$ 1 mil", "1 mil reais")
    }

    @Test
    fun `mil com uma casa e sem virgula zero`() {
        caso(1_123_402, "R$ 11,2 mil", "11,2 mil reais")
        caso(1_200_000, "R$ 12 mil", "12 mil reais")
        caso(1_271_863, "R$ 12,7 mil", "12,7 mil reais")
        caso(610_554, "R$ 6,1 mil", "6,1 mil reais")
        // Meio para cima: 12,95 mil → 13 mil.
        caso(1_295_000, "R$ 13 mil", "13 mil reais")
    }

    @Test
    fun `milhao e bilhao com ate duas casas e plural pela parte inteira`() {
        caso(840_000_000, "R$ 8,4 mi", "8,4 milhões de reais")
        caso(310_000_000, "R$ 3,1 mi", "3,1 milhões de reais")
        caso(120_000_000, "R$ 1,2 mi", "1,2 milhão de reais")
        caso(100_000_000, "R$ 1 mi", "1 milhão de reais")
        caso(1_210_000_000, "R$ 12,1 mi", "12,1 milhões de reais")
        caso(123_456_000_000, "R$ 1,23 bi", "1,23 bilhão de reais")
        // 999,996 mi arredonda para 1.000 mi e vira bilhão.
        caso(99_999_600_000, "R$ 1 bi", "1 bilhão de reais")
    }

    @Test
    fun `municipios das emendas seguem a regra unica`() {
        caso(60_000_000, "R$ 600 mil", "600 mil reais")
        caso(40_000_000, "R$ 400 mil", "400 mil reais")
    }

    @Test
    fun `meses por extenso e sigla`() {
        assertEquals("Outubro", format.nomeMes(10))
        assertEquals("março", format.nomeMesMinusculo(3))
        assertEquals("Março", format.nomeMes(3))
        assertEquals("J", format.siglaMes(1))
        assertEquals("F", format.siglaMes(2))
    }
}
