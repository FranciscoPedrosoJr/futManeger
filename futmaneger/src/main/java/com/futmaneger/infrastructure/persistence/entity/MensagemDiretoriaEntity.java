package com.futmaneger.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "mensagem_diretoria", indexes = @Index(name = "idx_msg_diretoria_tecnico", columnList = "tecnico_id"))
public class MensagemDiretoriaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tecnico_id", nullable = false)
    private Long tecnicoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoMensagemDiretoria tipo;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false, length = 2000)
    private String texto;

    @Column(name = "clube_id")
    private Long clubeId;

    @Column(name = "temporada_id")
    private Long temporadaId;

    private BigDecimal divida;

    @Column(name = "limite_divida")
    private BigDecimal limiteDivida;

    private Integer confianca;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm = LocalDateTime.now();

    @Column(nullable = false)
    private boolean lida;

    public Long getId() { return id; }
    public Long getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Long tecnicoId) { this.tecnicoId = tecnicoId; }
    public TipoMensagemDiretoria getTipo() { return tipo; }
    public void setTipo(TipoMensagemDiretoria tipo) { this.tipo = tipo; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
    public Long getClubeId() { return clubeId; }
    public void setClubeId(Long clubeId) { this.clubeId = clubeId; }
    public Long getTemporadaId() { return temporadaId; }
    public void setTemporadaId(Long temporadaId) { this.temporadaId = temporadaId; }
    public BigDecimal getDivida() { return divida; }
    public void setDivida(BigDecimal divida) { this.divida = divida; }
    public BigDecimal getLimiteDivida() { return limiteDivida; }
    public void setLimiteDivida(BigDecimal limiteDivida) { this.limiteDivida = limiteDivida; }
    public Integer getConfianca() { return confianca; }
    public void setConfianca(Integer confianca) { this.confianca = confianca; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public void setCriadaEm(LocalDateTime criadaEm) { this.criadaEm = criadaEm; }
    public boolean isLida() { return lida; }
    public void setLida(boolean lida) { this.lida = lida; }
}