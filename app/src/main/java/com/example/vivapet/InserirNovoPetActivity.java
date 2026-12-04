package com.example.vivapet;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.util.Log;

public class InserirNovoPetActivity extends Activity {

    Button btaddpet, btgato, btcachorro;
    EditText nomepet, nascimentopet, racapet;
    DatabaseHelper dbHelper;
    Intent TelaVerPets;
    int userId;
    String especiePet = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inserir_novo_pet);

        btaddpet = findViewById(R.id.btaddpet);
        btgato = findViewById(R.id.btgato);
        btcachorro = findViewById(R.id.btcachorro);
        nomepet = findViewById(R.id.nomepet);
        nascimentopet = findViewById(R.id.nascimentopet);
        racapet = findViewById(R.id.racapet);

        // Ao tocar no campo, abre o calendário para escolher a data de nascimento
        DataNascimentoPet.configurarCampo(this, nascimentopet);

        userId = getIntent().getIntExtra("userId", -1);

        if (userId == -1) {
            // Antes chamava finish() logo após exibir o diálogo: a mensagem sumia e gerava "window leaked"
            new AlertDialog.Builder(this)
                    .setTitle("AVISO")
                    .setMessage("Erro: Usuário inválido. Não foi possível vincular o pet.")
                    .setCancelable(false)
                    .setNeutralButton("OK", (d, w) -> finish())
                    .show();
            return;
        }

        dbHelper = new DatabaseHelper(this);

        btgato.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                especiePet = "Gato";
            }
        });

        btcachorro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                especiePet = "Cachorro";
            }
        });

        btaddpet.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String nomePet = nomepet.getText().toString().trim();
                String nascimentoPetStr = nascimentopet.getText().toString().trim();
                String racaPet = racapet.getText().toString().trim();

                StringBuilder camposVazios = new StringBuilder();

                if (nomePet.isEmpty()) camposVazios.append("Nome do Pet\n");
                if (nascimentoPetStr.isEmpty()) camposVazios.append("Data de nascimento\n");
                if (racaPet.isEmpty()) camposVazios.append("Raça\n");
                if (especiePet.isEmpty()) camposVazios.append("Selecione a espécie do pet: gato ou cachorro.\n");

                if (camposVazios.length() > 0) {
                    MostraMensagem("Todos os campos devem ser preenchidos. Faltam:\n" + camposVazios.toString());
                    return;
                }

                // "Por favor" mantém o diálogo aberto (ver MostraMensagem) para o usuário corrigir
                String erroData = DataNascimentoPet.validar(nascimentoPetStr);
                if (erroData != null) {
                    MostraMensagem("Por favor, corrija: " + erroData);
                    return;
                }
                String nascimentoBanco = DataNascimentoPet.telaParaBanco(nascimentoPetStr);

                try {
                    SQLiteDatabase db = dbHelper.getWritableDatabase();

                    ContentValues values = new ContentValues();
                    values.put("nome", nomePet);
                    values.put("data_nascimento", nascimentoBanco);
                    values.put("raca", racaPet);
                    values.put("especie", especiePet);
                    values.put("user_id", userId);

                    long id = db.insert("pets", null, values);
                    if (id == -1) {
                        MostraMensagem("Erro ao cadastrar pet.");
                    } else {
                        MostraMensagem("Pet cadastrado com sucesso!");
                        listarPetsDoUsuario(userId); // <- Exibe os pets do usuário no Logcat
                    }
                } catch (Exception e) {
                    MostraMensagem("Erro ao cadastrar pet: " + e.toString());
                }
            }
        });
    }

    public void MostraMensagem(String str) {
        AlertDialog.Builder dialogo = new AlertDialog.Builder(InserirNovoPetActivity.this);
        dialogo.setTitle("AVISO");
        dialogo.setMessage(str);
        dialogo.setNeutralButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                if (str.contains("Por favor") || str.contains("Erro") || str.startsWith("Todos os campos")) {
                    dialogInterface.dismiss();
                } else {
                    // Volta para a TelaMeusPets já aberta (antes empilhava uma nova cópia,
                    // e o "Voltar" mostrava várias vezes a mesma tela)
                    finish();
                }
            }
        });
        dialogo.show();
    }

    private void listarPetsDoUsuario(int userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT nome, data_nascimento, raca, especie FROM pets WHERE user_id = ?", new String[]{String.valueOf(userId)});

        if (cursor.moveToFirst()) {
            StringBuilder resultado = new StringBuilder("Pets do usuário " + userId + ":\n");
            do {
                String nome = cursor.getString(cursor.getColumnIndexOrThrow("nome"));
                String nascimento = cursor.getString(cursor.getColumnIndexOrThrow("data_nascimento"));
                String raca = cursor.getString(cursor.getColumnIndexOrThrow("raca"));
                String especie = cursor.getString(cursor.getColumnIndexOrThrow("especie"));

                resultado.append("- ").append(nome)
                        .append(" (").append(especie)
                        .append(", ").append(DataNascimentoPet.calcularIdade(nascimento))
                        .append(")\n");
            } while (cursor.moveToNext());

            Log.d("PetsUsuario", resultado.toString());
        } else {
            Log.d("PetsUsuario", "Nenhum pet encontrado para o usuário " + userId);
        }

        cursor.close();
    }
}
