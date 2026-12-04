package com.example.vivapet;

import androidx.appcompat.app.AppCompatActivity;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

public class MeuPerfilActivity extends AppCompatActivity {

    Button btEditPerfil, btExcluirUsuario, btVoltarTela;
    TextView perfilNome, perfilEmail, perfilSenha;
    SQLiteDatabase db;
    DatabaseHelper dbHelper;
    int userId;
    Intent TelaCadastro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meu_perfil);

        perfilNome = findViewById(R.id.perfilNome);
        perfilEmail = findViewById(R.id.perfilEmail);
        perfilSenha = findViewById(R.id.perfilSenha);
        btEditPerfil = findViewById(R.id.btEditPerfil);
        btExcluirUsuario = findViewById(R.id.btExcluirUsuario);
        btVoltarTela = findViewById(R.id.btVoltarTela);
        userId = getIntent().getIntExtra("userId", -1);

        dbHelper = new DatabaseHelper(this);
        db = dbHelper.getWritableDatabase();

        carregarDadosUsuario();

        btEditPerfil.setOnClickListener(v -> abrirDialogoEdicao());

        btExcluirUsuario.setOnClickListener(v -> {
            // MSG020 / MSG021 (RN006): exclusão em transação — ou tudo é removido, ou nada muda (RNF006)
            new AlertDialog.Builder(this)
                    .setTitle("Excluir conta")
                    .setMessage("Excluir sua conta, seus pets e os compromissos locais, incluindo eventuais registros de "
                            + "doses vinculados? Isso não cancela atendimentos combinados com clínicas. "
                            + "Você pode confirmar ou cancelar.")
                    .setPositiveButton("Excluir", (dialog, which) -> {
                        boolean excluida = false;
                        db.beginTransaction();
                        try {
                            db.delete("pets", "user_id = ?", new String[]{String.valueOf(userId)});
                            db.delete("agenda", "user_id = ?", new String[]{String.valueOf(userId)});
                            if (db.delete("usuarios", "id = ?", new String[]{String.valueOf(userId)}) > 0) {
                                db.setTransactionSuccessful();
                                excluida = true;
                            }
                        } catch (Exception e) {
                            excluida = false;
                        } finally {
                            db.endTransaction();
                        }
                        if (!excluida) {
                            Toast.makeText(this, "Não foi possível excluir a conta. Nenhum dado foi alterado.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        // RNF010: o id pode ser reaproveitado; o próximo usuário deve ver o aviso de armazenamento
                        getSharedPreferences("vivapet_avisos", MODE_PRIVATE).edit()
                                .remove("armazenamento_local_lido_" + userId).apply();
                        // MSG021 é exibida pela tela de login, em diálogo
                        TelaCadastro = new Intent(MeuPerfilActivity.this, LoginCadastroActivity.class);
                        TelaCadastro.putExtra(LoginCadastroActivity.EXTRA_CONTA_EXCLUIDA, true);
                        // Limpa a pilha: as telas do usuário excluído não podem continuar abertas
                        TelaCadastro.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(TelaCadastro);
                        finish();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        // Volta para a TelaMeusPets que já está aberta (antes criava uma cópia nova a cada clique)
        btVoltarTela.setOnClickListener(v -> finish());
    }

    @SuppressLint("Range")
    private void carregarDadosUsuario() {
        Cursor c = db.query("usuarios", new String[]{"nome", "email", "senha"},
                "id = ?", new String[]{String.valueOf(userId)}, null, null, null);

        if (c.moveToFirst()) {
            perfilNome.setText(c.getString(c.getColumnIndex("nome")));
            perfilEmail.setText(c.getString(c.getColumnIndex("email")));
        }
        c.close();
        // A senha é guardada como hash e não é exibida: o perfil mostra apenas a máscara
        perfilSenha.setText(VisibilidadeSenha.MASCARA);
    }

    private void abrirDialogoEdicao() {
        View layout = LayoutInflater.from(this).inflate(R.layout.dialog_editar_usuario, null);
        EditText edtNome = layout.findViewById(R.id.edtNome);
        EditText edtEmail = layout.findViewById(R.id.edtEmail);
        EditText edtSenha = layout.findViewById(R.id.edtSenha);
        ImageButton btVerSenha = layout.findViewById(R.id.btVerSenha);

        // Bloqueia a digitação no teclado para no máximo 4 caracteres
        edtSenha.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});

        edtNome.setText(perfilNome.getText().toString());
        edtEmail.setText(perfilEmail.getText().toString());
        // A senha atual não é preenchida (está guardada como hash). Campo vazio mantém a senha atual.
        edtSenha.setHint("Nova senha (opcional)");
        // Botão "olho" apenas para conferir o que está sendo digitado
        VisibilidadeSenha.configurar(edtSenha, btVerSenha);

        AlertDialog dialogEdicao = new AlertDialog.Builder(this)
                .setTitle("Editar Perfil")
                .setView(layout)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null)
                .create();

        dialogEdicao.setOnShowListener(dialogInterface -> {
            Button buttonSalvar = dialogEdicao.getButton(AlertDialog.BUTTON_POSITIVE);
            buttonSalvar.setOnClickListener(v -> {
                String novoNome = edtNome.getText().toString().trim();
                String novoEmail = edtEmail.getText().toString().trim();
                String novaSenha = edtSenha.getText().toString().trim();

                // 1. Validação de campo nome
                if (novoNome.isEmpty()) {
                    edtNome.setError("O nome não pode estar vazio!");
                    edtNome.requestFocus();
                    return;
                }

                // 2. Validação de campo e-mail
                if (novoEmail.isEmpty()) {
                    edtEmail.setError("O e-mail não pode estar vazio!");
                    edtEmail.requestFocus();
                    return;
                }

                // 3. Senha é opcional: campo vazio mantém a senha atual
                boolean trocarSenha = !novaSenha.isEmpty();

                // 4. Validação de formato (deve conter apenas números e ter até 4 dígitos)
                if (trocarSenha && !CriptografiaSenha.formatoValido(novaSenha)) {
                    edtSenha.setError("A senha deve conter apenas números (máx. 4)!");
                    edtSenha.requestFocus();
                    return;
                }

                // 5. Verificação de alterações feitas
                StringBuilder alteracoes = new StringBuilder();
                if (!novoNome.equals(perfilNome.getText().toString())) alteracoes.append("nome");
                if (!novoEmail.equals(perfilEmail.getText().toString())) {
                    if (alteracoes.length() > 0) alteracoes.append(", ");
                    alteracoes.append("email");
                }
                if (trocarSenha) {
                    if (alteracoes.length() > 0) alteracoes.append(", ");
                    alteracoes.append("senha");
                }

                if (alteracoes.length() == 0) {
                    Toast.makeText(MeuPerfilActivity.this, "Nenhuma alteração feita.", Toast.LENGTH_SHORT).show();
                    dialogEdicao.dismiss();
                    return;
                }

                // 6. Confirmação e atualização no Banco de Dados
                new AlertDialog.Builder(MeuPerfilActivity.this)
                        .setTitle("Confirmar Alterações")
                        .setMessage("Você tem certeza que deseja alterar " + alteracoes + "?")
                        .setPositiveButton("Sim", (d, w) -> {
                            ContentValues valores = new ContentValues();
                            valores.put("nome", novoNome);
                            valores.put("email", novoEmail);

                            try {
                                if (trocarSenha) {
                                    valores.put("senha", CriptografiaSenha.gerarHash(novaSenha));
                                }
                                db.update("usuarios", valores, "id = ?", new String[]{String.valueOf(userId)});
                                Toast.makeText(MeuPerfilActivity.this, "Alterações salvas com sucesso!", Toast.LENGTH_SHORT).show();
                                carregarDadosUsuario();
                                dialogEdicao.dismiss();
                            } catch (android.database.sqlite.SQLiteConstraintException e) {
                                // E-mail é UNIQUE: antes o app fechava ao usar um e-mail já existente
                                edtEmail.setError("Este e-mail já está cadastrado. Informe outro e-mail.");
                                edtEmail.requestFocus();
                            } catch (IllegalStateException e) {
                                Toast.makeText(MeuPerfilActivity.this, "Erro ao proteger a senha. Tente novamente.", Toast.LENGTH_LONG).show();
                            }
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });
        });

        dialogEdicao.show();
    }
}