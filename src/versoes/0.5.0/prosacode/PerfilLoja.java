package prosacode;

import java.sql.*;
import java.util.HashSet;
import java.util.Set;

final class PerfilLoja {
    record Perfil(String favoritos, byte[] foto) {}
    enum Lista { CURTIDAS, CARRINHO }

    static void inicializar(Connection c) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaPerfil (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY,
                  comprador INT UNIQUE, vendedor INT UNIQUE,
                  favoritos VARCHAR(2000) NOT NULL, foto MEDIUMBLOB,
                  FOREIGN KEY (comprador) REFERENCES Comprador(id_comprador) ON DELETE CASCADE,
                  FOREIGN KEY (vendedor) REFERENCES Vendedor(id_vendedor) ON DELETE CASCADE,
                  CHECK ((comprador IS NULL) <> (vendedor IS NULL))) DEFAULT CHARSET=utf8mb4
                """);
            for (var lista : Lista.values()) s.execute("""
                CREATE TABLE IF NOT EXISTS %s (
                  comprador INT NOT NULL, livro INT NOT NULL, PRIMARY KEY (comprador, livro),
                  FOREIGN KEY (comprador) REFERENCES Comprador(id_comprador) ON DELETE CASCADE,
                  FOREIGN KEY (livro) REFERENCES Livro(id_livro) ON DELETE CASCADE)
                """.formatted(tabela(lista)));
        }
    }

    static Perfil carregar(int id, boolean loja) throws SQLException {
        String coluna = loja ? "vendedor" : "comprador";
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("SELECT favoritos, foto FROM ProsaPerfil WHERE " + coluna + "=?")) {
            p.setInt(1, id);
            try (var r = p.executeQuery()) { return r.next() ? new Perfil(r.getString(1), r.getBytes(2)) : new Perfil("", null); }
        }
    }

    static void salvar(int id, boolean loja, Perfil perfil) throws SQLException {
        if (perfil.favoritos().length() > 2000 || (perfil.foto() != null && perfil.foto().length > 2_000_000))
            throw new IllegalArgumentException("Perfil acima do limite");
        String coluna = loja ? "vendedor" : "comprador";
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            INSERT INTO ProsaPerfil (%s,favoritos,foto) VALUES (?,?,?) ON DUPLICATE KEY UPDATE favoritos=?, foto=?
            """.formatted(coluna))) {
            p.setInt(1, id); p.setString(2, perfil.favoritos()); p.setBytes(3, perfil.foto());
            p.setString(4, perfil.favoritos()); p.setBytes(5, perfil.foto()); p.executeUpdate();
        }
    }

    private static String tabela(Lista lista) { return lista == Lista.CURTIDAS ? "ProsaCurtida" : "ProsaCarrinho"; }

    static Set<Integer> itens(int cliente, Lista lista) throws SQLException {
        Set<Integer> ids = new HashSet<>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("SELECT livro FROM " + tabela(lista) + " WHERE comprador=?")) {
            p.setInt(1, cliente);
            try (var r = p.executeQuery()) { while (r.next()) ids.add(r.getInt(1)); }
        }
        return ids;
    }

    static void definir(int cliente, int livro, Lista lista, boolean salvar) throws SQLException {
        String tabela = tabela(lista);
        String sql = salvar ? "INSERT INTO " + tabela + " (comprador,livro) VALUES (?,?) ON DUPLICATE KEY UPDATE livro=" + tabela + ".livro"
                : "DELETE FROM " + tabela + " WHERE comprador=? AND livro=?";
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement(sql)) {
            p.setInt(1, cliente); p.setInt(2, livro); p.executeUpdate();
        }
    }

    static void removerComprado(Connection c, int cliente, int livro) throws SQLException {
        try (var p = c.prepareStatement("DELETE FROM ProsaCarrinho WHERE comprador=? AND livro=?")) {
            p.setInt(1, cliente); p.setInt(2, livro); p.executeUpdate();
        }
    }
}
