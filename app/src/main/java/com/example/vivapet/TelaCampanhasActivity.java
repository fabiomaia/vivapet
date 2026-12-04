package com.example.vivapet;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class TelaCampanhasActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 1. Recupera a localização que foi enviada pela tela anterior
        String localizacaoUsuario = getIntent().getStringExtra("LOCALIZACAO_USER");

        // Caso não tenha nenhuma localização cadastrada, define uma padrão (ex: Brasília)
        if (localizacaoUsuario == null || localizacaoUsuario.isEmpty()) {
            localizacaoUsuario = "Brasília";
        }

        // 2. Monta a string de busca para o Google
        // O termo de pesquisa será: "campanhas ativas para pets [Localização]"
        String termoPesquisa = "campanhas ativas para pets " + localizacaoUsuario;

        // 3. Converte o texto em um link válido para a web
        String urlGoogle = "https://www.google.com/search?q=" + Uri.encode(termoPesquisa);

        try {
            // 4. Dispara a Intent implícita para abrir o navegador padrão do celular
            Intent navegadorIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(urlGoogle));
            startActivity(navegadorIntent);

            // Fecha esta activity logo em seguida para que, quando o usuário voltar do navegador,
            // ele retorne direto para a sua tela de menu anterior.
            finish();

        } catch (Exception e) {
            Toast.makeText(this, "Nenhum navegador encontrado no dispositivo.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }
}