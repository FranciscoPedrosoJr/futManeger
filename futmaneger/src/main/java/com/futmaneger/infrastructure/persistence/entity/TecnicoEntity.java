package com.futmaneger.infrastructure.persistence.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.futmaneger.domain.entity.PerfilAcesso;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "tecnicos")
public class TecnicoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    @Column(unique = true, nullable = false)
    private String email;

    private String senha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20) default 'TECNICO'")
    private PerfilAcesso perfil = PerfilAcesso.TECNICO;

    @Version
    @Column(name = "versao_registro", nullable = false, columnDefinition = "bigint default 0")
    private long versaoRegistro;

    @Column(name = "versao_token", nullable = false, columnDefinition = "bigint default 0")
    private long versaoToken;

    public TecnicoEntity() {
    }

    public TecnicoEntity(Long id, String nome, String email, String senha) {
        this(id, nome, email, senha, PerfilAcesso.TECNICO, 0L);
    }

    public TecnicoEntity(Long id, String nome, String email, String senha, PerfilAcesso perfil) {
        this(id, nome, email, senha, perfil, 0L);
    }

    public TecnicoEntity(
            Long id,
            String nome,
            String email,
            String senha,
            PerfilAcesso perfil,
            long versaoToken
    ) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.perfil = perfil == null ? PerfilAcesso.TECNICO : perfil;
        this.versaoToken = versaoToken;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    @JsonIgnore
    public String getSenha() {
        return senha;
    }

    public PerfilAcesso getPerfil() {
        return perfil;
    }

    public long getVersaoRegistro() {
        return versaoRegistro;
    }

    public long getVersaoToken() {
        return versaoToken;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    public void atualizarSenha(String senha) {
        this.senha = senha;
        invalidarTokens();
    }

    public void alterarPerfil(PerfilAcesso perfil) {
        PerfilAcesso novoPerfil = perfil == null ? PerfilAcesso.TECNICO : perfil;
        if (this.perfil != novoPerfil) {
            this.perfil = novoPerfil;
            invalidarTokens();
        }
    }

    private void invalidarTokens() {
        versaoToken++;
    }
}
