package com.futmaneger.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/** Uma variacao de confianca. A chave de origem impede aplicar o mesmo fato duas vezes. */
@Entity
@Table(name = "historico_confianca",
        uniqueConstraints = @UniqueConstraint(name = "uk_historico_confianca_origem",
                columnNames = {"tecnico_id", "clube_id", "chave_origem"}))
public class HistoricoConfiancaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Column(name = "clube_id", nullable = false)
    private Long clubeId;

    @Column(nullable = false)
    private int impacto;

    @Column(name = "confianca_resultante", nullable = false)
    private int confiancaResultante;

    @Column(nullable = false, length = 50)
    private String motivo;

    @Column(nullable = false)
    private String descricao;

    @Column(name = "chave_origem", nullable = false, length = 100)
    private String chaveOrigem;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public int getImpacto() { return impacto; }
    public void setImpacto(int impacto) { this.impacto = impacto; }
    public int getConfiancaResultante() { return confiancaResultante; }
    public void setConfiancaResultante(int confiancaResultante) { this.confiancaResultante = confiancaResultante; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getChaveOrigem() { return chaveOrigem; }
    public void setChaveOrigem(String chaveOrigem) { this.chaveOrigem = chaveOrigem; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime criadoEm) { this.criadoEm = criadoEm; }
}