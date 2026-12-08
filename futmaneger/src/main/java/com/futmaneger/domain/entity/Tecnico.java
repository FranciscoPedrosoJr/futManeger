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

    public Tecnico(Long id, String nome, String email, String senha) {
        this(id, nome, email, senha, PerfilAcesso.TECNICO);
    }

    public Tecnico(Long id, String nome, String email, String senha, PerfilAcesso perfil) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.perfil = perfil == null ? PerfilAcesso.TECNICO : perfil;
    }

    public Tecnico(String nome, String email, String senha) {
        this(null, nome, email, senha, PerfilAcesso.TECNICO);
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

    public void setId(Long id) {
        this.id = id;
    }
}
