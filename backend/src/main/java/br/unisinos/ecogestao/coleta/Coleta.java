package br.unisinos.ecogestao.coleta;

import br.unisinos.ecogestao.shared.Material;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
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
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "coleta")
class Coleta {

    @Embeddable
    static class Item {
        @Enumerated(EnumType.STRING)
        @Column(name = "material", nullable = false)
        private Material material;

        @Column(name = "peso_kg", nullable = false)
        private BigDecimal pesoKg;

        protected Item() { }

        Item(Material material, BigDecimal pesoKg) {
            this.material = material;
            this.pesoKg = pesoKg;
        }

        Material getMaterial() { return material; }
        BigDecimal getPesoKg() { return pesoKg; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parada_id", nullable = false, unique = true)
    private long paradaId;

    @Column(name = "cooperativa_id", nullable = false)
    private long cooperativaId;

    @Column(name = "registrada_em", nullable = false)
    private Instant registradaEm;

    @Column(name = "peso_total_kg", nullable = false)
    private BigDecimal pesoTotalKg;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "coleta_item", joinColumns = @JoinColumn(name = "coleta_id"))
    private List<Item> itens = new ArrayList<>();

    protected Coleta() { }

    Coleta(long paradaId, long cooperativaId, Instant registradaEm, List<Item> itens) {
        this.paradaId = paradaId;
        this.cooperativaId = cooperativaId;
        this.registradaEm = registradaEm;
        this.itens = new ArrayList<>(itens);
        this.pesoTotalKg = itens.stream().map(Item::getPesoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    Long getId() { return id; }
    long getParadaId() { return paradaId; }
    long getCooperativaId() { return cooperativaId; }
    Instant getRegistradaEm() { return registradaEm; }
    BigDecimal getPesoTotalKg() { return pesoTotalKg; }
    List<Item> getItens() { return itens; }
}
