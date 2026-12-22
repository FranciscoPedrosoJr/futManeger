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
import java.time.LocalDateTime;

/**
 * Meta que a diretoria define para o tecnico em uma edicao. Os campos de snapshot
 * (forca, posicao, tamanho do campo) sao gravados na criacao e nunca recalculados.
 */
@Entity
@Table(name = "meta_campeonato",
        uniqueConstraints = @UniqueConstraint(name = "uk_meta_campeonato",
                columnNames = {"tecnico_id", "clube_id", "edicao_id"}))
public class MetaCampeonatoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Column(name = "clube_id", nullable = false)
    private Long clubeId;

    @Column(name = "edicao_id", nullable = false)
    private Long edicaoId;

    @Column(name = "temporada_id")
    private Long temporadaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AlvoMeta alvo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMeta status = StatusMeta.EM_ANDAMENTO;

    @Column(nullable = false)
    private int peso;

    @Column(name = "forca_media", nullable = false)
    private double forcaMedia;

    @Column(name = "posicao_forca", nullable = false)
    private int posicaoForca;

    @Column(name = "tamanho_campo", nullable = false)
    private int tamanhoCampo;

    /** Distancia da fase de entrada ate a final em copas com fases configuradas; null nos demais formatos. */
    @Column(name = "profundidade_entrada")
    private Integer profundidadeEntrada;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm = LocalDateTime.now();

    @Column(name = "avaliada_em")
    private LocalDateTime avaliadaEm;

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public Long getEdicaoId() { return edicaoId; }
    public void setEdicaoId(Long edicaoId) { this.edicaoId = edicaoId; }
    public Long getTemporadaId() { return temporadaId; }
    public void setTemporadaId(Long temporadaId) { this.temporadaId = temporadaId; }
    public AlvoMeta getAlvo() { return alvo; }
    public void setAlvo(AlvoMeta alvo) { this.alvo = alvo; }
    public StatusMeta getStatus() { return status; }
    public void setStatus(StatusMeta status) { this.status = status; }
    public int getPeso() { return peso; }
    public void setPeso(int peso) { this.peso = peso; }
    public double getForcaMedia() { return forcaMedia; }
    public void setForcaMedia(double forcaMedia) { this.forcaMedia = forcaMedia; }
    public int getPosicaoForca() { return posicaoForca; }
    public void setPosicaoForca(int posicaoForca) { this.posicaoForca = posicaoForca; }
    public int getTamanhoCampo() { return tamanhoCampo; }
    public void setTamanhoCampo(int tamanhoCampo) { this.tamanhoCampo = tamanhoCampo; }
    public Integer getProfundidadeEntrada() { return profundidadeEntrada; }
    public void setProfundidadeEntrada(Integer profundidadeEntrada) { this.profundidadeEntrada = profundidadeEntrada; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public LocalDateTime getAvaliadaEm() { return avaliadaEm; }
    public void setAvaliadaEm(LocalDateTime avaliadaEm) { this.avaliadaEm = avaliadaEm; }
}