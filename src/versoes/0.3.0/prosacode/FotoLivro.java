package prosacode;

import java.io.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

final class FotoLivro {
    static byte[] preparar(File arquivo) throws IOException {
        if (arquivo.length() > 2_000_000) throw new IOException("Foto muito grande");
        byte[] dados;
        try (var fonte = new FileInputStream(arquivo)) { dados = fonte.readNBytes(2_000_001); }
        if (dados.length > 2_000_000) throw new IOException("Foto muito grande");
        try (var entrada = new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(dados))) {
            var formatos = ImageIO.getImageReaders(entrada);
            if (!formatos.hasNext()) throw new IOException("Formato inválido");
            var leitor = formatos.next();
            try {
                String formato = leitor.getFormatName();
                if (!formato.equalsIgnoreCase("jpeg") && !formato.equalsIgnoreCase("png")) throw new IOException("Formato inválido");
                leitor.setInput(entrada, true, true);
                int largura = leitor.getWidth(0), altura = leitor.getHeight(0);
                if (largura > 6000 || altura > 6000 || (long) largura * altura > 20_000_000) throw new IOException("Dimensões inválidas");
                var parametros = leitor.getDefaultReadParam();
                int salto = Math.max(1, Math.ceilDiv(Math.max(largura, altura), 1000));
                parametros.setSourceSubsampling(salto, salto, 0, 0);
                var foto = leitor.read(0, parametros);
                var limpa = new BufferedImage(foto.getWidth(), foto.getHeight(), BufferedImage.TYPE_INT_RGB);
                var pincel = limpa.createGraphics();
                try { pincel.drawImage(foto, 0, 0, java.awt.Color.WHITE, null); }
                finally { pincel.dispose(); }
                var saida = new ByteArrayOutputStream();
                ImageIO.write(limpa, "jpeg", saida); // Reencoda a imagem sem metadados de origem.
                return saida.toByteArray();
            } finally { leitor.dispose(); }
        }
    }
}
