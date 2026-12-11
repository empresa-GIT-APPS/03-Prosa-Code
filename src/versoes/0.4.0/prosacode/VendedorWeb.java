package prosacode;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

/** A tela usa o HTML local; a sessão e o acesso ao banco ficam no Java. */
public final class VendedorWeb extends StackPane {
    private final TelaLivraria.Vendedor loja;
    private final Runnable sair;
    private final Consumer<ProsaDiscorde.Grupo> comunidade;
    // O WebEngine mantém somente uma referência fraca a objetos expostos ao JavaScript.
    private final Ponte ponte = new Ponte();
    private final Map<Integer, Comunidade.Pessoa> compradores = new HashMap<>();
    private final Set<Integer> livrosDaLoja = new HashSet<>();
    private Comunidade.Pessoa contato;
    private long sala;

    VendedorWeb(TelaLivraria.Vendedor loja, Runnable sair, Consumer<ProsaDiscorde.Grupo> comunidade) {
        this.loja = loja;
        this.sair = sair;
        this.comunidade = comunidade;
        var web = new WebView();
        var engine = web.getEngine();
        var pagina = Objects.requireNonNull(getClass().getResource("vendedor.html"));
        engine.setCreatePopupHandler(ignorado -> null);
        engine.getLoadWorker().stateProperty().addListener((obs, antes, estado) -> {
            if (estado == Worker.State.SUCCEEDED && mesmaPagina(pagina, engine.getLocation())) {
                var janela = (JSObject) engine.executeScript("window");
                janela.setMember("prosa", ponte);
                janela.call("atualizar");
            } else if (estado == Worker.State.FAILED) {
                var voltar = new javafx.scene.control.Button("Voltar");
                voltar.setOnAction(e -> sair.run());
                getChildren().setAll(new javafx.scene.layout.VBox(12, new Label("Não foi possível abrir o painel da loja."), voltar));
            }
        });
        sceneProperty().addListener((obs, antes, atual) -> {
            if (mesmaPagina(pagina, engine.getLocation()) && engine.getLoadWorker().getState() == Worker.State.SUCCEEDED) {
                engine.executeScript(atual == null ? "pausarPainel()" : "retomarPainel()");
            }
        });
        getChildren().add(web);
        engine.load(pagina.toExternalForm());
    }

    private static boolean mesmaPagina(java.net.URL pagina, String endereco) {
        try { return pagina.sameFile(java.net.URI.create(endereco).toURL()); }
        catch (IllegalArgumentException | java.net.MalformedURLException e) { return false; }
    }

    private Comunidade.Pessoa eu() {
        return new Comunidade.Pessoa(true, Integer.parseInt(loja.getId()), loja.getNome());
    }

    /** Só se conecta ao documento empacotado, sem entregar credenciais nem IDs de sessão. */
    public final class Ponte {
        public String painel() {
            try {
                var livros = DatabaseHelper.consultarLivros(loja.getId());
                var vendas = new HashMap<Integer, StringJoiner>();
                var pessoas = new HashMap<Integer, Comunidade.Pessoa>();
                long vendidos = 0;
                BigDecimal receita = BigDecimal.ZERO;
                try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
                    SELECT i.id_livro, b.id_comprador, b.nome, i.quantidade, i.preco_unitario, v.data_venda,
                           v.id_venda, COALESCE(v.valor_total, 0)
                    FROM Venda v JOIN Item_Venda i USING(id_venda)
                    JOIN Comprador b USING(id_comprador) JOIN Livro l USING(id_livro)
                    WHERE v.id_vendedor=? AND l.id_vendedor=v.id_vendedor
                    ORDER BY v.data_venda DESC, v.id_venda DESC, i.id_livro
                    """)) {
                    p.setInt(1, eu().id());
                    try (var r = p.executeQuery()) {
                        var datas = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                        var contabilizadas = new HashSet<Long>();
                        while (r.next()) {
                            int id = r.getInt(2), q = r.getInt(4);
                            String nome = r.getString(3);
                            pessoas.put(id, new Comunidade.Pessoa(false, id, nome));
                            vendidos += q;
                            if (contabilizadas.add(r.getLong(7))) receita = receita.add(r.getBigDecimal(8));
                            var data = r.getTimestamp(6);
                            vendas.computeIfAbsent(r.getInt(1), k -> new StringJoiner(",", "[", "]"))
                                .add("{\"id\":" + id + ",\"n\":" + json(nome) + ",\"q\":" + q
                                     + ",\"total\":" + r.getBigDecimal(5).multiply(BigDecimal.valueOf(q)).toPlainString()
                                     + ",\"d\":" + json(data == null ? "" : datas.format(data.toLocalDateTime())) + "}");
                        }
                    }
                }
                var cards = new StringJoiner(",", "[", "]");
                livrosDaLoja.clear();
                for (var l : livros) {
                    int id = l.getIdLivro();
                    livrosDaLoja.add(id);
                    cards.add("{\"id\":" + id + ",\"t\":" + json(l.getTitulo()) + ",\"a\":" + json(l.getAutor())
                        + ",\"c\":" + json(l.getCategoria()) + ",\"p\":" + l.getPreco() + ",\"n\":" + l.getEstoque()
                        + ",\"b\":" + (vendas.containsKey(id) ? vendas.get(id) : "[]") + "}");
                }
                compradores.clear();
                compradores.putAll(pessoas);
                return "{\"loja\":" + json(loja.getNome()) + ",\"livros\":" + cards + ",\"vendidos\":" + vendidos
                    + ",\"receita\":" + receita.toPlainString() + "}";
            } catch (SQLException e) {
                return "{\"erro\":" + json(falha(e)) + "}";
            }
        }

        public String cadastrar(String titulo, String autor, String categoria, String valor, String estoque) {
            titulo = titulo.strip(); autor = autor.strip(); categoria = categoria.strip();
            if (titulo.isEmpty() || titulo.length() > 60 || autor.isEmpty() || autor.length() > 50 || categoria.length() > 24)
                return "CONFIRA TÍTULO, AUTOR E CATEGORIA";
            try {
                var livro = new TelaLivraria.Livro(titulo, autor, categoria.isEmpty() ? "Outros" : categoria,
                        preco(valor), quantidade(estoque, 0), loja.getId(), loja.getNome());
                return DatabaseHelper.salvarLivro(livro) != null ? "" : "NÃO FOI POSSÍVEL CADASTRAR O LIVRO";
            } catch (NumberFormatException e) { return "CONFIRA PREÇO E ESTOQUE"; }
        }

        public String alterar(String acao, String id, String primeiro, String segundo) {
            try {
                int livro = quantidade(id, 1);
                boolean feito = switch (acao) {
                    case "restock" -> DatabaseHelper.reabastecer(livro, loja.getId(), quantidade(primeiro, 1));
                    case "edit" -> DatabaseHelper.editarOferta(livro, loja.getId(), preco(primeiro), quantidade(segundo, 0));
                    case "remove" -> DatabaseHelper.removerLivro(livro, loja.getId());
                    default -> false;
                };
                return feito ? "" : "OFERTA INDISPONÍVEL OU QUANTIDADE FORA DO LIMITE";
            } catch (NumberFormatException e) {
                return "restock".equals(acao) ? "INFORME UMA QUANTIDADE INTEIRA POSITIVA" : "CONFIRA PREÇO E ESTOQUE";
            } catch (SQLException e) {
                if ("remove".equals(acao) && "23000".equals(e.getSQLState()))
                    return "ESTE LIVRO TEM VENDAS. PARA PARAR DE VENDER, EDITE O ESTOQUE PARA ZERO.";
                return falha(e);
            }
        }

        public String renomear(String nome) {
            nome = nome.strip();
            if (nome.isEmpty() || nome.length() > 20) return "USE UM NOME DE ATÉ 20 CARACTERES";
            if (nome.equals(loja.getNome())) return "";
            try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
                UPDATE Vendedor v LEFT JOIN Vendedor outro ON outro.id_vendedor<>v.id_vendedor
                  AND (LOWER(outro.nome)=LOWER(?) OR LOWER(outro.login)=LOWER(?))
                SET v.nome=? WHERE v.id_vendedor=? AND outro.id_vendedor IS NULL
                """)) {
                p.setString(1, nome); p.setString(2, nome); p.setString(3, nome); p.setInt(4, eu().id());
                if (p.executeUpdate() != 1) return "ESSE NOME JÁ ESTÁ EM USO OU A LOJA NÃO ESTÁ DISPONÍVEL";
                loja.atualizarNome(nome);
                return "";
            } catch (SQLException e) { return falha(e); }
        }

        public String conversar(String id) {
            try {
                var pessoa = compradores.get(quantidade(id, 1));
                if (pessoa == null) return "COMPRADOR NÃO ENCONTRADO";
                long novaSala = Comunidade.criar(eu(), "", pessoa);
                contato = pessoa;
                sala = novaSala;
                return "";
            } catch (NumberFormatException e) { return "COMPRADOR NÃO ENCONTRADO"; }
            catch (SQLException e) { return falha(e); }
        }

        public String historico() {
            if (contato == null) return "[]";
            try {
                var mensagens = new StringJoiner(",", "[", "]");
                for (var m : Comunidade.ler(eu(), sala))
                    mensagens.add("{\"me\":" + m.minha() + ",\"autor\":" + json(m.autor()) + ",\"x\":" + json(m.texto()) + "}");
                return mensagens.toString();
            } catch (SQLException e) { return "null"; }
        }

        public String enviar(String texto) {
            texto = texto.strip();
            if (contato == null || texto.isEmpty() || texto.length() > 300) return "ESCREVA UMA MENSAGEM DE ATÉ 300 CARACTERES";
            try {
                return Comunidade.enviar(eu(), sala, texto) ? "" : "A OUTRA PESSOA PRECISA ACEITAR O CONVITE. CONSULTE A COMUNIDADE.";
            } catch (SQLException e) { return falha(e); }
        }

        public String abrirGrupo(String id) {
            try {
                int livro = quantidade(id, 1);
                if (!livrosDaLoja.contains(livro)) return "LIVRO INDISPONÍVEL";
                var grupo = ProsaDiscorde.doLivro(livro);
                Platform.runLater(() -> comunidade.accept(grupo));
                return "";
            } catch (NumberFormatException e) { return "LIVRO INDISPONÍVEL"; }
            catch (SQLException e) { return falha(e); }
        }

        public void abrirComunidade() { Platform.runLater(() -> comunidade.accept(null)); }
        public void sair() { Platform.runLater(sair); }
    }

    static int quantidade(String texto, int minimo) {
        int valor = Integer.parseInt(texto.strip());
        if (valor < minimo) throw new NumberFormatException();
        return valor;
    }

    static double preco(String texto) {
        String entrada = texto.strip().replace(',', '.');
        if (!entrada.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) throw new NumberFormatException();
        return new BigDecimal(entrada).doubleValue();
    }

    private static String falha(SQLException e) {
        System.err.println("Painel do vendedor: " + e.getMessage());
        return "NÃO FOI POSSÍVEL CONCLUIR. VERIFIQUE A CONEXÃO COM O BANCO.";
    }

    // Os dados cruzam a ponte como JSON, nunca como código JavaScript interpolado.
    static String json(String dado) {
        var s = new StringBuilder("\"");
        for (char c : dado.toCharArray()) switch (c) {
            case '"' -> s.append("\\\"");
            case '\\' -> s.append("\\\\");
            default -> { if (c < 32) s.append(String.format("\\u%04x", (int) c)); else s.append(c); }
        }
        return s.append('"').toString();
    }
}
