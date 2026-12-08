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

    public TecnicoEntity() {
    }

    public TecnicoEntity(Long id, String nome, String email, String senha) {
        this(id, nome, email, senha, PerfilAcesso.TECNICO);
    }

    public TecnicoEntity(Long id, String nome, String email, String senha, PerfilAcesso perfil) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.perfil = perfil == null ? PerfilAcesso.TECNICO : perfil;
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

    public void setPerfil(PerfilAcesso perfil) {
        this.perfil = perfil == null ? PerfilAcesso.TECNICO : perfil;
    }
}
