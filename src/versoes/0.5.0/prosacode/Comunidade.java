package prosacode;

import java.sql.*;
import java.util.*;

final class Comunidade {
    record Pessoa(boolean loja, int id, String nome) {
        String chave() { return (loja ? "V:" : "C:") + id; }
        @Override public String toString() { return nome + (loja ? " (loja)" : ""); }
    }
    record Sala(long id, String titulo, boolean cla, boolean dono, boolean convite) {
        @Override public String toString() { return titulo + (convite ? " · convite pendente" : ""); }
    }
    record Recado(String autor, String data, String texto, boolean minha) {}

    static void inicializar(Connection c) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaSalaSocial (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY, titulo VARCHAR(100) NOT NULL,
                  dono VARCHAR(24) NOT NULL, par VARCHAR(51) UNIQUE,
                  criada_em DATETIME DEFAULT CURRENT_TIMESTAMP) DEFAULT CHARSET=utf8mb4
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaMembroSocial (
                  sala BIGINT NOT NULL, pessoa VARCHAR(24) NOT NULL, aceito BOOLEAN NOT NULL,
                  PRIMARY KEY(sala,pessoa), INDEX(pessoa,aceito),
                  FOREIGN KEY(sala) REFERENCES ProsaSalaSocial(id) ON DELETE CASCADE)
                """);
            s.execute("""
                CREATE TABLE IF NOT EXISTS ProsaRecadoSocial (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY, sala BIGINT NOT NULL,
                  pessoa VARCHAR(24) NOT NULL, autor VARCHAR(100) NOT NULL, texto VARCHAR(1000) NOT NULL,
                  criado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, INDEX(sala,id),
                  FOREIGN KEY(sala,pessoa) REFERENCES ProsaMembroSocial(sala,pessoa)) DEFAULT CHARSET=utf8mb4
                """);
        }
    }

    static List<Pessoa> pessoas(Pessoa eu, String filtro) throws SQLException {
        var resultado = new ArrayList<Pessoa>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT loja,id,nome FROM (
              SELECT FALSE AS loja,id_comprador AS id,nome FROM Comprador
              UNION ALL SELECT TRUE,id_vendedor,nome FROM Vendedor
            ) p WHERE NOT (loja=? AND id=?) AND LOCATE(LOWER(?),LOWER(nome))>0
            ORDER BY nome,loja,id LIMIT 100
            """)) {
            p.setBoolean(1, eu.loja()); p.setInt(2, eu.id()); p.setString(3, filtro.strip());
            try (var r = p.executeQuery()) { while (r.next()) resultado.add(new Pessoa(r.getBoolean(1),r.getInt(2),r.getString(3))); }
        }
        return resultado;
    }

    static List<Sala> salas(Pessoa eu) throws SQLException {
        var resultado = new ArrayList<Sala>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT s.id, s.titulo, s.par IS NULL, s.dono=m.pessoa, NOT m.aceito,
              COALESCE(b.nome,v.nome,'Conta indisponível')
            FROM ProsaMembroSocial m JOIN ProsaSalaSocial s ON s.id=m.sala
            LEFT JOIN ProsaMembroSocial outro ON outro.sala=s.id AND outro.pessoa<>m.pessoa AND s.par IS NOT NULL
            LEFT JOIN Comprador b ON outro.pessoa=CONCAT('C:', b.id_comprador)
            LEFT JOIN Vendedor v ON outro.pessoa=CONCAT('V:', v.id_vendedor)
            WHERE m.pessoa=? ORDER BY m.aceito,s.id DESC
            """)) {
            p.setString(1, eu.chave());
            try (var r = p.executeQuery()) { while (r.next()) {
                boolean cla = r.getBoolean(3);
                resultado.add(new Sala(r.getLong(1), cla ? r.getString(2) : r.getString(6), cla, r.getBoolean(4), r.getBoolean(5)));
            } }
        }
        return resultado;
    }

    static long criar(Pessoa eu, String nome, Pessoa contato) throws SQLException {
        boolean privada = contato != null;
        if (privada && eu.chave().equals(contato.chave())) throw new IllegalArgumentException("Escolha outra pessoa.");
        if (!privada && (nome.isBlank() || nome.length()>100)) throw new IllegalArgumentException("Use um nome de até 100 caracteres.");
        String par = privada ? (eu.chave().compareTo(contato.chave()) < 0 ? eu.chave()+"/"+contato.chave() : contato.chave()+"/"+eu.chave()) : null;
        try (var c = DatabaseHelper.conectar()) {
            c.setAutoCommit(false);
            try {
                long sala;
                try (var p = c.prepareStatement("INSERT INTO ProsaSalaSocial(titulo,dono,par) VALUES (?,?,?) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)", Statement.RETURN_GENERATED_KEYS)) {
                    p.setString(1, privada ? "Conversa privada" : nome); p.setString(2, eu.chave()); p.setString(3, par); p.executeUpdate();
                    try (var r = p.getGeneratedKeys()) { if (!r.next()) throw new SQLException("Sala sem ID"); sala=r.getLong(1); }
                }
                membro(c, sala, eu, true);
                if (privada) membro(c, sala, contato, false);
                c.commit(); return sala;
            } catch (SQLException e) { c.rollback(); throw e; }
        }
    }

    private static void membro(Connection c, long sala, Pessoa pessoa, boolean aceito) throws SQLException {
        try (var p = c.prepareStatement("INSERT INTO ProsaMembroSocial(sala,pessoa,aceito) VALUES (?,?,?) ON DUPLICATE KEY UPDATE aceito=ProsaMembroSocial.aceito")) {
            p.setLong(1, sala); p.setString(2, pessoa.chave()); p.setBoolean(3, aceito); p.executeUpdate();
        }
    }

    static void convidar(Pessoa eu, long sala, Pessoa contato) throws SQLException {
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            INSERT INTO ProsaMembroSocial(sala,pessoa,aceito)
            SELECT id,?,FALSE FROM ProsaSalaSocial WHERE id=? AND dono=? AND par IS NULL
            ON DUPLICATE KEY UPDATE aceito=ProsaMembroSocial.aceito
            """)) {
            p.setString(1, contato.chave()); p.setLong(2, sala); p.setString(3, eu.chave()); p.executeUpdate();
        }
    }

    static void responder(Pessoa eu, long sala, boolean aceitar) throws SQLException {
        String sql = aceitar ? "UPDATE ProsaMembroSocial SET aceito=TRUE" : "DELETE FROM ProsaMembroSocial";
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement(sql + " WHERE sala=? AND pessoa=? AND NOT aceito")) {
            p.setLong(1, sala); p.setString(2, eu.chave()); p.executeUpdate();
        }
    }

    static List<Recado> ler(Pessoa eu, long sala) throws SQLException {
        var recados = new ArrayList<Recado>();
        try (var c = DatabaseHelper.conectar(); var p = c.prepareStatement("""
            SELECT r.autor,r.criado_em,r.texto,r.pessoa=m.pessoa FROM ProsaRecadoSocial r
            JOIN ProsaMembroSocial m ON m.sala=r.sala AND m.pessoa=? AND m.aceito
            WHERE r.sala=? ORDER BY r.id DESC LIMIT 100
            """)) {
            p.setString(1, eu.chave()); p.setLong(2,sala);
            try (var r=p.executeQuery()) { while(r.next()) recados.add(new Recado(r.getString(1),r.getString(2),r.getString(3),r.getBoolean(4))); }
        }
        Collections.reverse(recados); return recados;
    }

    static boolean enviar(Pessoa eu, long sala, String texto) throws SQLException {
        if (texto.isBlank() || texto.length()>1000) return false;
        try (var c=DatabaseHelper.conectar(); var p=c.prepareStatement("""
            INSERT INTO ProsaRecadoSocial(sala,pessoa,autor,texto)
            SELECT m.sala,m.pessoa,?,? FROM ProsaMembroSocial m JOIN ProsaSalaSocial s ON s.id=m.sala
            WHERE m.sala=? AND m.pessoa=? AND m.aceito AND (s.par IS NULL OR EXISTS (
              SELECT 1 FROM ProsaMembroSocial outro WHERE outro.sala=m.sala AND outro.pessoa<>m.pessoa AND outro.aceito))
            """)) {
            p.setString(1, eu.nome()); p.setString(2,texto); p.setLong(3,sala); p.setString(4,eu.chave());
            return p.executeUpdate()==1;
        }
    }
}
