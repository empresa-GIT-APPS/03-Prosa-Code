package prosacode;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.sun.net.httpserver.HttpServer;
import javafx.scene.image.WritableImage;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Collections;
import java.util.UUID;
import java.util.function.LongConsumer;

/** Checkout de demonstração: não usa Pix, cartões ou dados bancários. */
final class PagamentoSimulado implements AutoCloseable {
    private final HttpServer servidor;
    private final TelaLivraria.Livro livro;
    private final int comprador;
    private final JornadaLeitor.Cotacao cotacao;
    private final LongConsumer confirmado;
    private final String caminho = "/simulacao/" + UUID.randomUUID();
    private final InetAddress endereco;
    private final long expira = System.nanoTime() + java.util.concurrent.TimeUnit.MINUTES.toNanos(5);
    private long venda;

    PagamentoSimulado(TelaLivraria.Livro livro, int comprador, JornadaLeitor.Cotacao cotacao, LongConsumer confirmado) throws IOException {
        this.livro = livro;
        this.comprador = comprador;
        this.cotacao = cotacao;
        this.confirmado = confirmado;
        endereco = enderecoLocal();
        servidor = HttpServer.create(new InetSocketAddress(endereco, 0), 8);
        servidor.createContext(caminho, this::responder);
        servidor.start();
    }

    private static InetAddress enderecoLocal() throws SocketException {
        InetAddress alternativa = null;
        for (var rede : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!rede.isUp() || rede.isLoopback() || rede.isVirtual()) continue;
            for (var ip : Collections.list(rede.getInetAddresses())) {
                if (!(ip instanceof Inet4Address) || !ip.isSiteLocalAddress()) continue;
                if (rede.getName().startsWith("wl") || rede.getName().startsWith("en") || rede.getName().startsWith("eth")) return ip;
                if (alternativa == null) alternativa = ip;
            }
        }
        return alternativa != null ? alternativa : InetAddress.getLoopbackAddress();
    }

    String url() { return "http://" + endereco.getHostAddress() + ":" + servidor.getAddress().getPort() + caminho; }
    boolean aceitaCelular() { return !endereco.isLoopbackAddress(); }

    WritableImage qr() throws com.google.zxing.WriterException {
        var bits = new QRCodeWriter().encode(url(), BarcodeFormat.QR_CODE, 224, 224);
        var imagem = new WritableImage(bits.getWidth(), bits.getHeight());
        for (int y = 0; y < bits.getHeight(); y++) for (int x = 0; x < bits.getWidth(); x++) {
            imagem.getPixelWriter().setArgb(x, y, bits.get(x, y) ? 0xff000000 : 0xffffffff);
        }
        return imagem;
    }

    private void responder(com.sun.net.httpserver.HttpExchange e) throws IOException {
        if (!e.getRequestURI().getPath().equals(caminho)) { e.sendResponseHeaders(404, -1); e.close(); return; }
        int status = 200;
        String titulo = "Confirmar compra simulada";
        String acao = "<form method='post'><button>Confirmar simulação</button></form>";
        if (venda == 0 && System.nanoTime() - expira >= 0) {
            status = 410; titulo = "QR expirado"; acao = "<p>Abra um novo checkout no Prosa Code.</p>";
        } else if ("POST".equals(e.getRequestMethod())) {
            try {
                boolean nova = venda == 0;
                if (nova) venda = DatabaseHelper.registrarVenda(comprador, livro, cotacao);
                if (nova) confirmado.accept(venda);
            } catch (SQLException erro) {
                status = 409; titulo = "Compra não concluída";
                acao = "<p>" + ("45000".equals(erro.getSQLState()) ? "A oferta mudou ou acabou. Volte ao catálogo." : "O banco não confirmou a compra. Volte ao aplicativo e tente novamente.") + "</p>";
            }
        } else if (!"GET".equals(e.getRequestMethod())) { e.sendResponseHeaders(405, -1); e.close(); return; }
        if (venda != 0) { titulo = "Obrigado pela compra!"; acao = "<p>Pedido simulado nº " + venda + " · 1 unidade.</p>"; }
        String html = """
            <!doctype html><html lang='pt-BR'><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>
            <title>Prosa Code · Simulação</title><style>body{font:1rem system-ui;max-width:34rem;margin:2rem auto;padding:0 1rem;overflow-wrap:anywhere}button{font:inherit;padding:.7rem 1rem}</style>
            <h1>%s</h1><p><strong>Simulação — nenhum valor será cobrado.</strong></p>
            <dl><dt>Livro</dt><dd>%s</dd><dt>Autor</dt><dd>%s</dd><dt>Loja</dt><dd>%s</dd><dt>Pagamento</dt><dd>%s</dd><dt>Desconto</dt><dd>%d%%</dd><dt>Total</dt><dd>%s</dd></dl>%s></html>
            """.formatted(titulo, texto(livro.getTitulo()), texto(livro.getAutor()), texto(livro.getVendedorNome()), cotacao.destino().metodo(), cotacao.desconto(), valor(cotacao.total()), acao);
        byte[] corpo = html.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        e.getResponseHeaders().set("Cache-Control", "no-store");
        e.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'");
        try (e) { e.sendResponseHeaders(status, corpo.length); e.getResponseBody().write(corpo); }
    }

    static String valor(java.math.BigDecimal total) { return String.format(java.util.Locale.forLanguageTag("pt-BR"), "R$ %.2f", total); }
    private static String texto(String s) {
        return s == null ? "—" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
    @Override public void close() { servidor.stop(0); }
}
