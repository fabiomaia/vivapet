package com.example.vivapet;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class MainActivity extends Activity {

    Button btentrar;
    DatabaseHelper dbHelper;
    Intent TelaLoginCadastro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btentrar = findViewById(R.id.btentrar);

        try {
            // Inicializa o helper e abre o banco (cria tabelas se necessário)
            dbHelper = new DatabaseHelper(this);
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            // Pode fechar o db se quiser
            //db.close();
        } catch (Exception e) {
            MostraMensagem("Erro ao acessar o banco: " + e.toString());
        }

        btentrar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                TelaLoginCadastro = new Intent(MainActivity.this, LoginCadastroActivity.class);
                startActivity(TelaLoginCadastro);
            }
        });
    }

    public void MostraMensagem(String str) {
        AlertDialog.Builder dialogo = new AlertDialog.Builder(MainActivity.this);
        dialogo.setTitle("AVISO");
        dialogo.setMessage(str);

        dialogo.setNeutralButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                dialogInterface.dismiss();
            }
        });
        dialogo.show();
    }
}
