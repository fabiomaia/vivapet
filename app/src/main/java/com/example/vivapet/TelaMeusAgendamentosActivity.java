package com.example.vivapet;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class TelaMeusAgendamentosActivity extends AppCompatActivity {

    private RecyclerView rvAgendamentos;
    private DatabaseHelper dbHelper;
    private AgendamentoAdapter adapter;
    private List<Agendamento> listaAgendamentos;
    private int userId; // Variável do Usuário Logado

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tela_meus_agendamentos);

        // Pega o ID do usuário que abriu a tela
        userId = getIntent().getIntExtra("userId", -1);

        rvAgendamentos = findViewById(R.id.rvAgendamentos);
        rvAgendamentos.setLayoutManager(new LinearLayoutManager(this));

        dbHelper = new DatabaseHelper(this);
        listaAgendamentos = new ArrayList<>();

        carregarAgendamentos();
    }

    @Override
    protected void onResume() {
        super.onResume();
        carregarAgendamentos();
    }

    private void carregarAgendamentos() {
        listaAgendamentos.clear();
        // Agora busca APENAS os do usuário logado!
        Cursor cursor = dbHelper.getAgendamentosPorUsuario(userId);

        if (cursor != null) {
            if (cursor.moveToFirst()) {
                do {
                    Agendamento ag = new Agendamento();
                    ag.id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
                    ag.clinicaId = cursor.getString(cursor.getColumnIndexOrThrow("clinica_id"));
                    ag.nomeClinica = cursor.getString(cursor.getColumnIndexOrThrow("nome_clinica"));
                    ag.data = cursor.getString(cursor.getColumnIndexOrThrow("data"));
                    ag.horario = cursor.getString(cursor.getColumnIndexOrThrow("horario"));
                    ag.pet = cursor.getString(cursor.getColumnIndexOrThrow("pet"));

                    listaAgendamentos.add(ag);
                } while (cursor.moveToNext());
            }
            cursor.close();
        }

        if (adapter == null) {
            adapter = new AgendamentoAdapter(listaAgendamentos);
            rvAgendamentos.setAdapter(adapter);
        } else {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dbHelper != null) dbHelper.close();
    }

    class Agendamento {
        int id;
        String clinicaId;
        String nomeClinica;
        String data;
        String horario;
        String pet;
    }

    class AgendamentoAdapter extends RecyclerView.Adapter<AgendamentoAdapter.ViewHolder> {
        private List<Agendamento> agendamentos;

        public AgendamentoAdapter(List<Agendamento> agendamentos) {
            this.agendamentos = agendamentos;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_agendamento, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Agendamento ag = agendamentos.get(position);
            holder.tvNome.setText(ag.nomeClinica); //Retirado o "Clínica: " + se necessário add depois
            holder.tvData.setText("Data: " + ag.data);
            holder.tvHorario.setText("Horário: " + ag.horario);
            holder.tvPet.setText("Pet: " + ag.pet);

            holder.itemView.setOnClickListener(v -> abrirOpcoesDialog(ag));
        }

        @Override
        public int getItemCount() {
            return agendamentos.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvNome, tvData, tvHorario, tvPet;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvNome = itemView.findViewById(R.id.tvCardNomeClinica);
                tvData = itemView.findViewById(R.id.tvCardData);
                tvHorario = itemView.findViewById(R.id.tvCardHorario);
                tvPet = itemView.findViewById(R.id.tvCardPet);
            }
        }
    }

    private void abrirOpcoesDialog(Agendamento ag) {
        String[] opcoes = {"Alterar Agendamento", "Cancelar Agendamento"};
        new AlertDialog.Builder(this)
                .setTitle(ag.nomeClinica + " (" + ag.data + " às " + ag.horario + ")")
                .setItems(opcoes, (dialog, which) -> {
                    if (which == 0) {
                        Toast.makeText(this, "Escolha um novo horário.", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(TelaMeusAgendamentosActivity.this, AgendaActivity.class);
                        intent.putExtra("userId", userId); // Envia o usuário para a tela de agenda
                        intent.putExtra("CLINICA_ID", ag.clinicaId);
                        intent.putExtra("NOME_CLINICA", ag.nomeClinica);
                        intent.putExtra("AGENDAMENTO_ID_EDITAR", ag.id);
                        startActivity(intent);
                    } else if (which == 1) {
                        confirmarCancelamento(ag);
                    }
                })
                .show();
    }

    private void confirmarCancelamento(Agendamento ag) {
        new AlertDialog.Builder(this)
                .setTitle("Cancelar Agendamento")
                .setMessage("Deseja cancelar este compromisso na sua agenda?")
                .setPositiveButton("Sim, Cancelar", (dialog, which) -> {
                    boolean sucesso = dbHelper.deletarAgendamento(ag.id);
                    if (sucesso) {
                        Toast.makeText(this, "Compromisso cancelado na agenda.", Toast.LENGTH_SHORT).show();
                        // Usa a posição atual do item (a posição capturada no bind fica
                        // desatualizada após remoções e apagava o item errado / crashava)
                        int position = listaAgendamentos.indexOf(ag);
                        if (position != -1) {
                            listaAgendamentos.remove(position);
                            adapter.notifyItemRemoved(position);
                        }
                    } else {
                        Toast.makeText(this, "Erro ao cancelar.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Não", null)
                .show();
    }
}