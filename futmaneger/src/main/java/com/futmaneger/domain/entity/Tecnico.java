package com.futmaneger.domain.entity;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

public class Tecnico {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nome;
    private String email;
    private String senha;
    private PerfilAcesso perfil;
    private long versaoToken;

    public Tecnico(Long id, String nome, String email, String senha) {
        this(id, nome, email, senha, PerfilAcesso.TECNICO, 0L);
    }

    public Tecnico(Long id, String nome, String email, String senha, PerfilAcesso perfil) {
        this(id, nome, email, senha, perfil, 0L);
    }

    public Tecnico(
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

    public Tecnico(String nome, String email, String senha) {
        this(null, nome, email, senha, PerfilAcesso.TECNICO, 0L);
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

    public String getSenha() {
        return senha;
    }

    public PerfilAcesso getPerfil() {
        return perfil;
    }

    public long getVersaoToken() {
        return versaoToken;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
