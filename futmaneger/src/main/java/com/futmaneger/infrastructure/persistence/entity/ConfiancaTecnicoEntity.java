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
import jakarta.persistence.Version;
import java.time.LocalDateTime;

/** Confianca da diretoria no par tecnico/clube. */
@Entity
@Table(name = "confianca_tecnico",
        uniqueConstraints = @UniqueConstraint(name = "uk_confianca_tecnico_clube", columnNames = {"tecnico_id", "clube_id"}))
public class ConfiancaTecnicoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Column(name = "clube_id", nullable = false)
    private Long clubeId;

    @Column(nullable = false)
    private int valor;

    @Column(name = "jogos_desde_vinculo", nullable = false)
    private int jogosDesdeVinculo;

    @Enumerated(EnumType.STRING)
    @Column(name = "faixa_notificada", nullable = false, length = 20)
    private FaixaConfianca faixaNotificada = FaixaConfianca.NORMAL;

    @Column(name = "atualizada_em", nullable = false)
    private LocalDateTime atualizadaEm = LocalDateTime.now();

    @Version
    private long versao;

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public int getValor() { return valor; }
    public void setValor(int valor) { this.valor = valor; }
    public int getJogosDesdeVinculo() { return jogosDesdeVinculo; }
    public void setJogosDesdeVinculo(int jogosDesdeVinculo) { this.jogosDesdeVinculo = jogosDesdeVinculo; }
    public FaixaConfianca getFaixaNotificada() { return faixaNotificada; }
    public void setFaixaNotificada(FaixaConfianca faixaNotificada) { this.faixaNotificada = faixaNotificada; }
    public LocalDateTime getAtualizadaEm() { return atualizadaEm; }
    public void setAtualizadaEm(LocalDateTime atualizadaEm) { this.atualizadaEm = atualizadaEm; }
}