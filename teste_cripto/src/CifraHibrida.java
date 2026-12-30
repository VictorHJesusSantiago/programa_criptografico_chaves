import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class CifraHibrida {
    private static final int TAMANHO_IV_GCM = 12;
    private static final int TAMANHO_TAG_GCM_BITS = 128;
    private static final int TAMANHO_CHAVE_AES_BYTES = 16;
    private static final int TAMANHO_CHAVE_RSA_BYTES = 256;
    private static final OAEPParameterSpec PARAMETROS_OAEP_SHA256 = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private PublicKey chavePublica;
    private PrivateKey chavePrivada;

    /**
     * Construtor: Gera um par de chaves RSA de 2048 bits.
     */
    public CifraHibrida() throws Exception {
        KeyPairGenerator geradorParChaves = KeyPairGenerator.getInstance("RSA");
        geradorParChaves.initialize(2048);
        KeyPair parChaves = geradorParChaves.generateKeyPair();
        this.chavePublica = parChaves.getPublic();
        this.chavePrivada = parChaves.getPrivate();
    }

    /**
     * Classe interna para armazenar os dados cifrados.
     */
    public static class DadosCifrados {
        private byte[] chaveSessaoCifrada;
        private byte[] iv;
        private byte[] textoCifrado;

        public DadosCifrados(byte[] chaveSessaoCifrada, byte[] iv, byte[] textoCifrado) {
            this.chaveSessaoCifrada = Objects.requireNonNull(chaveSessaoCifrada, "chaveSessaoCifrada").clone();
            this.iv = Objects.requireNonNull(iv, "iv").clone();
            this.textoCifrado = Objects.requireNonNull(textoCifrado, "textoCifrado").clone();
        }

        public byte[] getChaveSessaoCifrada() {
            return chaveSessaoCifrada.clone();
        }

        public byte[] getIv() {
            return iv.clone();
        }

        public byte[] getTextoCifrado() {
            return textoCifrado.clone();
        }
    }

    /**
     * Método que realiza a cifragem do texto.
     */
    public DadosCifrados cifrar(String textoClaro) throws Exception {
        Objects.requireNonNull(textoClaro, "textoClaro");
        KeyGenerator geradorChave = KeyGenerator.getInstance("AES");
        geradorChave.init(TAMANHO_CHAVE_AES_BYTES * 8);
        SecretKey chaveAES = geradorChave.generateKey();

        Cipher cifraAES = Cipher.getInstance("AES/GCM/NoPadding");
        byte[] iv = new byte[TAMANHO_IV_GCM];
        SecureRandom random = new SecureRandom();
        random.nextBytes(iv);
        GCMParameterSpec parametroGCM = new GCMParameterSpec(TAMANHO_TAG_GCM_BITS, iv);
        cifraAES.init(Cipher.ENCRYPT_MODE, chaveAES, parametroGCM);
        byte[] textoCifrado = cifraAES.doFinal(textoClaro.getBytes(StandardCharsets.UTF_8));

        Cipher cifraRSA = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cifraRSA.init(Cipher.ENCRYPT_MODE, chavePublica, PARAMETROS_OAEP_SHA256);
        byte[] chaveSessaoCifrada = cifraRSA.doFinal(chaveAES.getEncoded());

        return new DadosCifrados(chaveSessaoCifrada, iv, textoCifrado);
    }

    /**
     * Método que realiza a decifragem dos dados.
     */
    public String decifrar(DadosCifrados dados) throws Exception {
        Objects.requireNonNull(dados, "dados");
        byte[] chaveSessaoCifrada = dados.getChaveSessaoCifrada();
        byte[] iv = dados.getIv();
        byte[] textoCifrado = dados.getTextoCifrado();
        if (chaveSessaoCifrada.length != TAMANHO_CHAVE_RSA_BYTES) {
            throw new IllegalArgumentException("A chave de sessão cifrada deve ter 256 bytes (RSA-2048).");
        }
        if (iv.length != TAMANHO_IV_GCM) {
            throw new IllegalArgumentException("O IV do AES-GCM deve ter exatamente 12 bytes.");
        }
        if (textoCifrado.length < TAMANHO_TAG_GCM_BITS / 8) {
            throw new IllegalArgumentException("O texto cifrado não contém a tag completa do AES-GCM.");
        }

        Cipher cifraRSA = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cifraRSA.init(Cipher.DECRYPT_MODE, chavePrivada, PARAMETROS_OAEP_SHA256);
        byte[] chaveAESBytes = cifraRSA.doFinal(chaveSessaoCifrada);
        if (chaveAESBytes.length != TAMANHO_CHAVE_AES_BYTES) {
            throw new IllegalArgumentException("A chave de sessão decifrada não tem 128 bits.");
        }
        SecretKey chaveAES = new SecretKeySpec(chaveAESBytes, "AES");

        Cipher cifraAES = Cipher.getInstance("AES/GCM/NoPadding");
        GCMParameterSpec parametroGCM = new GCMParameterSpec(TAMANHO_TAG_GCM_BITS, iv);
        cifraAES.init(Cipher.DECRYPT_MODE, chaveAES, parametroGCM);
        byte[] textoClaroBytes = cifraAES.doFinal(textoCifrado);

        return new String(textoClaroBytes, StandardCharsets.UTF_8);
    }

    /**
     * Método auxiliar para converter um array de bytes em uma String hexadecimal.
     */
    public static String bytesParaHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    /**
     * Método auxiliar para converter uma String hexadecimal em um array de bytes.
     */
    public static byte[] hexParaBytes(String hex) {
        Objects.requireNonNull(hex, "hex");
        int tamanho = hex.length();
        if ((tamanho & 1) != 0) {
            throw new IllegalArgumentException("A entrada hexadecimal deve ter comprimento par.");
        }
        byte[] dados = new byte[tamanho / 2];
        for (int i = 0; i < tamanho; i += 2) {
            int alto = digitoHexAscii(hex.charAt(i));
            int baixo = digitoHexAscii(hex.charAt(i + 1));
            if (alto < 0 || baixo < 0) {
                throw new IllegalArgumentException("A entrada contém caractere que não é hexadecimal ASCII.");
            }
            dados[i / 2] = (byte) ((alto << 4) | baixo);
        }
        return dados;
    }

    private static int digitoHexAscii(char caractere) {
        if (caractere >= '0' && caractere <= '9') {
            return caractere - '0';
        }
        if (caractere >= 'A' && caractere <= 'F') {
            return caractere - 'A' + 10;
        }
        if (caractere >= 'a' && caractere <= 'f') {
            return caractere - 'a' + 10;
        }
        return -1;
    }
}
