package dev.monitorcidadao.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ícones de traço do protótipo (24×24, traço 2, pontas arredondadas), sem depender do
 * material-icons-extended. A cor vem do `tint` do `Icon`. Sempre decorativos ou com label no controle.
 */
object MonitorIcons {
    val Voltar: ImageVector by lazy { stroke("voltar", "M19 12H5", "M12 19l-7-7 7-7") }
    val Compartilhar: ImageVector by lazy {
        stroke("compartilhar", "M4 12v8a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-8", "M16 6l-4-4-4 4", "M12 2v13")
    }
    val Sino: ImageVector by lazy {
        stroke("sino", "M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    }
    val ChevronDireita: ImageVector by lazy { stroke("chevron_direita", "M9 6l6 6-6 6") }
    val Inicio: ImageVector by lazy { stroke("inicio", "M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z") }
    val Explorar: ImageVector by lazy { stroke("explorar", "M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0", "M20 20l-3.5-3.5") }
    val Entenda: ImageVector by lazy {
        stroke("entenda", "M2 5h7a3 3 0 0 1 3 3v12a2 2 0 0 0-2-2H2z", "M22 5h-7a3 3 0 0 0-3 3v12a2 2 0 0 1 2-2h8z")
    }
    val Participe: ImageVector by lazy {
        stroke("participe", "M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M8.5 12l2.5 2.5L16 9.5")
    }
    /** Nuvem cortada (aviso "Mostrando dados salvos"), equivalente ao `icloud.slash` do iOS. */
    val SemNuvem: ImageVector by lazy {
        stroke(
            "sem_nuvem",
            "M2 2l20 20",
            "M5.782 5.782A7 7 0 0 0 9 19h8.5a4.5 4.5 0 0 0 1.307-.193",
            "M21.532 16.5A4.5 4.5 0 0 0 17.5 10h-1.79A7.008 7.008 0 0 0 10 5.07",
        )
    }
    /** Seta diagonal (link para fora do app, "Ver as notas"). */
    val LinkExterno: ImageVector by lazy { stroke("link_externo", "M7 17L17 7", "M8 7h9v9") }

    /** Marca de selecionado (lista de meses em fonte grande: a seleção não fica só na cor). */
    /** Alfinete de "Seu estado" (Explorar). */
    val Alfinete: ImageVector by lazy {
        stroke("alfinete", "M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z", "M9.5 9.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0")
    }

    /** "x" de limpar/fechar. */
    val Fechar: ImageVector by lazy { stroke("fechar", "M6 6l12 12", "M18 6L6 18") }
    val Check: ImageVector by lazy { stroke("check", "M5 12.5l4.5 4.5L19 7.5") }
    val Voce: ImageVector by lazy { stroke("voce", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0", "M4 21a8 8 0 0 1 16 0") }

    /** Lixeira ("Apagar dados deste aparelho", aba Você). Decorativa: o texto do botão já diz. */
    val Lixeira: ImageVector by lazy {
        stroke("lixeira", "M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12", "M9 7V4h6v3")
    }

    /** Link externo com caixa (linhas do Participe). */
    val AbrirFora: ImageVector by lazy {
        stroke("abrir_fora", "M14 4h6v6", "M20 4L10 14", "M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5")
    }

    private fun stroke(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            paths.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
