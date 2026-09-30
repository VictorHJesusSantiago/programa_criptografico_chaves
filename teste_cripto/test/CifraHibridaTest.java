public final class CifraHibridaTest {
    private CifraHibridaTest() {
    }

    public static void main(String[] args) throws Exception {
        CifraHibrida cifra = new CifraHibrida();
        String original = "Mensagem UTF-8: ação, café e 🚀";
        CifraHibrida.DadosCifrados dados = cifra.cifrar(original);

        if (!original.equals(cifra.decifrar(dados))) {
            throw new AssertionError("A rodada de cifragem/decifragem não preservou o texto");
        }
        if (dados.getIv().length != 12 || dados.getChaveSessaoCifrada().length != 256) {
            throw new AssertionError("Parâmetros criptográficos inesperados");
        }
        byte[] bytes = new byte[] {0x00, 0x01, (byte) 0xFE, (byte) 0xFF};
        String hex = CifraHibrida.bytesParaHex(bytes);
        if (!"0001FEFF".equals(hex) || bytes[2] != CifraHibrida.hexParaBytes(hex)[2]) {
            throw new AssertionError("Codec hexadecimal inconsistente");
        }
        System.out.println("CifraHibrida tests passed");
    }
}
