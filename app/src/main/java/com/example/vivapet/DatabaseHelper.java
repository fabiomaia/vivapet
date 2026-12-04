package com.example.vivapet;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = "DatabaseHelper";
    private static final String DATABASE_NAME = "banco_dados.db";
    // VERSÃO 5: Adição da coluna user_id na agenda para separar agendamentos por pessoa
    // VERSÃO 6: Senhas passam a ser salvas criptografadas (AES-GCM / Android Keystore)
    // VERSÃO 7: Pets passam a guardar a data de nascimento (yyyy-MM-dd) no lugar da idade
    // VERSÃO 8: Carteira de vacinação individual (tabela vacinas ligada ao pet)
    // VERSÃO 9: Agendamento ligado ao pet (agenda.pet_id) — excluir o pet remove seus compromissos (RN005)
    private static final int DATABASE_VERSION = 9;
    private SQLiteDatabase dbInstance;

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        Log.d(TAG, "Criando tabelas do banco de dados...");

        db.execSQL("CREATE TABLE IF NOT EXISTS usuarios (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "nome TEXT NOT NULL," +
                "email TEXT NOT NULL UNIQUE," +
                "senha TEXT NOT NULL)");

        criarTabelaPets(db, "pets");
        criarTabelaAgenda(db);
        criarTabelaVacinas(db);
        Log.d(TAG, "Banco de dados criado com sucesso.");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS agenda (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                        "clinica_id TEXT NOT NULL," +
                        "horario TEXT NOT NULL," +
                        "tutor TEXT NOT NULL," +
                        "telefone TEXT NOT NULL," +
                        "pet TEXT NOT NULL," +
                        "raca TEXT NOT NULL," +
                        "motivo TEXT NOT NULL)");
            } catch (Exception e) {}
        }
        if (oldVersion < 3) {
            try { db.execSQL("ALTER TABLE agenda ADD COLUMN data TEXT DEFAULT ''"); } catch (Exception e) {}
        }
        if (oldVersion < 4) {
            try { db.execSQL("ALTER TABLE agenda ADD COLUMN nome_clinica TEXT DEFAULT 'Clínica Veterinária'"); } catch (Exception e) {}
        }
        if (oldVersion < 5) {
            // Adiciona o user_id para agendamentos antigos não quebrarem (-1 significa usuário desconhecido)
            try { db.execSQL("ALTER TABLE agenda ADD COLUMN user_id INTEGER DEFAULT -1"); } catch (Exception e) {}
        }
        if (oldVersion < 6) {
            converterSenhasAntigas(db);
        }
        if (oldVersion < 7) {
            migrarIdadeParaDataNascimento(db);
        }
        if (oldVersion < 8) {
            criarTabelaVacinas(db);
        }
        if (oldVersion < 9) {
            ligarAgendaAoPet(db);
        }
    }

    // Acrescenta agenda.pet_id (FK para pets com ON DELETE CASCADE). Os agendamentos antigos só tinham
    // o nome do pet digitado; quando esse nome corresponde a um pet do mesmo usuário, o vínculo é preenchido.
    // Os que não correspondem ficam com pet_id NULL (continuam ligados apenas ao usuário).
    private void ligarAgendaAoPet(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            db.execSQL("ALTER TABLE agenda ADD COLUMN pet_id INTEGER REFERENCES pets(id) ON DELETE CASCADE");
            db.execSQL("UPDATE agenda SET pet_id = (SELECT p.id FROM pets p WHERE p.user_id = agenda.user_id " +
                    "AND lower(trim(p.nome)) = lower(trim(agenda.pet)) ORDER BY p.id LIMIT 1) WHERE pet_id IS NULL");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_agenda_pet ON agenda(pet_id)");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Carteira de vacinação: cada registro pertence a um pet; ao excluir o pet, as vacinas saem junto
    private void criarTabelaVacinas(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS vacinas (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "pet_id INTEGER NOT NULL," +
                "nome TEXT NOT NULL," +              // ex.: V10, Antirrábica
                "dose TEXT," +                       // ex.: 1ª dose, Reforço anual
                "data_aplicacao TEXT NOT NULL," +    // yyyy-MM-dd
                "proxima_dose TEXT," +               // yyyy-MM-dd (opcional)
                "local_aplicacao TEXT," +            // clínica ou veterinário (opcional)
                "observacoes TEXT," +
                "FOREIGN KEY(pet_id) REFERENCES pets(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_vacinas_pet ON vacinas(pet_id)");
    }

    private void criarTabelaPets(SQLiteDatabase db, String nomeTabela) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + nomeTabela + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "nome TEXT NOT NULL," +
                "data_nascimento TEXT NOT NULL," + // formato yyyy-MM-dd
                "raca TEXT NOT NULL," +
                "especie TEXT NOT NULL," +
                "user_id INTEGER NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES usuarios(id) ON DELETE CASCADE)");
    }

    // Recria a tabela pets trocando "idade" por "data_nascimento". Como só havia a idade em anos,
    // a data dos pets antigos é estimada como "hoje menos N anos" — o tutor pode corrigir depois em "Editar Pet".
    private void migrarIdadeParaDataNascimento(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            criarTabelaPets(db, "pets_nova");
            db.execSQL("INSERT INTO pets_nova (id, nome, data_nascimento, raca, especie, user_id) " +
                    "SELECT id, nome, date('now', 'localtime', '-' || COALESCE(idade, 0) || ' years'), " +
                    "raca, especie, user_id FROM pets");
            db.execSQL("DROP TABLE pets");
            db.execSQL("ALTER TABLE pets_nova RENAME TO pets");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // Converte as senhas gravadas em texto puro para hash com sal. Um registro que não puder ser
    // convertido agora permanece como está e é atualizado no próximo login (LoginCadastroActivity).
    private void converterSenhasAntigas(SQLiteDatabase db) {
        Cursor cursor = db.rawQuery("SELECT id, senha FROM usuarios", null);
        try {
            while (cursor.moveToNext()) {
                String senha = cursor.getString(1);
                if (senha != null && !CriptografiaSenha.estaComHash(senha)) {
                    String hash = CriptografiaSenha.converterLegado(senha);
                    if (hash == null) continue;
                    ContentValues values = new ContentValues();
                    values.put("senha", hash);
                    db.update("usuarios", values, "id=?", new String[]{String.valueOf(cursor.getInt(0))});
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Não foi possível converter as senhas antigas agora", e);
        } finally {
            cursor.close();
        }
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (!db.isReadOnly()) {
            db.execSQL("PRAGMA foreign_keys=ON;");
        }
    }

    private void criarTabelaAgenda(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS agenda (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "user_id INTEGER NOT NULL," + // NOVA COLUNA!
                "pet_id INTEGER REFERENCES pets(id) ON DELETE CASCADE," + // pet escolhido no agendamento
                "clinica_id TEXT NOT NULL," +
                "nome_clinica TEXT NOT NULL," +
                "data TEXT NOT NULL," +
                "horario TEXT NOT NULL," +
                "tutor TEXT NOT NULL," +
                "telefone TEXT NOT NULL," +
                "pet TEXT NOT NULL," +
                "raca TEXT NOT NULL," +
                "motivo TEXT NOT NULL," +
                "FOREIGN KEY(user_id) REFERENCES usuarios(id) ON DELETE CASCADE)"); // LIGADO AO USUÁRIO
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_agenda_pet ON agenda(pet_id)");
    }

    public SQLiteDatabase getDatabase() {
        if (dbInstance == null || !dbInstance.isOpen()) {
            dbInstance = this.getWritableDatabase();
        }
        return dbInstance;
    }

    public void closeDatabase() {
        if (dbInstance != null && dbInstance.isOpen()) {
            dbInstance.close();
        }
    }

    // ==============================================================
    // MÉTODOS DE MANIPULAÇÃO DA AGENDA
    // ==============================================================

    // Agora recebe o userId
    public boolean inserirAgendamento(int userId, int petId, String clinicaId, String nomeClinica, String data, String horario, String tutor, String telefone, String pet, String raca, String motivo) {
        SQLiteDatabase db = this.getDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("pet_id", petId);
        values.put("clinica_id", clinicaId);
        values.put("nome_clinica", nomeClinica);
        values.put("data", data);
        values.put("horario", horario);
        values.put("tutor", tutor);
        values.put("telefone", telefone);
        values.put("pet", pet);
        values.put("raca", raca);
        values.put("motivo", motivo);
        long result = db.insert("agenda", null, values);
        return result != -1;
    }

    public boolean atualizarAgendamento(int id, int petId, String data, String horario, String tutor, String telefone, String pet, String raca, String motivo) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("pet_id", petId);
        values.put("data", data);
        values.put("horario", horario);
        values.put("tutor", tutor);
        values.put("telefone", telefone);
        values.put("pet", pet);
        values.put("raca", raca);
        values.put("motivo", motivo);
        int linhasAfetadas = db.update("agenda", values, "id=?", new String[]{String.valueOf(id)});
        return linhasAfetadas > 0;
    }

    // Continua igual! Ele bloqueia os botões no mapa independentemente de quem agendou.
    public List<String> getHorariosOcupados(String clinicaId, String data) {
        List<String> horariosOcupados = new ArrayList<>();
        SQLiteDatabase db = this.getDatabase();
        Cursor cursor = db.query("agenda", new String[]{"horario"},
                "clinica_id=? AND data=?", new String[]{clinicaId, data},
                null, null, null);
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                do {
                    int indexHorario = cursor.getColumnIndex("horario");
                    if (indexHorario != -1) {
                        horariosOcupados.add(cursor.getString(indexHorario));
                    }
                } while (cursor.moveToNext());
            }
            cursor.close(); // fecha também quando não há resultados (antes vazava)
        }
        return horariosOcupados;
    }

    // NOVO: Busca apenas os agendamentos de um usuário específico (Para a tela Meus Agendamentos)
    public Cursor getAgendamentosPorUsuario(int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT * FROM agenda WHERE user_id=? ORDER BY id DESC", new String[]{String.valueOf(userId)});
    }

    public Cursor getAgendamentoPorId(int id) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT * FROM agenda WHERE id=?", new String[]{String.valueOf(id)});
    }

    public boolean deletarAgendamento(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int linhasDeletadas = db.delete("agenda", "id=?", new String[]{String.valueOf(id)});
        return linhasDeletadas > 0;
    }

    // ==============================================================
    // MÉTODOS DA CARTEIRA DE VACINAÇÃO
    // ==============================================================

    private ContentValues valoresVacina(String nome, String dose, String dataAplicacao,
                                        String proximaDose, String local, String observacoes) {
        ContentValues values = new ContentValues();
        values.put("nome", nome);
        values.put("dose", dose);
        values.put("data_aplicacao", dataAplicacao);
        values.put("proxima_dose", proximaDose);
        values.put("local_aplicacao", local);
        values.put("observacoes", observacoes);
        return values;
    }

    public long inserirVacina(int petId, String nome, String dose, String dataAplicacao,
                              String proximaDose, String local, String observacoes) {
        ContentValues values = valoresVacina(nome, dose, dataAplicacao, proximaDose, local, observacoes);
        values.put("pet_id", petId);
        return this.getDatabase().insert("vacinas", null, values);
    }

    public boolean atualizarVacina(int id, String nome, String dose, String dataAplicacao,
                                   String proximaDose, String local, String observacoes) {
        ContentValues values = valoresVacina(nome, dose, dataAplicacao, proximaDose, local, observacoes);
        return this.getDatabase().update("vacinas", values, "id=?", new String[]{String.valueOf(id)}) > 0;
    }

    public boolean deletarVacina(int id) {
        return this.getDatabase().delete("vacinas", "id=?", new String[]{String.valueOf(id)}) > 0;
    }

    /** Vacinas de um pet, da aplicação mais recente para a mais antiga. */
    public Cursor getVacinasDoPet(int petId) {
        return this.getDatabase().rawQuery(
                "SELECT * FROM vacinas WHERE pet_id=? ORDER BY data_aplicacao DESC, id DESC",
                new String[]{String.valueOf(petId)});
    }
}