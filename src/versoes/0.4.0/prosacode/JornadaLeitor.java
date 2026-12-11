package prosacode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

final class JornadaLeitor {
    enum Nivel {
        VISITANTE("Visitante", 0, 0, 0), ESCRIBA("Escriba", 1, 1, 5),
        CURADOR("Curador", 3, 3, 10), GUARDIAO("Guardião", 6, 6, 15);
        final String nome;
        final int compras, contribuicoes, desconto;
        Nivel(String nome, int compras, int contribuicoes, int desconto) {
            this.nome = nome; this.compras = compras; this.contribuicoes = contribuicoes; this.desconto = desconto;
        }
    }
    record Progresso(Nivel nivel, int compras, int contribuicoes) {
        String resumo() {
            String base = "Nível " + (nivel.ordinal() + 1) + " · " + nivel.nome + " · " + nivel.desconto
                    + "% de desconto\n" + compras + " compra(s) · " + contribuicoes + " contribuição(ões) válida(s)";
            if (nivel == Nivel.GUARDIAO) return base;
            Nivel proximo = Nivel.values()[nivel.ordinal() + 1];
            return base + "\nPara chegar a " + proximo.nome + ": " + proximo.compras + " compra(s) e " + proximo.contribuicoes + " contribuição(ões).";
        }
    }
    enum Metodo {
        PIX("Pix de teste"), CARTAO("Cartão de teste");
        final String nome;
        Metodo(String nome) { this.nome = nome; }
        @Override public String toString() { return nome; }
    }
    record Preferencia(Metodo metodo, String cep) {}
    record Cotacao(BigDecimal subtotal, int desconto, Preferencia destino) {
        BigDecimal total() { return subtotal.multiply(BigDecimal.valueOf(100 - desconto, 2)).setScale(2, RoundingMode.HALF_UP); }
    }
    record Pedido(int id, String livro, BigDecimal total, String cep, Metodo metodo, int etapa, long grupo) {
        String status() { return new String[]{"Pagamento confirmado", "Em transporte", "Entregue"}[etapa]; }
        @Override public String toString() { return "#" + id + " · " + livro + " · " + status(); }
    }

    static void inicializar(Connection c) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaPreferencia (
                  comprador INT PRIMARY KEY, metodo VARCHAR(10) NOT NULL, cep CHAR(8) NOT NULL,
                  FOREIGN KEY (comprador) REFERENCES Comprador(id_comprador))
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaEntrega (
                  venda INT PRIMARY KEY, etapa TINYINT NOT NULL DEFAULT 0, cep CHAR(8) NOT NULL,
                  metodo VARCHAR(10) NOT NULL, desconto TINYINT NOT NULL,
                  CHECK (etapa BETWEEN 0 AND 2), FOREIGN KEY(venda) REFERENCES Venda(id_venda) ON DELETE CASCADE)
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaFoto (
                  mensagem BIGINT PRIMARY KEY, imagem MEDIUMBLOB NOT NULL,
                  FOREIGN KEY(mensagem) REFERENCES ProsaMensagem(id) ON DELETE CASCADE)
                """);
        }
    }

    static Nivel nivel(int compras, int contribuicoes) {
        Nivel resultado = Nivel.VISITANTE;
        for (Nivel n : Nivel.values()) if (compras >= n.compras && contribuicoes >= n.contribuicoes) resultado = n;
        return resultado;
    }

    static Progresso progresso(int comprador) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT (SELECT COUNT(*) FROM Venda WHERE id_comprador=?),
                   (SELECT COUNT(DISTINCT grupo, DATE(criado_em)) FROM ProsaMensagem
                    WHERE comprador=? AND CHAR_LENGTH(TRIM(texto)) >= 20)
            """)) {
            p.setInt(1, comprador); p.setInt(2, comprador);
            try (var r = p.executeQuery()) {
                r.next(); int compras = r.getInt(1), contribuicoes = r.getInt(2);
                return new Progresso(nivel(compras, contribuicoes), compras, contribuicoes);
            }
        }
    }

    static Preferencia preferencia(int comprador) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("SELECT metodo,cep FROM ProsaPreferencia WHERE comprador=?")) {
            p.setInt(1, comprador);
            try (var r = p.executeQuery()) { return r.next() ? new Preferencia(Metodo.valueOf(r.getString(1)), r.getString(2)) : null; }
        }
    }

    static void salvarPreferencia(int comprador, Preferencia pref) throws SQLException {
        if (!pref.cep().matches("[0-9]{8}")) throw new IllegalArgumentException("CEP inválido");
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            INSERT INTO ProsaPreferencia(comprador,metodo,cep) VALUES (?,?,?) ON DUPLICATE KEY UPDATE metodo=?,cep=?
            """)) {
            p.setInt(1, comprador); p.setString(2, pref.metodo().name()); p.setString(3, pref.cep());
            p.setString(4, pref.metodo().name()); p.setString(5, pref.cep()); p.executeUpdate();
        }
    }

    static void criarEntrega(Connection c, long venda, Cotacao cotacao) throws SQLException {
        try (var p = c.prepareStatement("INSERT INTO ProsaEntrega(venda,cep,metodo,desconto) VALUES (?,?,?,?)")) {
            p.setLong(1, venda); p.setString(2, cotacao.destino().cep());
            p.setString(3, cotacao.destino().metodo().name()); p.setInt(4, cotacao.desconto()); p.executeUpdate();
        }
    }

    static List<Pedido> pedidos(int comprador) throws SQLException {
        var pedidos = new ArrayList<Pedido>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT v.id_venda,l.nome_livro,v.valor_total,e.cep,e.metodo,e.etapa,pl.grupo
            FROM ProsaEntrega e JOIN Venda v ON v.id_venda=e.venda
            JOIN Item_Venda i ON i.id_venda=v.id_venda JOIN Livro l ON l.id_livro=i.id_livro
            LEFT JOIN ProsaLivro pl ON pl.id_livro=i.id_livro
            WHERE v.id_comprador=? ORDER BY v.id_venda DESC
            """)) {
            p.setInt(1, comprador);
            try (var r = p.executeQuery()) {
                while (r.next()) pedidos.add(new Pedido(r.getInt(1), r.getString(2), r.getBigDecimal(3),
                        r.getString(4), Metodo.valueOf(r.getString(5)), r.getInt(6), r.getLong(7)));
            }
        }
        return pedidos;
    }

    static void avancar(int comprador, Pedido pedido) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            UPDATE ProsaEntrega e JOIN Venda v ON v.id_venda=e.venda SET e.etapa=e.etapa+1
            WHERE v.id_comprador=? AND e.venda=? AND e.etapa=? AND e.etapa<2
            """)) {
            p.setInt(1, comprador); p.setInt(2, pedido.id()); p.setInt(3, pedido.etapa()); p.executeUpdate();
        }
    }

    static boolean podePostarFoto(Connection c, int comprador, long grupo) throws SQLException {
        try (var p = c.prepareStatement("""
            SELECT 1 FROM ProsaEntrega e JOIN Venda v ON v.id_venda=e.venda
            JOIN Item_Venda i ON v.id_venda=i.id_venda JOIN ProsaLivro l USING(id_livro)
            WHERE e.etapa=2 AND v.id_comprador=? AND l.grupo=? LIMIT 1
            """)) {
            p.setInt(1, comprador); p.setLong(2, grupo);
            try (var r = p.executeQuery()) { return r.next(); }
        }
    }
}
