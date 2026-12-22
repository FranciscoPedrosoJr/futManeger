package com.futmaneger.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Meta geral da temporada, uma por tecnico e clube. {@code valorBase} guarda o ponto de partida
 * (forca media do elenco ou arrecadacao de referencia) e {@code valorAlvo} o que precisa ser superado.
 */
@Entity
@Table(name = "meta_geral_temporada",
        uniqueConstraints = @UniqueConstraint(name = "uk_meta_geral",
                columnNames = {"tecnico_id", "clube_id", "temporada_id"}))
public class MetaGeralEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Column(name = "clube_id", nullable = false)
    private Long clubeId;

    @Column(name = "temporada_id", nullable = false)
    private Long temporadaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMetaGeral tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMeta status = StatusMeta.EM_ANDAMENTO;

    @Column(name = "valor_base", nullable = false, precision = 19, scale = 2)
    private BigDecimal valorBase;

    @Column(name = "valor_alvo", nullable = false, precision = 19, scale = 2)
    private BigDecimal valorAlvo;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm = LocalDateTime.now();

    @Column(name = "avaliada_em")
    private LocalDateTime avaliadaEm;

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public Long getTemporadaId() { return temporadaId; }
    public void setTemporadaId(Long temporadaId) { this.temporadaId = temporadaId; }
    public TipoMetaGeral getTipo() { return tipo; }
    public void setTipo(TipoMetaGeral tipo) { this.tipo = tipo; }
    public StatusMeta getStatus() { return status; }
    public void setStatus(StatusMeta status) { this.status = status; }
    public BigDecimal getValorBase() { return valorBase; }
    public void setValorBase(BigDecimal valorBase) { this.valorBase = valorBase; }
    public BigDecimal getValorAlvo() { return valorAlvo; }
    public void setValorAlvo(BigDecimal valorAlvo) { this.valorAlvo = valorAlvo; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public LocalDateTime getAvaliadaEm() { return avaliadaEm; }
    public void setAvaliadaEm(LocalDateTime avaliadaEm) { this.avaliadaEm = avaliadaEm; }
}