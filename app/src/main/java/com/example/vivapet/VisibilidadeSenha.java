package com.example.vivapet;

import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.widget.EditText;
import android.widget.ImageButton;

/** Botão "olho" para mostrar/ocultar senhas. */
public final class VisibilidadeSenha {

    public static final String MASCARA = "••••";

    private VisibilidadeSenha() {}

    /** Liga um botão olho a um campo de senha editável (começa oculto). */
    public static void configurar(EditText campo, ImageButton botao) {
        aplicar(campo, botao, false);
        botao.setOnClickListener(v -> {
            boolean visivel = campo.getTransformationMethod() instanceof HideReturnsTransformationMethod;
            aplicar(campo, botao, !visivel);
        });
    }

    private static void aplicar(EditText campo, ImageButton botao, boolean visivel) {
        campo.setTransformationMethod(visivel
                ? HideReturnsTransformationMethod.getInstance()
                : PasswordTransformationMethod.getInstance());
        campo.setSelection(campo.getText().length());
        atualizarIcone(botao, visivel);
    }

    public static void atualizarIcone(ImageButton botao, boolean visivel) {
        botao.setImageResource(visivel ? R.drawable.ic_visibility_off : R.drawable.ic_visibility);
        botao.setContentDescription(visivel ? "Ocultar senha" : "Mostrar senha");
    }
}
