package br.unisinos.ecogestao.agendamento;

import br.unisinos.ecogestao.shared.Material;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

@Entity
@Table(name = "agendamento")
class Agendamento {

    enum Status { PENDENTE, ROTEIRIZADO, ATENDIDO, CANCELADO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cidadao_id", nullable = false)
    private long cidadaoId;

    @Column(name = "endereco_id", nullable = false)
    private long enderecoId;

    @Column(name = "data_solicitada", nullable = false)
    private LocalDate dataSolicitada;

    @Column(name = "janela_inicio", nullable = false)
    private LocalTime janelaInicio;

    @Column(name = "janela_fim", nullable = false)
    private LocalTime janelaFim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "peso_estimado_kg")
    private BigDecimal pesoEstimadoKg;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "agendamento_material", joinColumns = @JoinColumn(name = "agendamento_id"))
    @Column(name = "material")
    @Enumerated(EnumType.STRING)
    private Set<Material> materiais = EnumSet.noneOf(Material.class);

    protected Agendamento() { }

    Agendamento(long cidadaoId, long enderecoId, LocalDate data, LocalTime inicio, LocalTime fim,
                Set<Material> materiais, BigDecimal pesoEstimadoKg, Instant criadoEm) {
        this.cidadaoId = cidadaoId;
        this.enderecoId = enderecoId;
        this.dataSolicitada = data;
        this.janelaInicio = inicio;
        this.janelaFim = fim;
        this.materiais = EnumSet.copyOf(materiais);
        this.pesoEstimadoKg = pesoEstimadoKg;
        this.status = Status.PENDENTE;
        this.criadoEm = criadoEm;
    }

    void marcar(Status novo) {
        if (status == Status.ATENDIDO || status == Status.CANCELADO) {
            return;
        }
        this.status = novo;
    }

    Long getId() { return id; }
    long getCidadaoId() { return cidadaoId; }
    long getEnderecoId() { return enderecoId; }
    LocalDate getDataSolicitada() { return dataSolicitada; }
    LocalTime getJanelaInicio() { return janelaInicio; }
    LocalTime getJanelaFim() { return janelaFim; }
    Status getStatus() { return status; }
    BigDecimal getPesoEstimadoKg() { return pesoEstimadoKg; }
    Instant getCriadoEm() { return criadoEm; }
    Set<Material> getMateriais() { return materiais; }
}
