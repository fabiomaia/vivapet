package com.example.vivapet;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

public class LoginCadastroActivity extends Activity {

    Button btacessar;
    Button btcadastro;
    EditText campoemail, camposenha;
    Intent TelaAcesso;
    Intent TelaCadastro;
    DatabaseHelper dbHelper;
    static final String EXTRA_CONTA_EXCLUIDA = "conta_excluida";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login_cadastro);

        btacessar = findViewById(R.id.btacessar);
        btcadastro = findViewById(R.id.btcadastro);
        campoemail = findViewById(R.id.campoemail);
        camposenha = findViewById(R.id.camposenha);

        // Inicializa helper do banco
        dbHelper = new DatabaseHelper(this);

        // MSG021: confirmação da exclusão da conta, exibida por inteiro em um diálogo
        // (o Toast é limitado a duas linhas a partir do Android 12 e cortava o texto)
        if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_CONTA_EXCLUIDA, false)) {
            new AlertDialog.Builder(this)
                    .setTitle("Conta excluída")
                    .setMessage("Conta, pets e registros locais vinculados excluídos. O acesso à conta foi encerrado.")
                    .setPositiveButton("OK", null)
                    .show();
        }

        btacessar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                String email = campoemail.getText().toString().trim();
                String senha = camposenha.getText().toString().trim();

                if (email.isEmpty() || senha.isEmpty()) {
                    MostraMensagem("Preencha o e-mail e a senha.");
                    return;
                }

                // Verifica se é o usuário Administrador antes de consultar o banco de dados
                if (email.equals("admin") && senha.equals("4321")) {
                    Intent telaAdmin = new Intent(LoginCadastroActivity.this, TelaAdmin.class);
                    startActivity(telaAdmin);
                    finish();
                    return;
                }

                try {
                    SQLiteDatabase db = dbHelper.getReadableDatabase();

                    // A senha é salva criptografada (IV aleatório), então não dá para comparar no
                    // WHERE: busca pelo e-mail e confere a senha com o hash salvo (CriptografiaSenha.verificar).
                    Cursor cursor = db.rawQuery(
                            "SELECT id, senha FROM usuarios WHERE email = ?",
                            new String[]{email});

                    if (cursor.moveToFirst() && CriptografiaSenha.verificar(senha, cursor.getString(1))) {
                        int userId = cursor.getInt(0);

                        // Senha salva em formato antigo (texto puro ou cifragem): converte para hash no login
                        if (!CriptografiaSenha.estaComHash(cursor.getString(1))) {
                            try {
                                android.content.ContentValues valores = new android.content.ContentValues();
                                valores.put("senha", CriptografiaSenha.gerarHash(senha));
                                dbHelper.getWritableDatabase().update("usuarios", valores, "id = ?",
                                        new String[]{String.valueOf(userId)});
                            } catch (Exception ignored) {
                                // tenta de novo no próximo login
                            }
                        }

                        TelaAcesso = new Intent(LoginCadastroActivity.this, TelaMeusPetsActivity.class);
                        TelaAcesso.putExtra("userId", userId);
                        startActivity(TelaAcesso);
                        finish();
                    } else {
                        MostraMensagem("E-mail ou senha incorretos.");
                    }

                    cursor.close();

                } catch (Exception e) {
                    MostraMensagem("Erro ao acessar o banco: " + e.toString());
                }
            }
        });

        btcadastro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                TelaCadastro = new Intent(LoginCadastroActivity.this, CadastrarDadosActivity.class);
                startActivity(TelaCadastro);
            }
        });
    }

    @Override
    public void onBackPressed() {
        finishAffinity(); // Fecha o app direto da tela de login se o usuário acabou de deslogar
    }

    public void MostraMensagem(String texto) {
        AlertDialog.Builder dlg = new AlertDialog.Builder(LoginCadastroActivity.this);
        dlg.setTitle("Aviso");
        dlg.setMessage(texto);
        dlg.setNeutralButton("OK", null);
        dlg.show();
    }
}