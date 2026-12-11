package prosacode;

import java.sql.*;
import java.text.Normalizer;
import java.util.*;

final class ProsaDiscorde {
    record Grupo(long id, String titulo, String autores) {
        @Override public String toString() { return titulo + " — " + autores; }
    }

    static void inicializar(Connection c) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaGrupo (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY, chave BINARY(32) NOT NULL UNIQUE,
                  titulo VARCHAR(150) NOT NULL, autores TEXT NOT NULL) DEFAULT CHARSET=utf8mb4
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaLivro (
                  id_livro INT PRIMARY KEY, grupo BIGINT NOT NULL,
                  FOREIGN KEY(id_livro) REFERENCES Livro(id_livro) ON DELETE CASCADE,
                  FOREIGN KEY(grupo) REFERENCES ProsaGrupo(id))
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaMensagem (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY, grupo BIGINT NOT NULL,
                  comprador INT, vendedor INT, legado BIGINT UNIQUE, texto VARCHAR(1000) NOT NULL,
                  criado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, INDEX(grupo, criado_em, id),
                  FOREIGN KEY(grupo) REFERENCES ProsaGrupo(id),
                  FOREIGN KEY(comprador) REFERENCES Comprador(id_comprador),
                  FOREIGN KEY(vendedor) REFERENCES Vendedor(id_vendedor),
                  CHECK ((comprador IS NULL) <> (vendedor IS NULL))) DEFAULT CHARSET=utf8mb4
                """);
            var antigos = new ArrayList<Integer>();
            try (var r = s.executeQuery("SELECT id_livro FROM Livro LEFT JOIN ProsaLivro USING(id_livro) WHERE grupo IS NULL ORDER BY id_livro")) {
                while (r.next()) antigos.add(r.getInt(1));
            }
            for (int id : antigos) vincular(c, id);
            s.executeUpdate("""
                INSERT INTO ProsaMensagem(grupo, comprador, texto, criado_em, legado)
                SELECT l.grupo, m.id_comprador, m.texto, m.criado_em, m.id FROM MensagemLivro m
                JOIN ProsaLivro l USING(id_livro) LEFT JOIN ProsaMensagem p ON p.legado=m.id
                WHERE p.id IS NULL ORDER BY m.id ON DUPLICATE KEY UPDATE legado=ProsaMensagem.legado
                """);
        }
    }

    private static String normal(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFC).replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
    }

    static String identidade(String titulo, Collection<String> autores) {
        var chave = new StringBuilder();
        var partes = new ArrayList<String>();
        partes.add(normal(titulo));
        autores.stream().map(ProsaDiscorde::normal).distinct().sorted().forEach(partes::add);
        for (String parte : partes) chave.append(parte.length()).append(':').append(parte);
        return chave.toString();
    }

    static void vincular(Connection c, int livro) throws SQLException {
        String titulo;
        var autores = new ArrayList<String>();
        try (var p = c.prepareStatement("SELECT nome_livro,nome_autor FROM Livro LEFT JOIN Livro_Autor USING(id_livro) LEFT JOIN Autor USING(id_autor) WHERE id_livro=? ORDER BY nome_autor")) {
            p.setInt(1, livro);
            try (var r = p.executeQuery()) {
                if (!r.next()) throw new SQLException("Livro não encontrado");
                titulo = r.getString(1);
                do { if (r.getString(2) != null) autores.add(r.getString(2)); } while (r.next());
            }
        }
        String chave = identidade(titulo, autores);
        try (var p = c.prepareStatement("INSERT INTO ProsaGrupo(chave,titulo,autores) VALUES(UNHEX(SHA2(?,256)),?,?) ON DUPLICATE KEY UPDATE id=ProsaGrupo.id")) {
            p.setString(1, chave); p.setString(2, titulo); p.setString(3, autores.isEmpty() ? "Autor desconhecido" : String.join(", ", autores)); p.executeUpdate();
        }
        try (var p = c.prepareStatement("INSERT INTO ProsaLivro(id_livro,grupo) SELECT ?,id FROM ProsaGrupo WHERE chave=UNHEX(SHA2(?,256)) ON DUPLICATE KEY UPDATE grupo=ProsaLivro.grupo")) {
            p.setInt(1, livro); p.setString(2, chave); p.executeUpdate();
        }
    }

    static List<Grupo> grupos() throws SQLException {
        var grupos = new ArrayList<Grupo>();
        try (var c = DatabaseHelper.conectar(); var s = c.createStatement(); var r = s.executeQuery("SELECT id,titulo,autores FROM ProsaGrupo ORDER BY titulo,autores")) {
            while (r.next()) grupos.add(new Grupo(r.getLong(1), r.getString(2), r.getString(3)));
        }
        return grupos;
    }

    static Grupo peloId(long id) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("SELECT id,titulo,autores FROM ProsaGrupo WHERE id=?")) {
            p.setLong(1, id);
            try (var r = p.executeQuery()) {
                if (!r.next()) throw new SQLException("Grupo não encontrado.");
                return new Grupo(r.getLong(1), r.getString(2), r.getString(3));
            }
        }
    }

    static Grupo doLivro(int livro) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("SELECT id,titulo,autores FROM ProsaGrupo JOIN ProsaLivro ON grupo=id WHERE id_livro=?")) {
            p.setInt(1, livro);
            try (var r = p.executeQuery()) {
                if (!r.next()) throw new SQLException("Grupo não encontrado.");
                return new Grupo(r.getLong(1), r.getString(2), r.getString(3));
            }
        }
    }

    record Mensagem(String nome, String data, String texto, boolean vendedorDaObra, long foto) {}

    static List<Mensagem> ler(long grupo) throws SQLException {
        var mensagens = new ArrayList<Mensagem>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT COALESCE(b.nome,v.nome), m.criado_em, m.texto, EXISTS (
                SELECT 1 FROM ProsaLivro pl JOIN Livro l ON l.id_livro=pl.id_livro
                WHERE pl.grupo=m.grupo AND l.id_vendedor=m.vendedor
            ), COALESCE(f.mensagem,0) FROM ProsaMensagem m
            LEFT JOIN ProsaFoto f ON f.mensagem=m.id
            LEFT JOIN Comprador b ON b.id_comprador=m.comprador LEFT JOIN Vendedor v ON v.id_vendedor=m.vendedor
            WHERE m.grupo=? ORDER BY m.criado_em DESC, m.id DESC LIMIT 100
            """)) {
            p.setLong(1, grupo);
            try (var r = p.executeQuery()) { while (r.next()) mensagens.add(new Mensagem(r.getString(1), r.getString(2), r.getString(3), r.getBoolean(4), r.getLong(5))); }
        }
        Collections.reverse(mensagens);
        return mensagens;
    }

    static byte[] foto(long mensagem, long grupo) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
                SELECT f.imagem FROM ProsaFoto f JOIN ProsaMensagem m ON m.id=f.mensagem WHERE f.mensagem=? AND m.grupo=?
                """)) {
            p.setLong(1, mensagem); p.setLong(2, grupo);
            try (var r = p.executeQuery()) { return r.next() ? r.getBytes(1) : null; }
        }
    }

    static void enviar(long grupo, int pessoa, boolean loja, String texto, byte[] foto) throws SQLException {
        if (texto.isBlank() || texto.length()>1000) throw new IllegalArgumentException("Mensagem inválida");
        try (var c = DatabaseHelper.conectar()) {
            c.setAutoCommit(false);
            try {
                if (foto != null && (loja || foto.length > 2_000_000 || !JornadaLeitor.podePostarFoto(c, pessoa, grupo))) {
                    throw new SQLException("Anexe fotos apenas depois de receber a obra.", "45000");
                }
                long mensagem;
                try (var p = c.prepareStatement("INSERT INTO ProsaMensagem(grupo,comprador,vendedor,texto) VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    p.setLong(1, grupo); p.setObject(2, loja ? null : Integer.valueOf(pessoa));
                    p.setObject(3, loja ? Integer.valueOf(pessoa) : null); p.setString(4, texto); p.executeUpdate();
                    try (var r = p.getGeneratedKeys()) {
                        if (!r.next()) throw new SQLException("Mensagem sem ID");
                        mensagem = r.getLong(1);
                    }
                }
                if (foto != null) try (var p = c.prepareStatement("INSERT INTO ProsaFoto(mensagem,imagem) VALUES(?,?)")) {
                    p.setLong(1, mensagem); p.setBytes(2, foto); p.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        }
    }
}
