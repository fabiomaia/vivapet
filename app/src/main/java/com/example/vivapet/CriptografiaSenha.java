package com.example.vivapet;

import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Armazenamento das senhas dos usuários.
 *
 * As senhas são gravadas como hash PBKDF2-HMAC-SHA256, com sal aleatório de 16 bytes e
 * 10.000 iterações. O formato salvo no banco é:
 *   "pbkdf2$<iterações>$<sal em Base64>$<hash em Base64>"
 * Assim, a senha original não fica armazenada e não pode ser exibida pelo aplicativo.
 *
 * Registros gravados nas versões anteriores (texto puro ou cifragem AES-GCM com a chave do
 * Android Keystore, prefixo "enc:v1:") só são lidos para migração: no login, ou na atualização
 * do banco, o valor antigo é convertido para hash.
 *
 * O limite de 4 dígitos numéricos continua sendo uma regra do app. Como o espaço de senhas
 * tem apenas 10.000 combinações, o hash dificulta, mas não impede, uma tentativa offline.
 */
public final class CriptografiaSenha {

    private static final String TAG = "CriptografiaSenha";
    private static final String PREFIXO_HASH = "pbkdf2$";
    private static final int ITERACOES = 10000;
    private static final int TAMANHO_SAL = 16;

    // Formato antigo (versão 6 do banco), usado apenas para migração
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "vivapet_chave_senhas";
    private static final String TRANSFORMACAO = "AES/GCM/NoPadding";
    private static final String PREFIXO_LEGADO = "enc:v1:";
    private static final int TAG_GCM_BITS = 128;

    private static final SecureRandom RANDOM = new SecureRandom();

    private CriptografiaSenha() {}

    /** Regra única de senha do app: apenas números, de 1 a 4 dígitos. */
    public static boolean formatoValido(String senha) {
        return senha != null && senha.matches("\\d{1,4}");
    }

    /** Indica se o valor salvo já está no formato atual (hash com sal). */
    public static boolean estaComHash(String armazenado) {
        return armazenado != null && armazenado.startsWith(PREFIXO_HASH);
    }

    /** Gera o valor que deve ser gravado no banco para a senha informada. */
    public static String gerarHash(String senha) {
        try {
            byte[] sal = new byte[TAMANHO_SAL];
            RANDOM.nextBytes(sal);
            byte[] hash = pbkdf2(senha.getBytes(StandardCharsets.UTF_8), sal, ITERACOES);
            return PREFIXO_HASH + ITERACOES + "$"
                    + Base64.encodeToString(sal, Base64.NO_WRAP) + "$"
                    + Base64.encodeToString(hash, Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao gerar o hash da senha", e);
        }
    }

    /**
     * Confere a senha digitada com o valor salvo no banco. Registros antigos são aceitos
     * apenas para que o usuário consiga entrar e migrar a senha para o formato atual.
     */
    public static boolean verificar(String senhaDigitada, String armazenado) {
        if (senhaDigitada == null || armazenado == null) return false;
        if (estaComHash(armazenado)) return verificarHash(senhaDigitada, armazenado);
        String original = descriptografarLegado(armazenado);
        return original != null && original.equals(senhaDigitada);
    }

    /**
     * Converte um valor antigo para hash, sem precisar da senha digitada. Retorna null se o
     * valor não puder ser lido (por exemplo, se a chave do Keystore não estiver disponível).
     */
    public static String converterLegado(String armazenado) {
        if (armazenado == null) return null;
        if (estaComHash(armazenado)) return armazenado;
        String original = armazenado.startsWith(PREFIXO_LEGADO)
                ? descriptografarLegado(armazenado)
                : armazenado;
        return original == null ? null : gerarHash(original);
    }

    private static boolean verificarHash(String senhaDigitada, String armazenado) {
        try {
            String[] partes = armazenado.split("\\$");
            if (partes.length != 4) return false;
            int iteracoes = Integer.parseInt(partes[1]);
            byte[] sal = Base64.decode(partes[2], Base64.NO_WRAP);
            byte[] esperado = Base64.decode(partes[3], Base64.NO_WRAP);
            byte[] calculado = pbkdf2(senhaDigitada.getBytes(StandardCharsets.UTF_8), sal, iteracoes);
            return MessageDigest.isEqual(esperado, calculado);
        } catch (Exception e) {
            Log.e(TAG, "Falha ao conferir a senha", e);
            return false;
        }
    }

    /** PBKDF2-HMAC-SHA256 com saída de 32 bytes (um bloco), implementado com javax.crypto.Mac. */
    private static byte[] pbkdf2(byte[] senha, byte[] sal, int iteracoes) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(senha, "HmacSHA256"));
        mac.update(sal);
        mac.update(new byte[]{0, 0, 0, 1});
        byte[] u = mac.doFinal();
        byte[] resultado = u.clone();
        for (int i = 1; i < iteracoes; i++) {
            u = mac.doFinal(u);
            for (int j = 0; j < resultado.length; j++) {
                resultado[j] ^= u[j];
            }
        }
        return resultado;
    }

    /** Leitura do formato antigo (AES-GCM com chave do Android Keystore). Usada só na migração. */
    private static String descriptografarLegado(String armazenado) {
        if (!armazenado.startsWith(PREFIXO_LEGADO)) return null;
        try {
            String[] partes = armazenado.substring(PREFIXO_LEGADO.length()).split(":");
            byte[] iv = Base64.decode(partes[0], Base64.NO_WRAP);
            byte[] cifrado = Base64.decode(partes[1], Base64.NO_WRAP);

            Cipher cipher = Cipher.getInstance(TRANSFORMACAO);
            cipher.init(Cipher.DECRYPT_MODE, obterChaveLegada(), new GCMParameterSpec(TAG_GCM_BITS, iv));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.e(TAG, "Falha ao ler a senha do formato antigo", e);
            return null;
        }
    }

    private static synchronized SecretKey obterChaveLegada() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        return ((KeyStore.SecretKeyEntry) ks.getEntry(KEY_ALIAS, null)).getSecretKey();
    }
}
