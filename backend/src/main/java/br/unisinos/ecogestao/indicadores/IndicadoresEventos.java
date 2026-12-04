package br.unisinos.ecogestao.indicadores;

import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import br.unisinos.ecogestao.shared.eventos.PontosCreditados;
import br.unisinos.ecogestao.shared.eventos.RotaGerada;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Mantém as agregações dos painéis a partir dos eventos operacionais. Idempotente por eventoId. */
@Component
class IndicadoresEventos {

    private final IndicadoresDao dao;
    private final Relogio relogio;

    IndicadoresEventos(IndicadoresDao dao, Relogio relogio) {
        this.dao = dao;
        this.relogio = relogio;
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CacheEvict(cacheNames = IndicadoresService.CACHE, allEntries = true)
    void aoRegistrarColeta(ColetaRegistrada e) {
        if (!dao.registrarEvento(e.eventoId())) {
            return;
        }
        LocalDate mes = relogio.mesRef(e.ocorridoEm());
        dao.somarMassaBairro(e.bairro(), mes, e.pesoTotalKg());
        dao.contarDomicilio(e.cidadaoId(), e.bairro(), mes);
        e.itens().forEach(i -> dao.somarMaterial(e.bairro(), mes, i.material(), i.pesoKg()));
        dao.somarCooperativa(e.cooperativaId(), mes, 1, e.pesoTotalKg(), BigDecimal.ZERO);
        dao.somarDia(relogio.data(e.ocorridoEm()), e.pesoTotalKg());
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CacheEvict(cacheNames = IndicadoresService.CACHE, allEntries = true)
    void aoGerarRota(RotaGerada e) {
        if (!dao.registrarEvento(e.eventoId())) {
            return;
        }
        dao.somarCooperativa(e.cooperativaId(), e.data().withDayOfMonth(1), 0, BigDecimal.ZERO,
                BigDecimal.valueOf(e.distanciaKm()).setScale(2, RoundingMode.HALF_UP));
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CacheEvict(cacheNames = IndicadoresService.CACHE, allEntries = true)
    void aoCreditarPontos(PontosCreditados e) {
        if (!dao.registrarEvento(e.eventoId())) {
            return;
        }
        dao.marcarAtivo(e.cidadaoId(), relogio.mesRef(e.ocorridoEm()));
    }
}
