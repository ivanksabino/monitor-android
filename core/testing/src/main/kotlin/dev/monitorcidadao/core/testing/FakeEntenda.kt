package dev.monitorcidadao.core.testing

import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.BlocoEntenda
import dev.monitorcidadao.domain.BlocoLeitura
import dev.monitorcidadao.domain.ConteudoDaEsfera
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.FonteLeitura
import dev.monitorcidadao.domain.Leitura
import dev.monitorcidadao.domain.LeituraResumo
import dev.monitorcidadao.domain.LinkEntenda
import dev.monitorcidadao.domain.MitoOuVerdade
import dev.monitorcidadao.domain.Poder
import dev.monitorcidadao.domain.PoderNaEsfera
import dev.monitorcidadao.domain.TipoBlocoEntenda
import dev.monitorcidadao.domain.repository.EntendaRepository
import dev.monitorcidadao.domain.repository.PoliticaRede
import java.time.OffsetDateTime

/** Conteúdo fictício do Entenda: os mesmos textos da fixture `entenda.json` (resumidos onde não importam). */
object AmostrasEntenda {
    private fun blocos(faz: String, naoFaz: String?, deve: String?, pode: String) = listOfNotNull(
        BlocoEntenda(TipoBlocoEntenda.Faz, faz),
        naoFaz?.let { BlocoEntenda(TipoBlocoEntenda.NaoFaz, it) },
        deve?.let { BlocoEntenda(TipoBlocoEntenda.Deve, it) },
        BlocoEntenda(TipoBlocoEntenda.VocePode, pode),
    )

    val federal = ConteudoDaEsfera(
        esfera = Esfera.Federal,
        onde = "Brasil",
        nota = "É o nível que o Monitor acompanha: Câmara e Senado.",
        poderes = listOf(
            PoderNaEsfera(
                Poder.Executivo, "Presidência da República", "Presidente, vice e ministérios", true,
                blocos(
                    "Executa as políticas nacionais e o orçamento federal. Propõe leis, sanciona ou veta.",
                    "Cuidar do posto de saúde do seu bairro: isso é da prefeitura.",
                    "Publicar os gastos no Portal da Transparência e prestar contas ao Congresso, com ajuda do TCU.",
                    "Pedir qualquer informação pública pelo Fala.BR. A resposta tem prazo de 20 dias, prorrogável por mais 10.",
                ),
                null,
            ),
            PoderNaEsfera(
                Poder.Legislativo, "Congresso Nacional", "513 deputados federais e 81 senadores", true,
                blocos(
                    "Cria as leis federais, aprova o orçamento da União e fiscaliza o governo com ajuda do TCU.",
                    "Executar obras ou contratar serviços.",
                    "Fazer sessões públicas e divulgar as votações nominais e os gastos da cota de cada parlamentar.",
                    "Propor ideias no e-Cidadania.",
                ),
                LinkEntenda(DestinoEntenda.Explorar, "Ver a bancada do seu estado"),
            ),
            PoderNaEsfera(
                Poder.Judiciario, "STF, STJ e Justiça Federal", "Ministros e juízes federais", true,
                blocos(
                    "Julga causas que envolvem a União e decide se uma lei respeita a Constituição.",
                    "Agir por conta própria: só julga quando alguém leva o caso.",
                    "Julgar em público e explicar cada decisão.",
                    "Entrar no Juizado Especial Federal sem advogado.",
                ),
                null,
            ),
        ),
        mito = MitoOuVerdade(
            "Deputado federal traz dinheiro para a cidade?",
            "Em parte. Ele indica emendas ao orçamento; quem executa o gasto é o governo federal, o estado ou a prefeitura.",
        ),
    )

    val estadual = ConteudoDaEsfera(
        esfera = Esfera.Estadual,
        onde = null,
        nota = "Aqui é para entender e saber onde cobrar. O Monitor acompanha só o Congresso.",
        poderes = listOf(
            PoderNaEsfera(Poder.Executivo, "Governo do estado", "Governador, vice e secretarias", true, blocos("Cuida da segurança pública.", "Coleta de lixo.", "Publicar os gastos.", "Pedir dados pela Lei de Acesso."), null),
            PoderNaEsfera(Poder.Legislativo, "Assembleia Legislativa", "Deputados estaduais", true, blocos("Cria as leis estaduais.", "Mudar leis federais.", "Fazer sessões públicas.", "Assistir às sessões."), null),
            PoderNaEsfera(Poder.Judiciario, "Tribunal de Justiça", "Desembargadores e juízes estaduais", true, blocos("Julga casos do dia a dia.", "Julgar causas contra a União.", "Julgar em público.", "Entrar no Juizado Especial Cível."), null),
        ),
        mito = MitoOuVerdade("A polícia que patrulha a rua é federal?", "Não. Polícia Militar e Polícia Civil são do estado."),
    )

    val municipal = ConteudoDaEsfera(
        esfera = Esfera.Municipal,
        onde = "Sua cidade",
        nota = "Aqui é para entender e saber onde cobrar. O Monitor acompanha só o Congresso.",
        poderes = listOf(
            PoderNaEsfera(Poder.Executivo, "Prefeitura", "Prefeito(a), vice e secretarias", true, blocos("Cuida das UBS.", "Criar leis sozinha.", "Publicar os gastos.", "Registrar reclamação na ouvidoria."), null),
            PoderNaEsfera(Poder.Legislativo, "Câmara Municipal", "Vereadores eleitos na cidade", true, blocos("Cria as leis da cidade.", "Asfaltar ruas.", "Fazer sessões públicas.", "Propor lei de interesse da cidade."), null),
            PoderNaEsfera(
                Poder.Judiciario, "Não existe Judiciário municipal", "", false,
                blocos(
                    "Casos da cidade vão para a Justiça estadual (Tribunal de Justiça).",
                    null,
                    null,
                    "Procurar o Juizado Especial da sua comarca.",
                ),
                null,
            ),
        ),
        mito = MitoOuVerdade(
            "Vereador pode tapar o buraco da minha rua?",
            "Não diretamente. Ele pode mandar uma indicação à prefeitura e cobrar; quem executa a obra é o Executivo.",
        ),
    )

    val leituras = listOf(
        LeituraResumo("direitos-e-deveres", "Seus direitos e deveres como cidadão"),
        LeituraResumo("lei-de-acesso", "Como pedir informação pública (Lei de Acesso)"),
        LeituraResumo("quem-resolve", "Quem resolve? Do buraco na rua ao INSS"),
    )

    val atualizadoEm: OffsetDateTime = OffsetDateTime.parse("2027-03-12T18:40:00-03:00")

    fun conteudo(esferas: List<ConteudoDaEsfera> = listOf(federal, estadual, municipal)) =
        ConteudoEntenda(esferas, leituras, atualizadoEm)

    fun leitura(id: String = "quem-resolve") = Leitura(
        id = id,
        titulo = "Quem resolve? Do buraco na rua ao INSS",
        atualizadoEm = atualizadoEm,
        blocos = listOf(
            BlocoLeitura.Titulo("Buraco na rua, lixo, iluminação"),
            BlocoLeitura.Item("Prefeitura (secretaria de obras ou serviços urbanos)."),
            BlocoLeitura.Paragrafo("Se não resolver, o vereador pode cobrar."),
        ),
        fontes = listOf(
            FonteLeitura("Constituição Federal", "https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm"),
            FonteLeitura("Lei de Acesso à Informação (Lei 12.527/2011)", "https://www.planalto.gov.br/ccivil_03/_ato2011-2014/2011/lei/l12527.htm"),
        ),
    )
}

/** Cache em memória + rede programável ([revalidarCom], [revalidarLeituraCom]); conta as idas à rede. */
class FakeEntendaRepository(
    var salvo: ConteudoEntenda? = null,
    val leiturasSalvas: MutableMap<String, Leitura> = mutableMapOf(),
) : EntendaRepository {
    var revalidarCom: suspend () -> ConteudoEntenda = { AmostrasEntenda.conteudo() }
    var revalidarLeituraCom: suspend (String) -> Leitura = { AmostrasEntenda.leitura(it) }
    var revalidacoes = 0
        private set
    val leiturasPedidas = mutableListOf<String>()

    override suspend fun entendaSalvo(): ConteudoEntenda? = salvo

    override suspend fun revalidarEntenda(politica: PoliticaRede): ConteudoEntenda {
        revalidacoes++
        return revalidarCom().also { salvo = it }
    }

    override suspend fun leituraSalva(id: String): Leitura? = leiturasSalvas[id]

    override suspend fun revalidarLeitura(id: String, politica: PoliticaRede): Leitura {
        leiturasPedidas += id
        return revalidarLeituraCom(id).also { leiturasSalvas[id] = it }
    }

    companion object {
        val semConexao: suspend () -> ConteudoEntenda = { throw AppException(AppError.SemConexao) }
    }
}
