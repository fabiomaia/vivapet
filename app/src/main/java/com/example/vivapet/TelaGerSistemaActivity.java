package com.example.vivapet;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

// Antes era uma classe Java comum (não-Activity) e não estava no AndroidManifest:
// o botão "Gerenciar Sistema" da TelaAdmin derrubava o app ao ser clicado.
public class TelaGerSistemaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gerenciar_sistema);
    }
}
