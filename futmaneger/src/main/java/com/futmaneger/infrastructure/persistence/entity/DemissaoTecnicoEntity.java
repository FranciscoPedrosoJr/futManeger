package com.futmaneger.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Registro de demissao. Vale como veto do clube na temporada em que ocorreu e, enquanto
 * {@code pendente}, habilita o tecnico a escolher um novo clube.
 */
@Entity
@Table(name = "demissao_tecnico")
public class DemissaoTecnicoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Column(name = "clube_id", nullable = false)
    private Long clubeId;

    @Column(name = "clube_nome")
    private String clubeNome;

    @Column(name = "temporada_id")
    private Long temporadaId;

    @Column(nullable = false)
    private boolean pendente = true;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public String getClubeNome() { return clubeNome; }
    public void setClubeNome(String clubeNome) { this.clubeNome = clubeNome; }
    public Long getTemporadaId() { return temporadaId; }
    public void setTemporadaId(Long temporadaId) { this.temporadaId = temporadaId; }
    public boolean isPendente() { return pendente; }
    public void setPendente(boolean pendente) { this.pendente = pendente; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
}