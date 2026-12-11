package prosacode;

import java.util.*;

/** Regras em memória desta etapa, sem dependências externas. */
final class Livraria {
    private final Map<Integer, Livro> livros = new LinkedHashMap<>();
    private int proxLivro = 1;

    static final class Livro {
        final int id;
        final String titulo;
        Livro(int id, String titulo) { this.id = id; this.titulo = titulo; }
    }

    private int cadastrar(String titulo) {
        int id = proxLivro++;
        livros.put(id, new Livro(id, titulo));
        return id;
    }

    private Livro livro(String id) {
        var l = livros.get(positivo(id));
        if (l == null) throw new IllegalArgumentException("Livro não encontrado.");
        return l;
    }

    private String listar(java.util.function.Predicate<Livro> filtro) {
        var out = new StringJoiner("\n");
        for (var l : livros.values()) if (filtro.test(l)) out.add(descrever(l));
        return out.length() == 0 ? "Nenhum livro." : out.toString();
    }

    private static String campo(String[] p, int i) {
        if (p.length <= i || p[i].isBlank()) throw new IllegalArgumentException("Confira os campos. Digite ajuda.");
        return p[i].strip();
    }

    private static int positivo(String s) {
        int n = Integer.parseInt(s);
        if (n < 1) throw new IllegalArgumentException("Informe um inteiro maior que zero.");
        return n;
    }

    private static String normal(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC)
                .strip().replaceAll("(?U)\\s+", " ").toLowerCase(Locale.ROOT);
    }
    private final Map<Integer, String> autores = new HashMap<>();
    private String autor(Livro l) { return autores.getOrDefault(l.id, "Autor não informado"); }
    private final Map<Integer, String> categorias = new HashMap<>();
    private String categoria(Livro l) { return categorias.getOrDefault(l.id, "Outros"); }
    private String buscar(String termo) {
        return listar(l -> normal(l.titulo + " " + autor(l) + " " + categoria(l)).contains(normal(termo)));
    }
    private final Set<String> lojas = new LinkedHashSet<>();
    private final Map<Integer, String> ofertas = new HashMap<>();
    private String loja(Livro l) { return ofertas.getOrDefault(l.id, "Sem loja"); }
    private String lojaValida(String nome) {
        if (!lojas.contains(nome)) throw new IllegalArgumentException("Cadastre a loja primeiro.");
        return nome;
    }
    private final Map<Integer, Integer> estoques = new HashMap<>();
    private final Map<Integer, Long> precos = new HashMap<>();
    private int estoque(Livro l) { return estoques.getOrDefault(l.id, 0); }
    private long preco(Livro l) { return precos.getOrDefault(l.id, 0L); }
    private long centavos(String texto) {
        var valor = new java.math.BigDecimal(texto.replace(',', '.'));
        if (valor.signum() < 0 || valor.compareTo(new java.math.BigDecimal("999999.99")) > 0)
            throw new IllegalArgumentException("Preço fora do limite.");
        return valor.movePointRight(2).longValueExact();
    }
    private String moeda(long valor) { return "R$ " + java.math.BigDecimal.valueOf(valor, 2).toPlainString().replace('.', ','); }
    private final Map<String, Map<Integer, Integer>> clientes = new LinkedHashMap<>();
    private Map<Integer, Integer> carrinho(String nome) {
        var c = clientes.get(nome);
        if (c == null) throw new IllegalArgumentException("Cadastre o leitor primeiro.");
        return c;
    }
    private String itens(String nome) {
        var out = new StringJoiner("\n");
        carrinho(nome).forEach((id, q) -> out.add(q + " × " + livros.get(id).titulo));
        return out.length() == 0 ? "Carrinho vazio." : out.toString();
    }
    record Pedido(int id, String leitor, int unid, long total) {}
    private final Map<Integer, Pedido> pedidos = new LinkedHashMap<>();
    private String finalizar(String nome) {
        var c = carrinho(nome);
        if (c.isEmpty()) return "Carrinho vazio.";
        long total = 0;
        int unid = 0;
        for (var e : c.entrySet()) {
            var l = livros.get(e.getKey());
            if (estoque(l) < e.getValue()) return "Estoque insuficiente: " + l.titulo;
            total = Math.addExact(total, Math.multiplyExact(preco(l), e.getValue()));
            unid = Math.addExact(unid, e.getValue());
        }
        if (desconto(nome) > 0) total -= Math.multiplyExact(total, desconto(nome)) / 100;
        c.forEach((id, q) -> estoques.compute(id, (k, n) -> n - q));
        var pedido = new Pedido(pedidos.size() + 1, nome, unid, total);
        pedidos.put(pedido.id(), pedido);
        c.clear();
        return "Pedido simulado #" + pedido.id() + ": " + moeda(pedido.total());
    }
    private final Map<List<String>, List<String>> conversas = new HashMap<>();
    private List<String> chat(Livro l) {
        if (!autores.containsKey(l.id)) throw new IllegalArgumentException("Cadastre o autor antes de abrir o grupo.");
        return conversas.computeIfAbsent(List.of(normal(l.titulo), normal(autor(l))), k -> new ArrayList<>());
    }
    private final Map<String, String> perfis = new HashMap<>();
    private final Map<String, Set<String>> clas = new LinkedHashMap<>();
    private String criarCla(String nome, String leitor) {
        carrinho(leitor);
        if (clas.putIfAbsent(nome, new LinkedHashSet<>(List.of(leitor))) != null)
            throw new IllegalArgumentException("Clã já existe.");
        return "Clã criado.";
    }
    private final Map<String, Integer> contribuicoes = new HashMap<>();
    private final Set<Integer> entregues = new HashSet<>();
    private int desconto(String leitor) {
        carrinho(leitor);
        long unidades = pedidos.values().stream().filter(p -> p.leitor().equals(leitor)).mapToLong(Pedido::unid).sum();
        int msgs = contribuicoes.getOrDefault(leitor, 0);
        return unidades >= 6 && msgs >= 6 ? 15 : unidades >= 3 && msgs >= 3 ? 10 : unidades >= 1 && msgs >= 1 ? 5 : 0;
    }
    private Pedido pedido(String id) {
        var p = pedidos.get(positivo(id));
        if (p == null) throw new IllegalArgumentException("Pedido não encontrado.");
        return p;
    }

    private String descrever(Livro l) { return l.id + " · " + l.titulo + " · " + autor(l) + " · " + categoria(l) + " · " + loja(l) + " · " + moeda(preco(l)) + " · " + estoque(l) + " unid."; }

    static final List<String> COMANDOS = List.of(
            "livro;título",
            "listar",
            "autor;id;nome",
            "categoria;id;nome",
            "buscar;termo",
            "loja;nome",
            "oferta;id;loja",
            "estoque;id;loja;quantidade;preço",
            "leitor;nome",
            "adicionar;leitor;id;quantidade",
            "carrinho;leitor",
            "finalizar;leitor",
            "mensagem;id;leitor;texto",
            "chat;id",
            "perfil;leitor;livros favoritos",
            "ver-perfil;leitor",
            "cla;nome;leitor",
            "nivel;leitor",
            "pedido;id",
            "entregar;id");

    String executar(String linha) {
        String[] p = linha.split(";", -1);
        try {
            return switch (campo(p, 0).toLowerCase(Locale.ROOT)) {
                case "ajuda" -> String.join("\n", COMANDOS) + "\nsair";
                case "livro" -> "Livro #" + cadastrar(campo(p, 1));
                case "listar" -> listar(l -> true);
                case "autor" -> { autores.put(livro(campo(p, 1)).id, campo(p, 2)); yield "Autor salvo."; }
                case "categoria" -> { categorias.put(livro(campo(p, 1)).id, campo(p, 2)); yield "Categoria salva."; }
                case "buscar" -> buscar(campo(p, 1));
                case "loja" -> lojas.add(campo(p, 1)) ? "Loja cadastrada." : "Loja já existe.";
                case "oferta" -> { int id = livro(campo(p, 1)).id; if (ofertas.putIfAbsent(id, lojaValida(campo(p, 2))) != null) yield "O livro já está vinculado a uma loja."; yield "Oferta vinculada."; }
                case "estoque" -> { var l = livro(campo(p, 1)); if (!loja(l).equals(lojaValida(campo(p, 2)))) yield "Oferta de outra loja."; int q = Integer.parseInt(campo(p, 3)); if (q < 0) yield "Estoque não pode ser negativo."; long valor = centavos(campo(p, 4)); estoques.put(l.id, q); precos.put(l.id, valor); yield "Oferta atualizada."; }
                case "leitor" -> clientes.putIfAbsent(campo(p, 1), new LinkedHashMap<>()) == null ? "Leitor cadastrado." : "Leitor já existe.";
                case "adicionar" -> { var c = carrinho(campo(p, 1)); var l = livro(campo(p, 2)); int n = Math.addExact(c.getOrDefault(l.id, 0), positivo(campo(p, 3))); if (n > estoque(l)) yield "Estoque insuficiente."; c.put(l.id, n); yield "Carrinho atualizado."; }
                case "carrinho" -> itens(campo(p, 1));
                case "finalizar" -> finalizar(campo(p, 1));
                case "mensagem" -> { var l = livro(campo(p, 1)); var nome = campo(p, 2); carrinho(nome); chat(l).add(nome + ": " + campo(p, 3)); contribuicoes.merge(nome, 1, Integer::sum); yield "Mensagem enviada."; }
                case "chat" -> { var linhas = chat(livro(campo(p, 1))); yield linhas.isEmpty() ? "Grupo vazio." : String.join("\n", linhas); }
                case "perfil" -> { String leitor = campo(p, 1); carrinho(leitor); perfis.put(leitor, campo(p, 2)); yield "Perfil salvo."; }
                case "ver-perfil" -> perfis.getOrDefault(campo(p, 1), "Sem favoritos.");
                case "cla" -> criarCla(campo(p, 1), campo(p, 2));
                case "nivel" -> { int d = desconto(campo(p, 1)); yield switch (d) { case 15 -> "Guardião"; case 10 -> "Curador"; case 5 -> "Escriba"; default -> "Visitante"; } + " · " + d + "% de desconto"; }
                case "pedido" -> { var ped = pedido(campo(p, 1)); yield "Pedido #" + ped.id() + " · " + moeda(ped.total()) + " · " + (entregues.contains(ped.id()) ? "Entregue" : "Em preparação"); }
                case "entregar" -> { entregues.add(pedido(campo(p, 1)).id()); yield "Entrega simulada confirmada."; }
                default -> "Comando desconhecido. Digite ajuda.";
            };
        } catch (NumberFormatException | ArithmeticException e) {
            return "Confira os valores numéricos.";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }
}
