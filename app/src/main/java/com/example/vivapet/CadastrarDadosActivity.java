package com.example.vivapet;

import android.app.Activity;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.app.AlertDialog;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

public class CadastrarDadosActivity extends Activity {

    public static final String TAG = "CadastrarDadosActivity";

    Button btcriarcadastro;
    EditText CadastroNome, CadastroEmail, CadastroSenha;
    DatabaseHelper dbHelper;
    Intent TelaLoginCadastro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastrar_dados);

        btcriarcadastro = findViewById(R.id.btcriarcadastro);
        CadastroNome = findViewById(R.id.CadastroNome);
        CadastroEmail = findViewById(R.id.CadastroEmail);
        CadastroSenha = findViewById(R.id.CadastroSenha);

        dbHelper = new DatabaseHelper(this);

        Log.d(TAG, "Banco de dados localizado em: " + getDatabasePath("banco_dados.db").getAbsolutePath());

        btcriarcadastro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View arg0) {
                String nome = CadastroNome.getText().toString().trim();
                String email = CadastroEmail.getText().toString().trim();
                String senha = CadastroSenha.getText().toString().trim();

                StringBuilder camposVazios = new StringBuilder();

                if (nome.isEmpty()) camposVazios.append("Nome\n");
                if (email.isEmpty()) camposVazios.append("Email\n");
                if (senha.isEmpty()) camposVazios.append("Senha\n");

                if (camposVazios.length() > 0) {
                    MostraMensagem("Preencha os campos indicados:\n" + camposVazios.toString());
                    return;
                }

                // Mesma regra de senha usada na edição do perfil (antes só a edição validava)
                if (!CriptografiaSenha.formatoValido(senha)) {
                    MostraMensagem("Por favor, use uma senha apenas com números (até 4 dígitos).");
                    return;
                }

                SQLiteDatabase db = null;
                Cursor cursorValidaEmail = null;

                try {
                    db = dbHelper.getWritableDatabase();

                    // 🔍 Consulta para verificar se o e-mail já existe na tabela 'usuarios'
                    cursorValidaEmail = db.query(
                            "usuarios",
                            new String[]{"id"},
                            "email = ?",
                            new String[]{email},
                            null, null, null
                    );

                    if (cursorValidaEmail != null && cursorValidaEmail.getCount() > 0) {
                        MostraMensagem("Este e-mail já está cadastrado. Informe outro e-mail.");
                        return; // Interrompe a execução antes de inserir
                    }

                    // Se não houver duplicidade, prossegue com a inserção de dados
                    ContentValues values = new ContentValues();
                    values.put("nome", nome);
                    values.put("email", email);
                    values.put("senha", CriptografiaSenha.gerarHash(senha));

                    long userId = db.insert("usuarios", null, values);

                    if (userId == -1) {
                        Log.e(TAG, "Erro ao inserir dados no banco.");
                        MostraMensagem("Não foi possível concluir o cadastro.");
                    } else {
                        Log.i(TAG, "Cadastro realizado com sucesso. ID do usuário: " + userId);
                        MostraMensagem("Cadastro realizado com sucesso.");

                        listarUsuariosCadastrados(db);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao cadastrar usuário: " + e.getMessage());
                    e.printStackTrace();
                    MostraMensagem("Não foi possível concluir o cadastro.");
                } finally {
                    // Garante o fechamento seguro do Cursor e do Banco de Dados
                    if (cursorValidaEmail != null) {
                        cursorValidaEmail.close();
                    }
                    if (db != null) {
                        db.close();
                        Log.d(TAG, "Banco de dados fechado.");
                    }
                }
            }
        });
    }

    public void MostraMensagem(String str) {
        AlertDialog.Builder dialogo = new AlertDialog.Builder(CadastrarDadosActivity.this);
        dialogo.setTitle("AVISO");
        dialogo.setMessage(str);

        dialogo.setNeutralButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                // Se for aviso de campo vazio ou de e-mail duplicado, apenas fecha o diálogo para corrigir os dados
                if (str.startsWith("Por favor") || str.startsWith("Preencha") || str.contains("já está cadastrado") || str.startsWith("Não foi possível")) {
                    dialogInterface.dismiss();
                } else {
                    // Se for mensagem de sucesso ou erro grave, redireciona a tela
                    TelaLoginCadastro = new Intent(CadastrarDadosActivity.this, LoginCadastroActivity.class);
                    startActivity(TelaLoginCadastro);
                    finish();
                }
            }
        });
        dialogo.show();
    }

    private void listarUsuariosCadastrados(SQLiteDatabase db) {
        Cursor cursor = db.rawQuery("SELECT nome FROM usuarios", null);

        if (cursor.moveToFirst()) {
            Log.d(TAG, "Usuários cadastrados:");
            do {
                int indexNome = cursor.getColumnIndex("nome");
                if (indexNome >= 0) {
                    Log.d(TAG, "- " + cursor.getString(indexNome));
                }
            } while (cursor.moveToNext());
        } else {
            Log.e(TAG, "Nenhum usuário encontrado no banco!");
        }

        cursor.close();
    }

}