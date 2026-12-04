package com.example.vivapet;

public class Usuario {
    private int id;
    private String nome;
    private String email;
    private String senha;
    private boolean possuiPets;

    public Usuario(int id, String nome, String email, String senha, boolean possuiPets) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.possuiPets = possuiPets;
    }

    // Getters
    public int getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getSenha() { return senha; }
    public boolean isPossuiPets() { return possuiPets; }

    // Adicione estes métodos Setters na classe Usuario.java para permitir a atualização dinâmica
    public void setNome(String nome) { this.nome = nome; }
    public void setEmail(String email) { this.email = email; }
    public void setSenha(String senha) { this.senha = senha; }
}