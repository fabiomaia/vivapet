package com.example.vivapet;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class VacinasCachorroActivity extends AppCompatActivity {

    private Button btMapa;
    private int userId; // Criamos a variável para guardar o ID

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vacinas_cachorro);

        // Resgata o ID do usuário que veio da tela anterior
        userId = getIntent().getIntExtra("userId", -1);

        btMapa = findViewById(R.id.btMapa);

        btMapa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent irParaMapa = new Intent(VacinasCachorroActivity.this, TelaMapaVet.class);

                // MANDAMOS O ID PARA O MAPA!
                irParaMapa.putExtra("userId", userId);

                startActivity(irParaMapa);
            }
        });
    }
}