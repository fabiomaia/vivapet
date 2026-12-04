package com.example.vivapet;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class TelaGerUsuariosActivity extends ComponentActivity {

    RecyclerView rvUsuarios;
    UsuarioAdapter adapter;
    List<Usuario> listaUsuarios;
    DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Vincula a classe ao arquivo XML que configuramos
        setContentView(R.layout.activity_gerenciar_usuarios);

        // Inicializa o RecyclerView e define o layout como lista vertical (LinearLayout)
        rvUsuarios = findViewById(R.id.rvUsuarios);
        rvUsuarios.setLayoutManager(new LinearLayoutManager(this));

        // Inicializa a conexão com o helper do banco de dados
        dbHelper = new DatabaseHelper(this);
        listaUsuarios = new ArrayList<>();

        try {
            // Busca os dados do SQLite e adiciona na lista de usuários
            buscarUsuariosNoBanco();

            // Configura o Adaptador com os usuários encontrados e acopla ao RecyclerView
            adapter = new UsuarioAdapter(listaUsuarios);
            rvUsuarios.setAdapter(adapter);

            // Alerta simples caso não haja nenhum usuário cadastrado no sistema
            if (listaUsuarios.isEmpty()) {
                Toast.makeText(this, "Nenhum usuário cadastrado encontrado.", Toast.LENGTH_LONG).show();
            }

        } catch (Exception e) {
            Toast.makeText(this, "Erro ao carregar lista: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
    }

    /**
     * Faz a leitura completa da tabela 'usuarios' e popula a lista de exibição.
     */
    private void buscarUsuariosNoBanco() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        // Faz a busca trazendo ID, Nome, Email e Senha de todos do banco
        Cursor cursor = db.rawQuery("SELECT id, nome, email, senha FROM usuarios", null);

        if (cursor != null) {
            if (cursor.moveToFirst()) {
                // Índices das colunas para evitar o erro de depreciação do Android
                int idxId = cursor.getColumnIndex("id");
                int idxNome = cursor.getColumnIndex("nome");
                int idxEmail = cursor.getColumnIndex("email");
                int idxSenha = cursor.getColumnIndex("senha");

                do {
                    // Garante que os índices das colunas existem antes de coletar os dados
                    if (idxId >= 0 && idxNome >= 0 && idxEmail >= 0 && idxSenha >= 0) {
                        int id = cursor.getInt(idxId);
                        String nome = cursor.getString(idxNome);
                        String email = cursor.getString(idxEmail);
                        // A senha não é lida: está guardada como hash e não é exibida ao administrador
                        String senha = "";

                        // Executa uma subquery para verificar se este usuário específico possui pets
                        boolean temPets = verificarSeUsuarioTemPets(id, db);

                        // Cria o objeto usuário com os dados reais e insere na lista
                        Usuario usuario = new Usuario(id, nome, email, senha, temPets);
                        listaUsuarios.add(usuario);
                    }
                } while (cursor.moveToNext());
            }
            cursor.close();
        }
        db.close();
    }

    /**
     * Método auxiliar que verifica na tabela de pets se existe alguma linha associada ao ID do dono.
     */
    private boolean verificarSeUsuarioTemPets(int userId, SQLiteDatabase db) {
        try {
            // CORRIGIDO: id_usuario alterado para user_id de acordo com a estrutura real do seu banco
            Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM pets WHERE user_id = ?",
                    new String[]{String.valueOf(userId)});

            boolean possuiPets = false;
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    possuiPets = cursor.getInt(0) > 0;
                }
                cursor.close();
            }
            return possuiPets;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}