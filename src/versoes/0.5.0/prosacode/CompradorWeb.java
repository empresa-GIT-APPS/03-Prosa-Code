package prosacode;

import java.sql.SQLException;
import java.util.*;
import java.util.function.Consumer;
import javafx.application.Platform;
import static prosacode.VendedorWeb.json;

/** Sessão do comprador usada pelo HTML. Não expõe credenciais ao documento. */
public final class CompradorWeb {
    private final Comunidade.Pessoa eu;
    private final Runnable editarPerfil, sair;
    private final Consumer<ProsaDiscorde.Grupo> comunidade;
    private final Map<String, Comunidade.Pessoa> pessoas = new HashMap<>();
    private final Map<String, Comunidade.Sala> clas = new HashMap<>();
    private final Map<String, ProsaDiscorde.Grupo> grupos = new HashMap<>();
    private long privada;

    CompradorWeb(TelaLivraria.Comprador comprador, Runnable editarPerfil,
                 Consumer<ProsaDiscorde.Grupo> comunidade, Runnable sair) {
        this.eu = new Comunidade.Pessoa(false, comprador.getId(), comprador.getNome());
        this.editarPerfil = editarPerfil; this.comunidade = comunidade; this.sair = sair;
    }

    public String catalogo() {
        try {
            var livros = new StringJoiner(",", "[", "]");
            for (var l : DatabaseHelper.consultarLivros(null)) {
                livros.add("{\"id\":" + l.getIdLivro() + ",\"t\":" + json(l.getTitulo()) + ",\"a\":" + json(l.getAutor())
                    + ",\"s\":" + json(l.getVendedorNome()) + ",\"c\":" + json(l.getCategoria())
                    + ",\"p\":" + l.getPreco() + ",\"n\":" + l.getEstoque() + "}");
            }
            var curtidas = new StringJoiner(",", "[", "]");
            for (int id : PerfilLoja.itens(eu.id(), PerfilLoja.Lista.CURTIDAS)) curtidas.add(Integer.toString(id));
            var foto = PerfilLoja.carregar(eu.id(), false).foto();
            return "{\"nome\":" + json(eu.nome()) + ",\"livros\":" + livros + ",\"curtidas\":" + curtidas
                + ",\"foto\":" + json(foto == null ? "" : "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(foto)) + "}";
        } catch (SQLException e) { return erro(e); }
    }

    public boolean curtir(int livro, boolean salvo) {
        try { PerfilLoja.definir(eu.id(), livro, PerfilLoja.Lista.CURTIDAS, salvo); return true; }
        catch (SQLException e) { erro(e); return false; }
    }

    public void perfil() { Platform.runLater(editarPerfil); }
    public void sair() { Platform.runLater(sair); }

    public String espacos() {
        try {
            var g = ProsaDiscorde.grupos();
            var c = Comunidade.salas(eu);
            var p = Comunidade.pessoas(eu, "");
            grupos.clear(); clas.clear(); pessoas.clear();
            var salas = new StringJoiner(",", "[", "]");
            for (var item : g) {
                String id = "g" + item.id(); grupos.put(id, item);
                salas.add(linha(id, "g", item.titulo() + " — " + item.autores()));
            }
            for (var item : c) if (item.cla() && !item.convite()) {
                String id = "c" + item.id(); clas.put(id, item);
                salas.add(linha(id, "c", item.titulo()));
            }
            var contatos = new StringJoiner(",", "[", "]");
            for (var item : p) {
                pessoas.put(item.chave(), item);
                contatos.add(linha(item.chave(), "p", item.toString()));
            }
            return "{\"salas\":" + salas + ",\"pessoas\":" + contatos + "}";
        } catch (SQLException e) { return erro(e); }
    }

    private static String linha(String id, String tipo, String nome) {
        return "{\"id\":" + json(id) + ",\"t\":" + json(tipo) + ",\"n\":" + json(nome) + "}";
    }

    public boolean conversar(String id) {
        privada = 0;
        var contato = pessoas.get(id);
        if (contato == null) return false;
        try { privada = Comunidade.criar(eu, "", contato); return true; }
        catch (SQLException e) { erro(e); return false; }
    }

    public String ler(String id) {
        try {
            var retorno = new StringJoiner(",", "[", "]");
            var grupo = grupos.get(id);
            if (grupo != null) {
                for (var m : ProsaDiscorde.ler(grupo.id())) retorno.add(recado(m.nome(), m.texto(), false, m.vendedorDaObra(), m.foto() != 0));
            } else {
                long sala = salaSocial(id);
                if (sala == 0) return "[]";
                for (var m : Comunidade.ler(eu, sala)) retorno.add(recado(m.autor(), m.texto(), m.minha(), false, false));
            }
            return retorno.toString();
        } catch (SQLException e) { return erro(e); }
    }

    private long salaSocial(String id) {
        if ("privada".equals(id)) return privada;
        var cla = clas.get(id);
        return cla == null ? 0 : cla.id();
    }

    private static String recado(String autor, String texto, boolean minha, boolean vendedor, boolean foto) {
        return "{\"autor\":" + json(autor) + ",\"x\":" + json(texto) + ",\"me\":" + minha
                + ",\"vendedor\":" + vendedor + ",\"foto\":" + foto + "}";
    }

    public String enviar(String id, String texto) {
        texto = texto.strip();
        if (texto.isBlank() || texto.length() > 300) return "Use uma mensagem de até 300 caracteres.";
        try {
            var grupo = grupos.get(id);
            if (grupo != null) { ProsaDiscorde.enviar(grupo.id(), eu.id(), false, texto, null); return ""; }
            long sala = salaSocial(id);
            return sala != 0 && Comunidade.enviar(eu, sala, texto) ? "" : "A conversa precisa ser aceita. Veja os convites na Comunidade.";
        } catch (SQLException e) { erro(e); return "Não foi possível enviar a mensagem."; }
    }

    public String criarCla(String nome, String convidados) {
        nome = nome.strip();
        if (nome.isEmpty() || nome.length() > 22) return "Use um nome de até 22 caracteres.";
        var contatos = new ArrayList<Comunidade.Pessoa>();
        if (!convidados.isEmpty()) for (String id : convidados.split(",")) {
            var contato = pessoas.get(id);
            if (contato == null) return "Uma das pessoas não está disponível.";
            contatos.add(contato);
        }
        try {
            long id = Comunidade.criar(eu, nome, null);
            for (var contato : contatos) Comunidade.convidar(eu, id, contato);
            return "g:" + id;
        } catch (SQLException e) { erro(e); return "Não foi possível concluir. Confira seus clãs e convites."; }
    }

    public void abrirComunidade(String id) {
        var grupo = grupos.get(id);
        Platform.runLater(() -> comunidade.accept(grupo));
    }

    private static String erro(SQLException e) {
        System.err.println("Painel do comprador: " + e.getMessage());
        return "{\"erro\":\"Não foi possível consultar o banco de dados.\"}";
    }
}
