package com.example.vivapet;

public class Mensagem {
    private String texto;
    private boolean enviadoPorUsuario;

    public Mensagem(String texto, boolean enviadoPorUsuario) {
        this.texto = texto;
        this.enviadoPorUsuario = enviadoPorUsuario;
    }

    public String getTexto() {
        return texto;
    }

    public boolean isEnviadoPorUsuario() {
        return enviadoPorUsuario;
    }
}