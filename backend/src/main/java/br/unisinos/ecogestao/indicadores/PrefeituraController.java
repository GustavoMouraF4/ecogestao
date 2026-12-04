package br.unisinos.ecogestao.indicadores;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/prefeitura")
class PrefeituraController {

    private final IndicadoresService service;

    PrefeituraController(IndicadoresService service) {
        this.service = service;
    }

    private LocalDate mes(LocalDate mes) {
        return mes == null ? service.mesCorrente() : mes.withDayOfMonth(1);
    }

    @GetMapping("/indicadores")
    IndicadoresService.Painel indicadores(@RequestParam(required = false)
                                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        return service.painel(mes(mes));
    }

    @GetMapping("/bairros")
    List<IndicadoresService.BairroView> bairros(@RequestParam(required = false)
                                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        return service.bairros(mes(mes));
    }

    @GetMapping("/cooperativas")
    List<IndicadoresService.CooperativaView> cooperativas(@RequestParam(required = false)
                                                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        return service.cooperativas(mes(mes));
    }

    @GetMapping("/relatorio/consema")
    ResponseEntity<byte[]> consema(@RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        LocalDate m = mes(mes);
        byte[] csv = ("\uFEFF" + service.relatorioConsema(m)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"consema-massa-recuperada-" + m + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }
}
