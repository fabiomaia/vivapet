package com.example.vivapet;

import androidx.appcompat.app.AppCompatActivity;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class VacinasGatoActivity extends AppCompatActivity {

    Button btMapa1;
    int userId; // Criamos a variável para guardar o ID

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vacinas_gato);

        // Resgata o ID do usuário que veio da tela anterior
        userId = getIntent().getIntExtra("userId", -1);

        btMapa1 = findViewById(R.id.btMapa1);

        btMapa1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent irParaMapa = new Intent(VacinasGatoActivity.this, TelaMapaVet.class);

                // MANDAMOS O ID PARA O MAPA!
                irParaMapa.putExtra("userId", userId);

                startActivity(irParaMapa);
            }
        });
    }
}