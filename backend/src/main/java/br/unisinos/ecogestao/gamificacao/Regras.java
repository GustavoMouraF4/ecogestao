package br.unisinos.ecogestao.gamificacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/**
 * Regras de pontuação da SPEC, seção 7.
 * <ul>
 *   <li>pontos = 10 × kg entregues + 40 × coletas concluídas + recompensas de missão;</li>
 *   <li>o nível N começa em 500 × (N − 1) pontos;</li>
 *   <li>ofensiva: dias consecutivos com atividade; zera após 48 h sem atividade.</li>
 * </ul>
 */
final class Regras {

    static final int PONTOS_POR_KG = 10;
    static final int PONTOS_POR_COLETA = 40;
    static final int PONTOS_POR_NIVEL = 500;
    static final Duration JANELA_OFENSIVA = Duration.ofHours(48);

    private Regras() { }

    /** 10 × kg (arredondado ao inteiro) + 40. */
    static int pontosDaColeta(BigDecimal kg) {
        return kg.multiply(BigDecimal.valueOf(PONTOS_POR_KG)).setScale(0, RoundingMode.HALF_UP).intValueExact()
                + PONTOS_POR_COLETA;
    }

    static int nivel(int pontos) {
        return Math.max(0, pontos) / PONTOS_POR_NIVEL + 1;
    }

    static int inicioDoNivel(int nivel) {
        return PONTOS_POR_NIVEL * (nivel - 1);
    }

    static String tituloDoNivel(int nivel) {
        return switch (nivel) {
            case 1 -> "Iniciante da Separação";
            case 2 -> "Aprendiz da Reciclagem";
            case 3 -> "Separador Dedicado";
            case 4 -> "Guardião do Bairro";
            default -> "Mestre da Reciclagem";
        };
    }
}
