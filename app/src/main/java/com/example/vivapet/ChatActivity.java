package com.example.vivapet;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.text.Normalizer;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ChatAdapter adapter;
    private List<Mensagem> mensagens;
    private EditText editMensagem;
    private Button btnEnviar;
    private String nomePetShop;
    // Handler() sem Looper é depreciado; e as respostas pendentes são canceladas no onDestroy
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // Esconde a ActionBar nativa (aquela roxa padrão do Android)
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        if (getIntent() != null && getIntent().hasExtra("NOME_PETSHOP")) {
            nomePetShop = getIntent().getStringExtra("NOME_PETSHOP");
        } else {
            nomePetShop = "Pet Shop";
        }

        // Mapeia o título do nosso novo banner e define o nome da clínica
        TextView tvTituloBanner = findViewById(R.id.tvTituloBanner);
        tvTituloBanner.setText("Chat com " + nomePetShop);

        recyclerView = findViewById(R.id.recyclerViewChat);
        editMensagem = findViewById(R.id.editMensagem);
        btnEnviar = findViewById(R.id.btnEnviar);

        mensagens = new ArrayList<>();
        adapter = new ChatAdapter(mensagens);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        // Atendimento automatizado: as respostas são geradas no próprio aparelho e a conversa
        // NÃO é enviada à clínica. Os textos deixam isso claro e não prometem atendimento humano.
        simularRespostaAtendente("Olá! Eu sou a Vivi, assistente virtual do VivaPet. Respondo automaticamente "
                + "dúvidas comuns sobre a " + nomePetShop + ". Esta conversa não é enviada à clínica: para "
                + "confirmar valores, horários ou atendimento, use o telefone exibido nos detalhes da clínica. "
                + "Posso ajudar com banho e tosa, consulta, vacinas, castração, endereço ou horário.");

        btnEnviar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String texto = editMensagem.getText().toString().trim();
                if (!texto.isEmpty()) {
                    mensagens.add(new Mensagem(texto, true));
                    adapter.notifyItemInserted(mensagens.size() - 1);
                    recyclerView.scrollToPosition(mensagens.size() - 1);
                    editMensagem.setText("");

                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            processarRespostaAutomatica(texto);
                        }
                    }, 1500);
                }
            }
        });
    }

    private void simularRespostaAtendente(String texto) {
        mensagens.add(new Mensagem(texto, false));
        adapter.notifyItemInserted(mensagens.size() - 1);
        recyclerView.scrollToPosition(mensagens.size() - 1);
    }

    private void processarRespostaAutomatica(String mensagemUsuario) {
        String resposta;

        // Converte para minúscula e remove os acentos (ex: "vacinação" vira "vacinacao")
        String msgLimpa = removerAcentos(mensagemUsuario.toLowerCase());

        // As respostas são informativas e iguais para todas as clínicas: não afirmam serviços,
        // preços ou horários específicos (o app não recebe esses dados da clínica).
        if (msgLimpa.contains("banho") || msgLimpa.contains("tosa")) {
            resposta = "Muitas clínicas e pet shops oferecem banho e tosa, mas o VivaPet não recebe a agenda desse serviço. "
                    + "Confirme a disponibilidade e os valores com a " + nomePetShop + " pelo telefone exibido nos detalhes da clínica.";

        } else if (msgLimpa.contains("consulta") || msgLimpa.contains("veterinario")) {
            resposta = "Você pode registrar um agendamento pelo botão de agendamento nos detalhes da clínica. "
                    + "O agendamento fica salvo no seu aparelho e não é enviado à clínica, por isso confirme também por telefone.";

        } else if (msgLimpa.contains("vacina")) {
            resposta = "Para acompanhar as vacinas do seu pet, use a Carteira de Vacinação em \"Ver Meus Pets\": "
                    + "lá você registra cada dose e vê as que estão atrasadas ou próximas. "
                    + "Para saber quais vacinas a " + nomePetShop + " aplica e os valores, ligue para a clínica.";

        } else if (msgLimpa.contains("castra")) {
            resposta = "A castração exige avaliação veterinária e exames antes da cirurgia, e os valores variam conforme espécie, peso e sexo. "
                    + "Consulte a " + nomePetShop + " pelo telefone exibido nos detalhes da clínica.";

        } else if (msgLimpa.contains("endereco") || msgLimpa.contains("local")) {
            resposta = "O endereço e a localização da " + nomePetShop + " aparecem no mapa e na tela de detalhes da clínica. "
                    + "Feche este chat para consultá-los.";

        } else if (msgLimpa.contains("horario") || msgLimpa.contains("funcionamento") || msgLimpa.contains("aberto")) {
            resposta = "O horário de funcionamento da " + nomePetShop + " aparece na tela de detalhes da clínica, conforme informado pelo Google. "
                    + "Ele pode mudar em feriados, então confirme por telefone antes de ir.";

        } else {
            // Resposta padrão: deixa claro que não há atendente humano nem envio da mensagem
            resposta = "Desculpe, sou um assistente automático e não entendi sua pergunta. Esta conversa não é enviada à clínica. "
                    + "Para falar com uma pessoa, ligue para a " + nomePetShop + " (telefone nos detalhes da clínica). "
                    + "Posso ajudar com: banho e tosa, consulta, vacinas, castração, endereço ou horário.";
        }

        simularRespostaAtendente(resposta);
    }

    // Função auxiliar que remove acentos de qualquer palavra digitada
    private String removerAcentos(String texto) {
        if (texto == null) {
            return "";
        }
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD);
        // Substitui tudo que for marcação de acento por nada
        return normalizado.replaceAll("[\\p{InCombiningDiacriticalMarks}]", "");
    }
}