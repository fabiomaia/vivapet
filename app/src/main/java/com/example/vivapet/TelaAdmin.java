package com.example.vivapet;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback; // Import necessário para o botão voltar moderno
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class TelaAdmin extends AppCompatActivity {

    Button btGerUsuarios, btGerSistema;
    TextView txtAdmin;
    Intent TelaGerUsuarios, TelaGerSistema;
    ImageView imgDog;

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tela_admin);

        txtAdmin = findViewById(R.id.txtAdmin);
        imgDog = findViewById(R.id.imgDog);
        btGerUsuarios = findViewById(R.id.btGerUsuarios);
        btGerSistema = findViewById(R.id.btGerSistema);

        // Ao clicar no botão GERENCIAR USUÁRIOS, direciona a janela de Gerenciamento de Usuários.
        btGerUsuarios.setOnClickListener(view -> {
            TelaGerUsuarios = new Intent(TelaAdmin.this, TelaGerUsuariosActivity.class);
            startActivity(TelaGerUsuarios);
        });

        // Ao clicar no botão GERENCIAR SISTEMA, direciona a janela de Gerenciamento de Sistema.
        btGerSistema.setOnClickListener(view -> {
            TelaGerSistema = new Intent(TelaAdmin.this, TelaGerSistemaActivity.class);
            startActivity(TelaGerSistema);
        });

        // 🔥 NOVO: Intercepta o botão VOLTAR nativo do próprio celular
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                abrirPopupSair();
            }
        });
    }

    // 🔥 NOVO: Método que constrói e exibe o AlertDialog de logout
    private void abrirPopupSair() {
        new AlertDialog.Builder(TelaAdmin.this)
                .setTitle("Sair do Sistema")
                .setMessage("Deseja sair da sua conta?")
                .setPositiveButton("Sim", (dialogInterface, i) -> {
                    // Cria a rota de volta para a tela de login
                    Intent intent = new Intent(TelaAdmin.this, LoginCadastroActivity.class);
                    // Limpa todo o histórico de telas abertas para segurança total
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish(); // Encerra a TelaAdmin imediatamente
                })
                .setNegativeButton("Não", null) // Fecha o popup e permanece na tela atual
                .show();
    }
}