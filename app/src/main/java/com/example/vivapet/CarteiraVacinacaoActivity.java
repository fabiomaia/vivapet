package com.example.vivapet;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Carteira de vacinação individual: lista, registra, edita e exclui as vacinas de UM pet.
 * Datas são gravadas como "yyyy-MM-dd" (tabela vacinas) e exibidas como "dd/MM/yyyy".
 */
public class CarteiraVacinacaoActivity extends AppCompatActivity {

    private static final String[] VACINAS_CACHORRO = {
            "V8 (Polivalente)", "V10 (Polivalente)", "Antirrábica", "Gripe canina (Tosse dos canis)",
            "Giárdia", "Leishmaniose"};
    private static final String[] VACINAS_GATO = {
            "V3 (Tríplice felina)", "V4 (Quádrupla felina)", "V5 (Quíntupla felina)", "Antirrábica",
            "FeLV (Leucemia felina)"};
    private static final String[] DOSES = {
            "1ª dose", "2ª dose", "3ª dose", "Dose única", "Reforço anual"};

    // Dias de antecedência para avisar que a próxima dose está chegando
    private static final int DIAS_AVISO = 30;

    private DatabaseHelper dbHelper;
    private int userId, petId;
    private String petNome, petEspecie, petNascimento;

    private RecyclerView rvVacinas;
    private TextView txtResumo, txtSemVacinas;
    private final List<Vacina> vacinas = new ArrayList<>();
    private VacinaAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_carteira_vacinacao);

        userId = getIntent().getIntExtra("userId", -1);
        petId = getIntent().getIntExtra("petId", -1);
        dbHelper = new DatabaseHelper(this);

        if (!carregarPet()) {
            Toast.makeText(this, "Pet não encontrado.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        TextView txtPet = findViewById(R.id.txtPetCarteira);
        TextView txtInfo = findViewById(R.id.txtPetInfoCarteira);
        ImageView imgPet = findViewById(R.id.imgPetCarteira);
        txtPet.setText(petNome);
        txtInfo.setText(petEspecie + " · " + DataNascimentoPet.calcularIdade(petNascimento));
        imgPet.setImageResource(ehGato() ? R.drawable.gato : R.drawable.cachorro);

        txtResumo = findViewById(R.id.txtResumoVacinas);
        txtSemVacinas = findViewById(R.id.txtSemVacinas);
        rvVacinas = findViewById(R.id.rvVacinas);
        rvVacinas.setLayoutManager(new LinearLayoutManager(this));
        adapter = new VacinaAdapter();
        rvVacinas.setAdapter(adapter);

        Button btAdicionar = findViewById(R.id.btAdicionarVacina);
        btAdicionar.setOnClickListener(v -> abrirFormulario(null));

        // Mantém o acesso ao calendário geral da espécie (tela informativa que já existia)
        Button btCalendario = findViewById(R.id.btCalendarioEspecie);
        btCalendario.setOnClickListener(v -> {
            Intent intent = new Intent(this, ehGato() ? VacinasGatoActivity.class : VacinasCachorroActivity.class);
            intent.putExtra("userId", userId);
            startActivity(intent);
        });

        carregarVacinas();
    }

    private boolean ehGato() {
        return "Gato".equalsIgnoreCase(petEspecie);
    }

    // Confere também o dono: um usuário não abre a carteira do pet de outro
    private boolean carregarPet() {
        if (petId == -1) return false;
        Cursor c = dbHelper.getDatabase().rawQuery(
                "SELECT nome, especie, data_nascimento FROM pets WHERE id=? AND user_id=?",
                new String[]{String.valueOf(petId), String.valueOf(userId)});
        try {
            if (!c.moveToFirst()) return false;
            petNome = c.getString(0);
            petEspecie = c.getString(1);
            petNascimento = c.getString(2);
            return true;
        } finally {
            c.close();
        }
    }

    private void carregarVacinas() {
        vacinas.clear();
        Cursor c = dbHelper.getVacinasDoPet(petId);
        try {
            while (c.moveToNext()) {
                Vacina v = new Vacina();
                v.id = c.getInt(c.getColumnIndexOrThrow("id"));
                v.nome = c.getString(c.getColumnIndexOrThrow("nome"));
                v.dose = c.getString(c.getColumnIndexOrThrow("dose"));
                v.dataAplicacao = c.getString(c.getColumnIndexOrThrow("data_aplicacao"));
                v.proximaDose = c.getString(c.getColumnIndexOrThrow("proxima_dose"));
                v.local = c.getString(c.getColumnIndexOrThrow("local_aplicacao"));
                v.observacoes = c.getString(c.getColumnIndexOrThrow("observacoes"));
                vacinas.add(v);
            }
        } finally {
            c.close();
        }
        adapter.notifyDataSetChanged();
        atualizarResumo();
    }

    private void atualizarResumo() {
        boolean vazio = vacinas.isEmpty();
        txtSemVacinas.setVisibility(vazio ? View.VISIBLE : View.GONE);
        rvVacinas.setVisibility(vazio ? View.GONE : View.VISIBLE);

        int atrasadas = 0, emBreve = 0;
        for (Vacina v : vacinas) {
            int s = status(v);
            if (s == STATUS_ATRASADA) atrasadas++;
            else if (s == STATUS_EM_BREVE) emBreve++;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(vacinas.size()).append(vacinas.size() == 1 ? " vacina registrada" : " vacinas registradas");
        if (atrasadas > 0) sb.append(" · ").append(atrasadas).append(atrasadas == 1 ? " atrasada" : " atrasadas");
        if (emBreve > 0) sb.append(" · ").append(emBreve).append(emBreve == 1 ? " vence em breve" : " vencem em breve");
        txtResumo.setText(sb.toString());
    }

    // ------------------------------------------------------------------
    // Status da próxima dose
    // ------------------------------------------------------------------
    private static final int STATUS_SEM_PROXIMA = 0, STATUS_EM_DIA = 1, STATUS_EM_BREVE = 2, STATUS_ATRASADA = 3;

    private static boolean vazio(String s) {
        return s == null || s.trim().isEmpty();
    }

    // Datas no formato yyyy-MM-dd podem ser comparadas como texto
    private int status(Vacina v) {
        if (vazio(v.proximaDose)) return STATUS_SEM_PROXIMA;
        if (v.proximaDose.compareTo(DataNascimentoPet.hojeBanco()) < 0) return STATUS_ATRASADA;
        if (v.proximaDose.compareTo(DataNascimentoPet.hojeMaisDiasBanco(DIAS_AVISO)) <= 0) return STATUS_EM_BREVE;
        return STATUS_EM_DIA;
    }

    // ------------------------------------------------------------------
    // Formulário de registro / edição
    // ------------------------------------------------------------------
    private void abrirFormulario(Vacina existente) {
        View layout = LayoutInflater.from(this).inflate(R.layout.dialog_vacina, null);
        AutoCompleteTextView edtNome = layout.findViewById(R.id.edtVacinaNome);
        AutoCompleteTextView edtDose = layout.findViewById(R.id.edtVacinaDose);
        EditText edtAplicacao = layout.findViewById(R.id.edtDataAplicacao);
        EditText edtProxima = layout.findViewById(R.id.edtProximaDose);
        EditText edtLocal = layout.findViewById(R.id.edtLocalVacina);
        EditText edtObs = layout.findViewById(R.id.edtObsVacina);

        configurarSugestoes(edtNome, ehGato() ? VACINAS_GATO : VACINAS_CACHORRO);
        configurarSugestoes(edtDose, DOSES);

        // Aplicação: entre o nascimento do pet e hoje
        long nascimento = DataNascimentoPet.bancoParaMillis(petNascimento);
        if (nascimento < 0) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.YEAR, -DataNascimentoPet.IDADE_MAXIMA_ANOS);
            nascimento = c.getTimeInMillis();
        }
        final long minAplicacao = nascimento;
        edtAplicacao.setOnClickListener(v -> DataNascimentoPet.abrirCalendario(this, edtAplicacao,
                minAplicacao, System.currentTimeMillis(), "Data da aplicação"));

        // Próxima dose: depois da aplicação, até 5 anos à frente; toque longo limpa o campo
        edtProxima.setOnClickListener(v -> {
            long aplic = DataNascimentoPet.bancoParaMillis(
                    DataNascimentoPet.telaParaBanco(edtAplicacao.getText().toString()));
            long min = aplic > 0 ? aplic + 24L * 60 * 60 * 1000 : minAplicacao;
            Calendar max = Calendar.getInstance();
            max.add(Calendar.YEAR, 5);
            DataNascimentoPet.abrirCalendario(this, edtProxima, min, max.getTimeInMillis(), "Próxima dose");
        });
        edtProxima.setOnLongClickListener(v -> {
            edtProxima.setText("");
            Toast.makeText(this, "Próxima dose removida.", Toast.LENGTH_SHORT).show();
            return true;
        });

        if (existente != null) {
            edtNome.setText(existente.nome);
            edtDose.setText(existente.dose);
            edtAplicacao.setText(DataNascimentoPet.bancoParaTela(existente.dataAplicacao));
            edtProxima.setText(DataNascimentoPet.bancoParaTela(existente.proximaDose));
            edtLocal.setText(existente.local);
            edtObs.setText(existente.observacoes);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(existente == null ? "Registrar Vacina" : "Editar Vacina")
                .setView(layout)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null);
        if (existente != null) builder.setNeutralButton("Excluir", null);
        AlertDialog dialog = builder.create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (salvar(existente, edtNome, edtDose, edtAplicacao, edtProxima, edtLocal, edtObs)) {
                    dialog.dismiss();
                }
            });
            if (existente != null) {
                Button btExcluir = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
                btExcluir.setTextColor(Color.parseColor("#E53935"));
                btExcluir.setOnClickListener(v -> confirmarExclusao(existente, dialog));
            }
        });
        dialog.show();
    }

    private void configurarSugestoes(AutoCompleteTextView campo, String[] opcoes) {
        campo.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, opcoes));
        campo.setOnClickListener(v -> campo.showDropDown());
        campo.setOnFocusChangeListener((v, temFoco) -> {
            if (temFoco && campo.getText().length() == 0) campo.post(campo::showDropDown);
        });
    }

    private boolean salvar(Vacina existente, EditText edtNome, EditText edtDose, EditText edtAplicacao,
                           EditText edtProxima, EditText edtLocal, EditText edtObs) {
        String nome = edtNome.getText().toString().trim();
        String dose = edtDose.getText().toString().trim();
        String aplicacaoTela = edtAplicacao.getText().toString().trim();
        String proximaTela = edtProxima.getText().toString().trim();
        String local = edtLocal.getText().toString().trim();
        String obs = edtObs.getText().toString().trim();

        if (nome.isEmpty()) {
            edtNome.setError("Informe o nome da vacina.");
            edtNome.requestFocus();
            return false;
        }
        if (aplicacaoTela.isEmpty()) {
            Toast.makeText(this, "Informe a data da aplicação.", Toast.LENGTH_SHORT).show();
            return false;
        }

        String aplicacao = DataNascimentoPet.telaParaBanco(aplicacaoTela);
        if (aplicacao == null || aplicacao.compareTo(DataNascimentoPet.hojeBanco()) > 0) {
            Toast.makeText(this, "A data da aplicação não pode ser no futuro.", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (petNascimento != null && aplicacao.compareTo(petNascimento) < 0) {
            Toast.makeText(this, "A aplicação não pode ser antes do nascimento do pet ("
                    + DataNascimentoPet.bancoParaTela(petNascimento) + ").", Toast.LENGTH_LONG).show();
            return false;
        }

        String proxima = null;
        if (!proximaTela.isEmpty()) {
            proxima = DataNascimentoPet.telaParaBanco(proximaTela);
            if (proxima == null || proxima.compareTo(aplicacao) <= 0) {
                Toast.makeText(this, "A próxima dose deve ser depois da data da aplicação.", Toast.LENGTH_LONG).show();
                return false;
            }
        }

        boolean ok;
        if (existente == null) {
            ok = dbHelper.inserirVacina(petId, nome, vazioParaNull(dose), aplicacao, proxima,
                    vazioParaNull(local), vazioParaNull(obs)) != -1;
        } else {
            ok = dbHelper.atualizarVacina(existente.id, nome, vazioParaNull(dose), aplicacao, proxima,
                    vazioParaNull(local), vazioParaNull(obs));
        }

        if (!ok) {
            Toast.makeText(this, "Erro ao salvar a vacina.", Toast.LENGTH_SHORT).show();
            return false;
        }
        Toast.makeText(this, existente == null ? "Vacina registrada!" : "Vacina atualizada!", Toast.LENGTH_SHORT).show();
        carregarVacinas();
        return true;
    }

    private static String vazioParaNull(String s) {
        return vazio(s) ? null : s;
    }

    private void confirmarExclusao(Vacina v, AlertDialog formulario) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir vacina")
                .setMessage("Deseja excluir o registro \"" + v.nome + "\" de "
                        + DataNascimentoPet.bancoParaTela(v.dataAplicacao) + "?")
                .setPositiveButton("Sim", (d, w) -> {
                    if (dbHelper.deletarVacina(v.id)) {
                        Toast.makeText(this, "Vacina excluída.", Toast.LENGTH_SHORT).show();
                        formulario.dismiss();
                        carregarVacinas();
                    } else {
                        Toast.makeText(this, "Erro ao excluir.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Não", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dbHelper != null) dbHelper.closeDatabase();
    }

    // ------------------------------------------------------------------
    // Lista
    // ------------------------------------------------------------------
    static class Vacina {
        int id;
        String nome, dose, dataAplicacao, proximaDose, local, observacoes;
    }

    class VacinaAdapter extends RecyclerView.Adapter<VacinaAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_vacina, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Vacina v = vacinas.get(position);
            h.nome.setText(v.nome);
            h.dose.setText(vazio(v.dose) ? "Dose não informada" : v.dose);
            h.aplicacao.setText("Aplicada em: " + DataNascimentoPet.bancoParaTela(v.dataAplicacao));
            h.proxima.setText(vazio(v.proximaDose) ? "Sem próxima dose agendada"
                    : "Próxima dose: " + DataNascimentoPet.bancoParaTela(v.proximaDose));
            h.local.setVisibility(vazio(v.local) ? View.GONE : View.VISIBLE);
            h.local.setText("Local: " + v.local);
            h.obs.setVisibility(vazio(v.observacoes) ? View.GONE : View.VISIBLE);
            h.obs.setText(v.observacoes);

            String texto;
            int cor;
            switch (status(v)) {
                case STATUS_ATRASADA: texto = "Atrasada"; cor = Color.parseColor("#E53935"); break;
                case STATUS_EM_BREVE: texto = "Em breve"; cor = Color.parseColor("#FB8C00"); break;
                case STATUS_EM_DIA:   texto = "Em dia";   cor = Color.parseColor("#43A047"); break;
                default:              texto = "Aplicada"; cor = Color.parseColor("#78909C"); break;
            }
            GradientDrawable fundo = new GradientDrawable();
            fundo.setColor(cor);
            fundo.setCornerRadius(40f);
            h.status.setBackground(fundo);
            h.status.setText(texto);

            h.itemView.setOnClickListener(x -> abrirFormulario(v));
        }

        @Override
        public int getItemCount() {
            return vacinas.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView nome, status, dose, aplicacao, proxima, local, obs;

            VH(@NonNull View item) {
                super(item);
                nome = item.findViewById(R.id.txtVacinaNome);
                status = item.findViewById(R.id.txtVacinaStatus);
                dose = item.findViewById(R.id.txtVacinaDose);
                aplicacao = item.findViewById(R.id.txtVacinaAplicacao);
                proxima = item.findViewById(R.id.txtVacinaProxima);
                local = item.findViewById(R.id.txtVacinaLocal);
                obs = item.findViewById(R.id.txtVacinaObs);
            }
        }
    }
}
