package com.example.vivapet;

import android.app.DatePickerDialog;
import android.content.Context;
import android.widget.EditText;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Utilitários para a data de nascimento do pet.
 * No banco a data é salva como "yyyy-MM-dd" (ordenável e compatível com as funções de data do SQLite);
 * na tela é exibida como "dd/MM/yyyy".
 */
public final class DataNascimentoPet {

    public static final int IDADE_MAXIMA_ANOS = 30;

    private static final String FORMATO_BANCO = "yyyy-MM-dd";
    private static final String FORMATO_TELA = "dd/MM/yyyy";

    private DataNascimentoPet() {}

    private static SimpleDateFormat formato(String padrao) {
        SimpleDateFormat sdf = new SimpleDateFormat(padrao, Locale.getDefault());
        sdf.setLenient(false);
        return sdf;
    }

    /** Converte "dd/MM/yyyy" (tela) para "yyyy-MM-dd" (banco). Retorna null se inválida. */
    public static String telaParaBanco(String dataTela) {
        Date d = parse(dataTela, FORMATO_TELA);
        return d == null ? null : formato(FORMATO_BANCO).format(d);
    }

    /** Converte "yyyy-MM-dd" (banco) para "dd/MM/yyyy" (tela). Retorna "" se inválida. */
    public static String bancoParaTela(String dataBanco) {
        Date d = parse(dataBanco, FORMATO_BANCO);
        return d == null ? "" : formato(FORMATO_TELA).format(d);
    }

    private static Date parse(String valor, String padrao) {
        if (valor == null || valor.trim().isEmpty()) return null;
        try {
            return formato(padrao).parse(valor.trim());
        } catch (ParseException e) {
            return null;
        }
    }

    private static Calendar paraCalendar(String dataBanco) {
        Date d = parse(dataBanco, FORMATO_BANCO);
        if (d == null) return null;
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return c;
    }

    /**
     * Valida a data informada na tela. Retorna null se estiver tudo certo,
     * ou a mensagem de erro a ser exibida.
     */
    public static String validar(String dataTela) {
        String dataBanco = telaParaBanco(dataTela);
        if (dataBanco == null) return "Data de nascimento inválida.";

        Calendar nascimento = paraCalendar(dataBanco);
        Calendar hoje = Calendar.getInstance();
        if (nascimento.after(hoje)) return "A data de nascimento não pode ser no futuro.";

        Calendar limite = Calendar.getInstance();
        limite.add(Calendar.YEAR, -IDADE_MAXIMA_ANOS);
        limite.set(Calendar.HOUR_OF_DAY, 0);
        limite.set(Calendar.MINUTE, 0);
        limite.set(Calendar.SECOND, 0);
        limite.set(Calendar.MILLISECOND, 0);
        if (nascimento.before(limite)) {
            return "A data de nascimento deve ser de no máximo " + IDADE_MAXIMA_ANOS + " anos atrás.";
        }
        return null;
    }

    /**
     * Calcula a idade a partir da data salva no banco ("yyyy-MM-dd") e devolve um texto amigável:
     * "3 anos e 2 meses", "1 ano", "5 meses", "12 dias", "Nasceu hoje".
     */
    public static String calcularIdade(String dataBanco) {
        Calendar nascimento = paraCalendar(dataBanco);
        if (nascimento == null) return "Não informada";

        Calendar hoje = Calendar.getInstance();

        int anos = hoje.get(Calendar.YEAR) - nascimento.get(Calendar.YEAR);
        int meses = hoje.get(Calendar.MONTH) - nascimento.get(Calendar.MONTH);
        int dias = hoje.get(Calendar.DAY_OF_MONTH) - nascimento.get(Calendar.DAY_OF_MONTH);

        if (dias < 0) {
            meses--;
            // Dias do mês anterior ao atual, para completar a contagem
            Calendar mesAnterior = (Calendar) hoje.clone();
            mesAnterior.add(Calendar.MONTH, -1);
            dias += mesAnterior.getActualMaximum(Calendar.DAY_OF_MONTH);
        }
        if (meses < 0) {
            anos--;
            meses += 12;
        }
        if (anos < 0) return "Não informada"; // data no futuro

        if (anos > 0) {
            String texto = anos + (anos == 1 ? " ano" : " anos");
            if (meses > 0) texto += " e " + meses + (meses == 1 ? " mês" : " meses");
            return texto;
        }
        if (meses > 0) return meses + (meses == 1 ? " mês" : " meses");
        if (dias > 0) return dias + (dias == 1 ? " dia" : " dias");
        return "Nasceu hoje";
    }

    /**
     * Transforma o EditText em um seletor de data: ao tocar, abre um calendário
     * (sem permitir datas futuras nem anteriores ao limite de idade) e preenche "dd/MM/yyyy".
     */
    public static void configurarCampo(Context context, EditText campo) {
        campo.setFocusable(false);
        campo.setClickable(true);
        campo.setCursorVisible(false);
        campo.setOnClickListener(v -> abrirCalendario(context, campo));
    }

    private static void abrirCalendario(Context context, EditText campo) {
        Calendar minimo = Calendar.getInstance();
        minimo.add(Calendar.YEAR, -IDADE_MAXIMA_ANOS);
        abrirCalendario(context, campo, minimo.getTimeInMillis(), System.currentTimeMillis(), "Data de nascimento");
    }

    // ------------------------------------------------------------------
    // Utilitários de data reaproveitados pela carteira de vacinação
    // ------------------------------------------------------------------

    /**
     * Abre um calendário limitado entre minMillis e maxMillis e preenche o campo com "dd/MM/yyyy".
     * Se o campo já tiver uma data válida, o calendário abre nela.
     */
    public static void abrirCalendario(Context context, EditText campo, long minMillis, long maxMillis, String titulo) {
        Calendar inicial = Calendar.getInstance();
        Calendar jaPreenchida = paraCalendar(telaParaBanco(campo.getText().toString()));
        if (jaPreenchida != null) inicial = jaPreenchida;
        if (inicial.getTimeInMillis() > maxMillis) inicial.setTimeInMillis(maxMillis);
        if (inicial.getTimeInMillis() < minMillis) inicial.setTimeInMillis(minMillis);

        DatePickerDialog dialog = new DatePickerDialog(context,
                (view, ano, mes, dia) -> campo.setText(
                        String.format(Locale.getDefault(), "%02d/%02d/%04d", dia, mes + 1, ano)),
                inicial.get(Calendar.YEAR),
                inicial.get(Calendar.MONTH),
                inicial.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMinDate(minMillis);
        dialog.getDatePicker().setMaxDate(maxMillis);
        dialog.setTitle(titulo);
        dialog.show();
    }

    /** Data "yyyy-MM-dd" em milissegundos (início do dia), ou -1 se inválida. */
    public static long bancoParaMillis(String dataBanco) {
        Calendar c = paraCalendar(dataBanco);
        return c == null ? -1 : c.getTimeInMillis();
    }

    /** Data de hoje no formato do banco ("yyyy-MM-dd"). */
    public static String hojeBanco() {
        return formato(FORMATO_BANCO).format(new Date());
    }

    /** Data de hoje somada a N dias, no formato do banco. */
    public static String hojeMaisDiasBanco(int dias) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, dias);
        return formato(FORMATO_BANCO).format(c.getTime());
    }
}
