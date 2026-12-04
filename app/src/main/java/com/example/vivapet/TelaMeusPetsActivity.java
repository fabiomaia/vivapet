package com.example.vivapet;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;

public class TelaMeusPetsActivity extends ComponentActivity {

    Button btcadastrarpet, btverpets, btperfil, btCampanhas, btMeusAgendamentos;
    TextView txtBemVindoNome;
    Intent TelaVerPets, TelaAddPet;
    int userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tela_meus_pets);

        // Inicializando componentes
        btperfil = findViewById(R.id.btperfil);
        btcadastrarpet = findViewById(R.id.btcadastrarpet);
        btverpets = findViewById(R.id.btverpets);
        btCampanhas = findViewById(R.id.btCampanhas);
        btMeusAgendamentos = findViewById(R.id.btMeusAgendamentos); // NOVO BOTÃO
        txtBemVindoNome = findViewById(R.id.txtBemVindoNome);

        // Recupera o userId passado
        userId = getIntent().getIntExtra("userId", -1);

        mostrarAvisoArmazenamentoSeNecessario();

        // Botão Cadastrar Pet
        btcadastrarpet.setOnClickListener(view -> {
            TelaAddPet = new Intent(TelaMeusPetsActivity.this, InserirNovoPetActivity.class);
            TelaAddPet.putExtra("userId", userId);
            startActivity(TelaAddPet);
        });

        // Botão Ver Pets
        btverpets.setOnClickListener(view -> {
            TelaVerPets = new Intent(TelaMeusPetsActivity.this, BancoPetsActivity.class);
            TelaVerPets.putExtra("userId", userId);
            startActivity(TelaVerPets);
        });

        // Botão Perfil
        btperfil.setOnClickListener(view -> {
            Intent intent = new Intent(TelaMeusPetsActivity.this, MeuPerfilActivity.class);
            intent.putExtra("userId", userId);
            startActivity(intent);
        });

        // Botão Campanhas
        btCampanhas.setOnClickListener(view -> {
            String localizacaoParaPesquisa = "Ceilândia Brasília";
            Intent intent = new Intent(this, TelaCampanhasActivity.class);
            intent.putExtra("LOCALIZACAO_USER", localizacaoParaPesquisa);
            startActivity(intent);
        });

        // NOVO: Botão Meus Agendamentos
        btMeusAgendamentos.setOnClickListener(view -> {
            verificarEAbrirAgendamentos();
        });

        // Intercepta botão "Voltar" do sistema
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                new AlertDialog.Builder(TelaMeusPetsActivity.this)
                        .setTitle("Sair da conta")
                        .setMessage("Deseja sair da sua conta?")
                        .setPositiveButton("Sim", (dialog, which) -> {
                            Intent intent = new Intent(TelaMeusPetsActivity.this, LoginCadastroActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        })
                        .setNegativeButton("Não", null)
                        .show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Atualiza o nome sempre que a tela volta ao foco (ex.: após editar o perfil)
        exibirNomeUsuario(userId);
    }

    // RNF010: informa uma vez, para cada usuário, que os dados ficam só neste aparelho.
    // A preferência guarda apenas que o aviso já foi lido (nenhum dado pessoal).
    private void mostrarAvisoArmazenamentoSeNecessario() {
        if (userId == -1) return;
        SharedPreferences prefs = getSharedPreferences("vivapet_avisos", MODE_PRIVATE);
        String chave = "armazenamento_local_lido_" + userId;
        if (prefs.getBoolean(chave, false)) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.aviso_armazenamento_titulo)
                .setMessage(R.string.aviso_armazenamento)
                .setCancelable(false)
                .setPositiveButton("Entendi", (d, w) -> prefs.edit().putBoolean(chave, true).apply())
                .show();
    }

    //Método que faz a validação no banco de dados antes de abrir a tela
    private void verificarEAbrirAgendamentos() {
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        int quantidadeAgendamentos = 0;

        try {
            // Conta apenas os agendamentos do usuário logado (antes contava os de todos os usuários)
            cursor = db.rawQuery("SELECT COUNT(*) FROM agenda WHERE user_id = ?",
                    new String[]{String.valueOf(userId)});
            if (cursor != null && cursor.moveToFirst()) {
                quantidadeAgendamentos = cursor.getInt(0);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) cursor.close();
            if (db != null) db.close();
        }

        // Se estiver zerado, exibe o Popup
        if (quantidadeAgendamentos == 0) {
            new AlertDialog.Builder(this)
                    .setTitle("Nenhum Agendamento")
                    .setMessage("Você ainda não possui compromissos registrados. Consulte um estabelecimento para combinar o atendimento.")
                    .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                    .show();
        } else {
            // Se possuir agendamentos, envia para a tela de lista (que você criará no futuro)
            Intent intent = new Intent(TelaMeusPetsActivity.this, TelaMeusAgendamentosActivity.class);
            intent.putExtra("userId", userId);
            startActivity(intent);
        }
    }

    // Mostra nome do usuário no topo
    private void exibirNomeUsuario(int userId) {
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;

        try {
            cursor = db.query("usuarios", new String[]{"nome"}, "id = ?",
                    new String[]{String.valueOf(userId)}, null, null, null);

            if (cursor != null && cursor.moveToFirst()) {
                int indexNome = cursor.getColumnIndex("nome");

                if (indexNome >= 0) {
                    String nome = cursor.getString(indexNome);
                    txtBemVindoNome.setText("Olá, " + nome + "!");
                } else {
                    txtBemVindoNome.setText("Bem-vindo!");
                }
            } else {
                txtBemVindoNome.setText("Bem-vindo!");
            }
        } catch (Exception e) {
            txtBemVindoNome.setText("Bem-vindo!");
            e.printStackTrace();
        } finally {
            if (cursor != null) cursor.close();
            if (db != null) db.close();
        }
    }
}