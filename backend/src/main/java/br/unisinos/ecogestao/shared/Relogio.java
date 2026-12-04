package br.unisinos.ecogestao.shared;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.DayOfWeek;

/** Data e hora no fuso do município. Centraliza "hoje", "mês de referência" e "semana de referência". */
@Component
public class Relogio {

    private final ZoneId fuso;
    private final Clock clock;

    public Relogio(@Value("${ecogestao.fuso:America/Sao_Paulo}") String fuso) {
        this.fuso = ZoneId.of(fuso);
        this.clock = Clock.system(this.fuso);
    }

    public ZoneId fuso() {
        return fuso;
    }

    public Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    public LocalDate hoje() {
        return LocalDate.now(clock);
    }

    public LocalDate mesRef() {
        return hoje().withDayOfMonth(1);
    }

    public LocalDate mesRef(Instant instante) {
        return instante.atZone(fuso).toLocalDate().withDayOfMonth(1);
    }

    /** Segunda-feira da semana corrente. */
    public LocalDate semanaRef() {
        return hoje().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public LocalDate data(Instant instante) {
        return instante.atZone(fuso).toLocalDate();
    }
}
