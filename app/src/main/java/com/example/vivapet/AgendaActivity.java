package com.example.vivapet;

import android.app.DatePickerDialog;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AgendaActivity extends AppCompatActivity {

    private int userId; // Variável para saber quem está agendando
    private String clinicaId;
    private String nomeClinica;
    private String dataSelecionada;
    private int idAgendamentoEditar = -1;

    private DatabaseHelper dbHelper;
    private Button btnEscolherData;
    private Button[] botoesHorarios;
    private String[] horariosStr = {"10:00", "11:00", "12:00", "13:00", "14:00", "15:00", "16:00"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agenda);

        // Pega os dados recebidos da Intent
        userId = getIntent().getIntExtra("userId", -1);
        clinicaId = getIntent().getStringExtra("CLINICA_ID");
        nomeClinica = getIntent().getStringExtra("NOME_CLINICA");
        idAgendamentoEditar = getIntent().getIntExtra("AGENDAMENTO_ID_EDITAR", -1);

        if (nomeClinica == null || nomeClinica.isEmpty()) {
            nomeClinica = "Clínica Veterinária";
        }

        TextView tvNomeClinica = findViewById(R.id.tv_nome_clinica_agenda);
        tvNomeClinica.setText(nomeClinica);

        dbHelper = new DatabaseHelper(this);
        btnEscolherData = findViewById(R.id.btn_escolher_data);

        mapearBotoes();
        configurarDataInicial();

        btnEscolherData.setOnClickListener(v -> abrirCalendario());
    }

    private void configurarDataInicial() {
        Calendar calendario = Calendar.getInstance();
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        dataSelecionada = sdf.format(calendario.getTime());

        btnEscolherData.setText("Data: " + dataSelecionada);
        atualizarHorariosNaTela();
    }

    private void abrirCalendario() {
        Calendar calendario = Calendar.getInstance();
        int ano = calendario.get(Calendar.YEAR);
        int mes = calendario.get(Calendar.MONTH);
        int dia = calendario.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    Calendar dataEscolhida = Calendar.getInstance();
                    dataEscolhida.set(year, month, dayOfMonth);
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                    dataSelecionada = sdf.format(dataEscolhida.getTime());

                    btnEscolherData.setText("Data: " + dataSelecionada);
                    atualizarHorariosNaTela();
                }, ano, mes, dia);

        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        datePickerDialog.show();
    }

    private void mapearBotoes() {
        botoesHorarios = new Button[]{
                findViewById(R.id.btn_10h), findViewById(R.id.btn_11h),
                findViewById(R.id.btn_12h), findViewById(R.id.btn_13h),
                findViewById(R.id.btn_14h), findViewById(R.id.btn_15h),
                findViewById(R.id.btn_16h)
        };
    }

    private void atualizarHorariosNaTela() {
        List<String> horariosOcupados = dbHelper.getHorariosOcupados(clinicaId, dataSelecionada);

        for (int i = 0; i < botoesHorarios.length; i++) {
            Button btn = botoesHorarios[i];
            String hora = horariosStr[i];

            if (horariosOcupados.contains(hora)) {
                btn.setEnabled(false);
                btn.setBackgroundColor(Color.LTGRAY);
                btn.setText(hora + " (Indisponível)");
            } else {
                btn.setEnabled(true);
                btn.setBackgroundColor(getResources().getColor(com.google.android.material.R.color.design_default_color_primary));
                btn.setText(hora);
                btn.setOnClickListener(null);
                btn.setOnClickListener(v -> abrirDialogFormulario(hora));
            }
        }
    }

    private void abrirDialogFormulario(String horarioEscolhido) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_form_agendamento, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();

        TextView tvHorario = dialogView.findViewById(R.id.tv_horario_selecionado);
        EditText edtNome = dialogView.findViewById(R.id.edt_nome_tutor);
        EditText edtTelefone = dialogView.findViewById(R.id.edt_telefone);
        EditText edtNomePet = dialogView.findViewById(R.id.edt_nome_pet);
        EditText edtRacaPet = dialogView.findViewById(R.id.edt_raca_pet);
        EditText edtMotivo = dialogView.findViewById(R.id.edt_motivo);
        Button btnConfirmar = dialogView.findViewById(R.id.btn_confirmar_agendamento);

        // O pet é escolhido entre os pets do usuário (UC008): o agendamento fica ligado a ele por pet_id,
        // e excluir o pet remove seus compromissos locais (RN005)
        final int[] petIdSelecionado = {-1};
        edtNomePet.setHint("Pet (toque para escolher)");
        edtNomePet.setFocusable(false);
        edtNomePet.setClickable(true);
        edtNomePet.setOnClickListener(v -> escolherPet(edtNomePet, edtRacaPet, petIdSelecionado));

        if (idAgendamentoEditar != -1) {
            tvHorario.setText("Alterando para: " + dataSelecionada + " às " + horarioEscolhido);
            btnConfirmar.setText("Salvar Alteração");

            Cursor cursor = dbHelper.getAgendamentoPorId(idAgendamentoEditar);
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    edtNome.setText(cursor.getString(cursor.getColumnIndexOrThrow("tutor")));
                    edtTelefone.setText(cursor.getString(cursor.getColumnIndexOrThrow("telefone")));
                    edtNomePet.setText(cursor.getString(cursor.getColumnIndexOrThrow("pet")));
                    edtRacaPet.setText(cursor.getString(cursor.getColumnIndexOrThrow("raca")));
                    edtMotivo.setText(cursor.getString(cursor.getColumnIndexOrThrow("motivo")));
                    int idxPet = cursor.getColumnIndex("pet_id");
                    if (idxPet != -1 && !cursor.isNull(idxPet)) petIdSelecionado[0] = cursor.getInt(idxPet);
                }
                cursor.close();
            }
        } else {
            tvHorario.setText("Agendando para: " + dataSelecionada + " às " + horarioEscolhido);
        }

        btnConfirmar.setOnClickListener(v -> {
            String nome = edtNome.getText().toString().trim();
            String telefone = edtTelefone.getText().toString().trim();
            String pet = edtNomePet.getText().toString().trim();
            String raca = edtRacaPet.getText().toString().trim();
            String motivo = edtMotivo.getText().toString().trim();

            if (nome.isEmpty() || telefone.isEmpty()) {
                Toast.makeText(this, "Preencha os campos obrigatórios!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (petIdSelecionado[0] == -1) {
                Toast.makeText(this, "Escolha o pet na lista dos seus pets.", Toast.LENGTH_SHORT).show();
                return;
            }

            boolean sucesso;
            if (idAgendamentoEditar != -1) {
                sucesso = dbHelper.atualizarAgendamento(idAgendamentoEditar, petIdSelecionado[0], dataSelecionada, horarioEscolhido, nome, telefone, pet, raca, motivo);
            } else {
                // AGORA SALVA COM O USER_ID E O PET ESCOLHIDO
                sucesso = dbHelper.inserirAgendamento(userId, petIdSelecionado[0], clinicaId, nomeClinica, dataSelecionada, horarioEscolhido, nome, telefone, pet, raca, motivo);
            }

            if (sucesso) {
                dialog.dismiss();
                if (idAgendamentoEditar != -1) {
                    mostrarSucesso("AGENDAMENTO ALTERADO COM SUCESSO.");
                } else {
                    mostrarSucesso("AGENDAMENTO FEITO COM SUCESSO.");
                }
                atualizarHorariosNaTela();
            } else {
                Toast.makeText(this, "Erro ao processar agendamento.", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    // Lista os pets do usuário logado; ao escolher, preenche nome e raça e guarda o id
    private void escolherPet(EditText edtNomePet, EditText edtRacaPet, int[] petIdSelecionado) {
        List<Integer> ids = new ArrayList<>();
        List<String> nomes = new ArrayList<>();
        List<String> racas = new ArrayList<>();
        Cursor c = dbHelper.getDatabase().rawQuery(
                "SELECT id, nome, raca FROM pets WHERE user_id=? ORDER BY nome",
                new String[]{String.valueOf(userId)});
        try {
            while (c.moveToNext()) {
                ids.add(c.getInt(0));
                nomes.add(c.getString(1));
                racas.add(c.getString(2));
            }
        } finally {
            c.close();
        }
        if (ids.isEmpty()) {
            Toast.makeText(this, "Cadastre um pet em \"Cadastrar Pet\" antes de agendar.", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Escolha o pet")
                .setItems(nomes.toArray(new String[0]), (d, i) -> {
                    petIdSelecionado[0] = ids.get(i);
                    edtNomePet.setText(nomes.get(i));
                    edtRacaPet.setText(racas.get(i));
                })
                .show();
    }

    private void mostrarSucesso(String mensagem) {
        new AlertDialog.Builder(this)
                .setTitle("Sucesso!")
                .setMessage(mensagem)
                .setPositiveButton("OK", (dialogInterface, i) -> {
                    dialogInterface.dismiss();
                    if (idAgendamentoEditar != -1) {
                        finish();
                    }
                })
                .setCancelable(false)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dbHelper != null) {
            dbHelper.closeDatabase();
        }
    }
}