package com.example.vivapet;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    private List<Mensagem> listaMensagens;

    public ChatAdapter(List<Mensagem> listaMensagens) {
        this.listaMensagens = listaMensagens;
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Agora usamos o nosso próprio layout (item_mensagem) em vez do simple_list_item_1
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mensagem, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        Mensagem mensagem = listaMensagens.get(position);
        holder.tvMensagem.setText(mensagem.getTexto());

        if (mensagem.isEnviadoPorUsuario()) {
            // Se for o usuário, alinha à direita e usa o balão verde
            holder.layoutContainer.setGravity(Gravity.END);
            holder.tvMensagem.setBackgroundResource(R.drawable.bg_balao_usuario);
        } else {
            // Se for a clínica, alinha à esquerda e usa o balão branco
            holder.layoutContainer.setGravity(Gravity.START);
            holder.tvMensagem.setBackgroundResource(R.drawable.bg_balao_atendente);
        }
    }

    @Override
    public int getItemCount() {
        return listaMensagens.size();
    }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView tvMensagem;
        LinearLayout layoutContainer;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMensagem = itemView.findViewById(R.id.tvMensagem);
            layoutContainer = itemView.findViewById(R.id.layoutMensagemContainer);
        }
    }
}