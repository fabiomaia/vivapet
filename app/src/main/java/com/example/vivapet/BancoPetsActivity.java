package com.example.vivapet;

import android.app.Activity;
import android.os.Bundle;
import android.app.AlertDialog;
import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.util.Log;
import android.content.Intent;
import android.widget.Toast;
import android.view.LayoutInflater;
import android.widget.EditText;
import android.content.ContentValues;

public class BancoPetsActivity extends Activity {

    TextView txtnome, txtidade, txtnascimento, txtraca;
    Button btvacinas, btEditPet, btExcluirPet;
    SQLiteDatabase db;
    DatabaseHelper dbHelper;
    ImageView imganterior, imgproximo, imgGatoCachorro;
    int userId;
    Cursor c;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_banco_pets);

        txtnome = findViewById(R.id.txtnome);
        txtidade = findViewById(R.id.txtidade);
        txtnascimento = findViewById(R.id.txtnascimento);
        txtraca = findViewById(R.id.txtraca);
        imganterior = findViewById(R.id.imganterior);
        imgproximo = findViewById(R.id.imgproximo);
        imgGatoCachorro = findViewById(R.id.imgGatoCachorro);
        btvacinas = findViewById(R.id.btvacinas);
        btEditPet = findViewById(R.id.btEditPet);
        btExcluirPet = findViewById(R.id.btExcluirPet);

        txtnome.setText("");
        txtidade.setText("");
        txtnascimento.setText("");
        txtraca.setText("");

        userId = getIntent().getIntExtra("userId", -1);

        if (userId == -1) {
            MostraMensagemEncerrando("Erro: usuário não identificado.");
            return;
        }

        try {
            dbHelper = new DatabaseHelper(this);
            db = dbHelper.getWritableDatabase();

            c = buscarPetsDoUsuario();

            if (c.moveToFirst()) {
                exibirPetAtual();
            } else {
                MostraMensagemEncerrando("Nenhum pet encontrado para este usuário.");
            }

            imganterior.setOnClickListener(v -> {
                if (!c.isFirst()) {
                    c.moveToPrevious();
                    exibirPetAtual();
                }
            });

            imgproximo.setOnClickListener(v -> {
                if (!c.isLast()) {
                    c.moveToNext();
                    exibirPetAtual();
                }
            });

            // Abre a carteira de vacinação individual do pet exibido
            // (o calendário geral da espécie continua acessível dentro da carteira)
            btvacinas.setOnClickListener(view -> {
                if (c != null && !c.isClosed()) {
                    Intent intent = new Intent(this, CarteiraVacinacaoActivity.class);
                    intent.putExtra("userId", userId);
                    intent.putExtra("petId", c.getInt(c.getColumnIndexOrThrow("id")));
                    startActivity(intent);
                }
            });

            btExcluirPet.setOnClickListener(view -> {
                if (c != null && !c.isClosed()) {
                    String nome = c.getString(c.getColumnIndexOrThrow("nome"));
                    int id = c.getInt(c.getColumnIndexOrThrow("id"));

                    // MSG011 / MSG012 (RN005): vacinas e agendamentos do pet saem junto (ON DELETE CASCADE)
                    new AlertDialog.Builder(this)
                            .setTitle("Excluir pet \"" + nome + "\"")
                            .setMessage("Excluir este pet e seus registros locais vinculados, incluindo "
                                    + "compromissos e eventuais doses cadastradas? Isso não cancela atendimentos "
                                    + "combinados com a clínica. Você pode confirmar ou cancelar.")
                            .setPositiveButton("Excluir", (dialog, which) -> {
                                int deletado = db.delete("pets", "id = ?", new String[]{String.valueOf(id)});
                                if (deletado > 0) {
                                    Toast.makeText(this, "Pet e registros locais vinculados excluídos.", Toast.LENGTH_LONG).show();
                                    recarregarPets();
                                } else {
                                    Toast.makeText(this, "Não foi possível excluir o pet. Nenhum dado foi alterado.", Toast.LENGTH_LONG).show();
                                }
                            })
                            .setNegativeButton("Cancelar", null)
                            .show();
                }
            });

            btEditPet.setOnClickListener(view -> {
                if (c != null && !c.isClosed()) {
                    int id = c.getInt(c.getColumnIndexOrThrow("id"));
                    String nomeOriginal = c.getString(c.getColumnIndexOrThrow("nome"));
                    String nascimentoOriginal = DataNascimentoPet.bancoParaTela(
                            c.getString(c.getColumnIndexOrThrow("data_nascimento")));
                    String racaOriginal = c.getString(c.getColumnIndexOrThrow("raca"));

                    View layout = getLayoutInflater().inflate(R.layout.dialog_editar_pet, null);
                    EditText edtNome = layout.findViewById(R.id.edtNome);
                    EditText edtNascimento = layout.findViewById(R.id.edtNascimento);
                    EditText edtRaca = layout.findViewById(R.id.edtRaca);

                    edtNome.setText(nomeOriginal);
                    edtNascimento.setText(nascimentoOriginal);
                    edtRaca.setText(racaOriginal);
                    DataNascimentoPet.configurarCampo(this, edtNascimento);

                    new AlertDialog.Builder(this)
                            .setTitle("Editar Pet")
                            .setView(layout)
                            .setPositiveButton("Salvar", (dialog, which) -> {
                                String novoNome = edtNome.getText().toString().trim();
                                String novoNascimento = edtNascimento.getText().toString().trim();
                                String novaRaca = edtRaca.getText().toString().trim();

                                // Validação de campos vazios
                                if (novoNome.isEmpty() || novoNascimento.isEmpty() || novaRaca.isEmpty()) {
                                    Toast.makeText(this, "Todos os campos devem ser preenchidos.", Toast.LENGTH_SHORT).show();
                                    return;
                                }

                                // Validação de comprimento
                                if (novoNome.length() > 30 || novaRaca.length() > 30) {
                                    Toast.makeText(this, "Nome e raça devem ter, no máximo, 30 caracteres.", Toast.LENGTH_SHORT).show();
                                    return;
                                }

                                // Validação da data de nascimento
                                String erroData = DataNascimentoPet.validar(novoNascimento);
                                if (erroData != null) {
                                    Toast.makeText(this, erroData, Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                String nascimentoBanco = DataNascimentoPet.telaParaBanco(novoNascimento);

                                // Verifica alterações
                                StringBuilder alteracoes = new StringBuilder();
                                if (!novoNome.equals(nomeOriginal)) alteracoes.append("nome");
                                if (!novoNascimento.equals(nascimentoOriginal)) {
                                    if (alteracoes.length() > 0) alteracoes.append(", ");
                                    alteracoes.append("data de nascimento");
                                }
                                if (!novaRaca.equals(racaOriginal)) {
                                    if (alteracoes.length() > 0) alteracoes.append(", ");
                                    alteracoes.append("raça");
                                }

                                if (alteracoes.length() == 0) {
                                    Toast.makeText(this, "Nenhuma alteração feita.", Toast.LENGTH_SHORT).show();
                                    return;
                                }

                                // Diálogo de confirmação
                                new AlertDialog.Builder(this)
                                        .setTitle("Confirmar alterações")
                                        .setMessage("Você tem certeza que deseja alterar " + alteracoes.toString() + "?")
                                        .setPositiveButton("Sim", (d, w) -> {
                                            ContentValues valores = new ContentValues();
                                            valores.put("nome", novoNome);
                                            valores.put("data_nascimento", nascimentoBanco);
                                            valores.put("raca", novaRaca);

                                            int atualizados = db.update("pets", valores, "id = ?", new String[]{String.valueOf(id)});
                                            if (atualizados > 0) {
                                                Toast.makeText(this, "Alterações salvas com sucesso!", Toast.LENGTH_SHORT).show();
                                                recarregarPets();
                                            } else {
                                                Toast.makeText(this, "Erro ao atualizar pet.", Toast.LENGTH_SHORT).show();
                                            }
                                        })
                                        .setNegativeButton("Cancelar", null)
                                        .show();
                            })
                            .setNegativeButton("Cancelar", null)
                            .show();
                }
            });

        } catch (Exception e) {
            Log.e("BancoPets", "Erro ao carregar pets: " + e.toString());
            MostraMensagemEncerrando("Erro ao carregar pets: " + e.toString());
        }
    }

    private Cursor buscarPetsDoUsuario() {
        return db.query("pets", new String[]{
                        "id", "nome", "data_nascimento", "raca", "especie"
                }, "user_id = ?",
                new String[]{String.valueOf(userId)},
                null, null, null);
    }

    private void recarregarPets() {
        if (c != null && !c.isClosed()) c.close();
        c = buscarPetsDoUsuario();

        if (c.moveToFirst()) {
            exibirPetAtual();
        } else {
            Toast.makeText(this, "Todos os pets foram excluídos.", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void exibirPetAtual() {
        String nome = c.getString(c.getColumnIndexOrThrow("nome"));
        String nascimento = c.getString(c.getColumnIndexOrThrow("data_nascimento"));
        String raca = c.getString(c.getColumnIndexOrThrow("raca"));
        String especie = c.getString(c.getColumnIndexOrThrow("especie"));

        txtnome.setText(nome);

        // Idade calculada a partir da data de nascimento (ex.: "3 anos e 2 meses")
        txtidade.setText(DataNascimentoPet.calcularIdade(nascimento));
        txtnascimento.setText(getString(R.string.nascido_em, DataNascimentoPet.bancoParaTela(nascimento)));

        txtraca.setText(raca);

        if (especie.equalsIgnoreCase("Cachorro")) {
            imgGatoCachorro.setImageResource(R.drawable.cachorro);
        } else if (especie.equalsIgnoreCase("Gato")) {
            imgGatoCachorro.setImageResource(R.drawable.gato);
        }
    }

    public void MostraMensagemEncerrando(String str) {
        AlertDialog.Builder dialogo = new AlertDialog.Builder(BancoPetsActivity.this);
        dialogo.setTitle("Aviso");
        dialogo.setMessage(str);
        dialogo.setCancelable(false);
        dialogo.setNeutralButton("Ok", (dialog, which) -> {
            dialog.dismiss();
            finish();
        });
        dialogo.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (c != null && !c.isClosed()) c.close();
        if (db != null && db.isOpen()) db.close();
    }
}
