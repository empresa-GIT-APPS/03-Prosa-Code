package prosacode;

import java.sql.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class DatabaseHelper {

    static final String HOST_MYSQL = "localhost";
    static final int PORTA_MYSQL = 3306;
    private static final String URL = "jdbc:mysql://" + HOST_MYSQL + ":" + PORTA_MYSQL
            + "/livraria_db?allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=4000";

    public static Connection conectar() throws SQLException {
        var arquivo = java.nio.file.Path.of(System.getProperty("user.home"), ".config", "prosacode", "mysql.properties");
        var config = new java.util.Properties();
        try (var entrada = java.nio.file.Files.newInputStream(arquivo)) {
            config.load(entrada);
        } catch (java.io.IOException e) {
            throw new SQLException("Configuração do banco indisponível. Execute bash configurar-banco.sh na pasta do projeto.", e);
        }
        return DriverManager.getConnection(URL, config.getProperty("user"), config.getProperty("password"));
    }

    public static void inicializarBanco() throws SQLException {
        String sqlCategoria = "CREATE TABLE IF NOT EXISTS Categoria (id_categoria INT AUTO_INCREMENT PRIMARY KEY, nome_categoria VARCHAR(100) NOT NULL)";
        String sqlAutor = "CREATE TABLE IF NOT EXISTS Autor (id_autor INT AUTO_INCREMENT PRIMARY KEY, nome_autor VARCHAR(100) NOT NULL, bi VARCHAR(50))";
        String sqlLivro = "CREATE TABLE IF NOT EXISTS Livro (id_livro INT AUTO_INCREMENT PRIMARY KEY, nome_livro VARCHAR(150) NOT NULL, encadernacao VARCHAR(50), ano INT, id_categoria INT NOT NULL, FOREIGN KEY (id_categoria) REFERENCES Categoria(id_categoria))";
        String sqlLivroAutor = "CREATE TABLE IF NOT EXISTS Livro_Autor (id_livro INT NOT NULL, id_autor INT NOT NULL, PRIMARY KEY (id_livro, id_autor), FOREIGN KEY (id_livro) REFERENCES Livro(id_livro) ON DELETE CASCADE, FOREIGN KEY (id_autor) REFERENCES Autor(id_autor) ON DELETE CASCADE)";
        String sqlComprador = "CREATE TABLE IF NOT EXISTS Comprador (id_comprador INT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL, cpf_nif VARCHAR(20) UNIQUE NOT NULL, email VARCHAR(100), telefone VARCHAR(20), senha VARCHAR(100) NOT NULL)";
        String sqlVendedor = "CREATE TABLE IF NOT EXISTS Vendedor (id_vendedor INT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL, cpf_nif VARCHAR(20) UNIQUE NOT NULL, comissao DECIMAL(5,2) DEFAULT 0.00, login VARCHAR(50) UNIQUE NOT NULL, senha VARCHAR(100) NOT NULL)";
        String sqlVenda = "CREATE TABLE IF NOT EXISTS Venda (id_venda INT AUTO_INCREMENT PRIMARY KEY, data_venda DATETIME DEFAULT CURRENT_TIMESTAMP, valor_total DECIMAL(10,2) DEFAULT 0.00, id_comprador INT NOT NULL, id_vendedor INT NOT NULL, FOREIGN KEY (id_comprador) REFERENCES Comprador(id_comprador), FOREIGN KEY (id_vendedor) REFERENCES Vendedor(id_vendedor))";
        String sqlItemVenda = "CREATE TABLE IF NOT EXISTS Item_Venda (id_venda INT NOT NULL, id_livro INT NOT NULL, quantidade INT NOT NULL DEFAULT 1, preco_unitario DECIMAL(10,2) NOT NULL, PRIMARY KEY (id_venda, id_livro), FOREIGN KEY (id_venda) REFERENCES Venda(id_venda) ON DELETE CASCADE, FOREIGN KEY (id_livro) REFERENCES Livro(id_livro))";

        try (Connection conn = conectar(); Statement stmt = conn.createStatement()) {
            stmt.execute(sqlCategoria);
            stmt.execute(sqlAutor);
            stmt.execute(sqlLivro);
            stmt.execute(sqlLivroAutor);
            stmt.execute(sqlComprador);
            stmt.execute(sqlVendedor);
            stmt.execute(sqlVenda);
            stmt.execute(sqlItemVenda);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS MensagemLivro (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, id_livro INT NOT NULL,
                    id_comprador INT NOT NULL, texto VARCHAR(1000) NOT NULL,
                    criado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    INDEX (id_livro, id),
                    FOREIGN KEY (id_livro) REFERENCES Livro(id_livro) ON DELETE CASCADE,
                    FOREIGN KEY (id_comprador) REFERENCES Comprador(id_comprador)
                ) DEFAULT CHARSET=utf8mb4
                """);
            adicionarColunaSeNaoExistir(stmt, "Livro", "preco", "DECIMAL(10,2) DEFAULT 29.90");
            adicionarColunaSeNaoExistir(stmt, "Livro", "estoque", "INT DEFAULT 10");
            adicionarColunaSeNaoExistir(stmt, "Livro", "id_vendedor", "INT");
            try {
                stmt.execute("CREATE UNIQUE INDEX idx_comprador_email ON Comprador(email)");
            } catch (SQLException ignored) {
            }
            popularDadosIniciais(conn);
            vincularLivrosSemVendedor(conn);
            ProsaDiscorde.inicializar(conn);
            JornadaLeitor.inicializar(conn);
            PerfilLoja.inicializar(conn);
            Comunidade.inicializar(conn);
            System.out.println("-> Conexao e estrutura do MySQL validadas com sucesso!");
        }
    }

    private static void adicionarColunaSeNaoExistir(Statement stmt, String tabela, String coluna, String definicao) {
        try {
            stmt.execute("ALTER TABLE " + tabela + " ADD COLUMN " + coluna + " " + definicao);
        } catch (SQLException ignored) {
        }
    }

    private static void vincularLivrosSemVendedor(Connection conn) {
        String sqlPrimeiro = "SELECT id_vendedor FROM Vendedor ORDER BY id_vendedor LIMIT 1";
        int idPadrao = 0;
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sqlPrimeiro)) {
            if (rs.next()) {
                idPadrao = rs.getInt("id_vendedor");
            }
        } catch (SQLException e) {
            System.err.println("Erro ao buscar vendedor padrao: " + e.getMessage());
            return;
        }
        if (idPadrao <= 0) {
            return;
        }
        String sqlUpdate = "UPDATE Livro SET id_vendedor = ? WHERE id_vendedor IS NULL OR id_vendedor = 0";
        try (PreparedStatement pstmt = conn.prepareStatement(sqlUpdate)) {
            pstmt.setInt(1, idPadrao);
            int atualizados = pstmt.executeUpdate();
            if (atualizados > 0) {
                System.out.println("Livros sem vendedor vinculados: " + atualizados);
            }
        } catch (SQLException e) {
            System.err.println("Erro ao vincular livros ao vendedor: " + e.getMessage());
        }
        try (Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE Livro ADD CONSTRAINT fk_livro_vendedor FOREIGN KEY (id_vendedor) REFERENCES Vendedor(id_vendedor)");
        } catch (SQLException ignored) {
        }
    }

    private static void popularDadosIniciais(Connection conn) {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM Vendedor")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        } catch (SQLException e) {
            System.err.println("Erro ao verificar dados iniciais: " + e.getMessage());
            return;
        }

        try {
            int idV1 = inserirVendedor(conn, "Livraria Central", "000.000.000-01", "livraria.central", "123");
            int idV2 = inserirVendedor(conn, "Sebo do Pixel", "000.000.000-02", "sebo.pixel", "456");
            inserirComprador(conn, "Maria Silva", "111.111.111-01", "maria@email.com", "1234");

            int catFantasia = buscarOuCriarCategoria(conn, "Fantasia");
            int catFiccao = buscarOuCriarCategoria(conn, "Ficção");
            int catRomance = buscarOuCriarCategoria(conn, "Romance");
            int catTecnico = buscarOuCriarCategoria(conn, "Técnico");

            int autor1 = buscarOuCriarAutor(conn, "J.R.R. Tolkien");
            int autor2 = buscarOuCriarAutor(conn, "George Orwell");
            int autor3 = buscarOuCriarAutor(conn, "Paulo Coelho");
            int autor4 = buscarOuCriarAutor(conn, "Robert C. Martin");

            int livro1 = inserirLivroCompleto(conn, "O Hobbit", "Brochura", 1937, catFantasia, 49.90, 5, idV1);
            int livro2 = inserirLivroCompleto(conn, "1984", "Brochura", 1949, catFiccao, 35.00, 2, idV2);
            int livro3 = inserirLivroCompleto(conn, "O Alquimista", "Brochura", 1988, catRomance, 29.90, 8, idV1);
            int livro4 = inserirLivroCompleto(conn, "Clean Code", "Capa Dura", 2008, catTecnico, 89.90, 4, idV2);

            vincularLivroAutor(conn, livro1, autor1);
            vincularLivroAutor(conn, livro2, autor2);
            vincularLivroAutor(conn, livro3, autor3);
            vincularLivroAutor(conn, livro4, autor4);
            System.out.println("Dados iniciais gravados no MySQL.");
        } catch (SQLException e) {
            System.err.println("Erro ao popular dados iniciais: " + e.getMessage());
        }
    }

    private static int inserirVendedor(Connection conn, String nome, String cpf, String login, String senha) throws SQLException {
        String sql = "INSERT INTO Vendedor (nome, cpf_nif, login, senha) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, nome);
            pstmt.setString(2, cpf);
            pstmt.setString(3, login);
            pstmt.setString(4, senha);
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    private static void inserirComprador(Connection conn, String nome, String cpf, String email, String senha) throws SQLException {
        String sql = "INSERT INTO Comprador (nome, cpf_nif, email, senha) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nome);
            pstmt.setString(2, cpf);
            pstmt.setString(3, email);
            pstmt.setString(4, senha);
            pstmt.executeUpdate();
        }
    }

    private static int inserirLivroCompleto(Connection conn, String nome, String encadernacao, int ano, int idCategoria, double preco, int estoque, int idVendedor) throws SQLException {
        String sql = "INSERT INTO Livro (nome_livro, encadernacao, ano, id_categoria, preco, estoque, id_vendedor) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, nome);
            pstmt.setString(2, encadernacao);
            pstmt.setInt(3, ano);
            pstmt.setInt(4, idCategoria);
            pstmt.setDouble(5, preco);
            pstmt.setInt(6, estoque);
            pstmt.setInt(7, idVendedor);
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    public static TelaLivraria.Vendedor autenticarVendedor(String nome, String senha) {
        String sql = "SELECT id_vendedor, nome, senha FROM Vendedor WHERE (LOWER(nome) = LOWER(?) OR LOWER(login) = LOWER(?)) AND senha = ?";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nome);
            pstmt.setString(2, nome);
            pstmt.setString(3, senha);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new TelaLivraria.Vendedor(
                        String.valueOf(rs.getInt("id_vendedor")),
                        rs.getString("nome"),
                        rs.getString("senha")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Erro ao autenticar vendedor: " + e.getMessage());
        }
        return null;
    }

    public static TelaLivraria.Comprador autenticarComprador(String email, String senha) {
        String sql = "SELECT id_comprador, nome, email, senha FROM Comprador WHERE LOWER(email) = LOWER(?) AND senha = ?";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, email);
            pstmt.setString(2, senha);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new TelaLivraria.Comprador(
                        rs.getInt("id_comprador"),
                        rs.getString("nome"),
                        rs.getString("email"),
                        rs.getString("senha")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Erro ao autenticar comprador: " + e.getMessage());
        }
        return null;
    }

    public static boolean existeCompradorEmail(String email) {
        String sql = "SELECT 1 FROM Comprador WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, email);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("Erro ao verificar e-mail do comprador: " + e.getMessage());
        }
        return false;
    }

    public static boolean existeVendedorNome(String nome) {
        String sql = "SELECT 1 FROM Vendedor WHERE LOWER(nome) = LOWER(?) OR LOWER(login) = LOWER(?)";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nome);
            pstmt.setString(2, nome);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("Erro ao verificar nome do vendedor: " + e.getMessage());
        }
        return false;
    }

    public static TelaLivraria.Vendedor salvarVendedor(TelaLivraria.Vendedor v) {
        String cpfDefault = gerarCpfUnico("V");
        String loginDefault = gerarLoginUnico(v.getNome());
        String sql = "INSERT INTO Vendedor (nome, cpf_nif, login, senha) VALUES (?, ?, ?, ?)";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, v.getNome());
            pstmt.setString(2, cpfDefault);
            pstmt.setString(3, loginDefault);
            pstmt.setString(4, v.getSenha());
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    v.setId(String.valueOf(rs.getInt(1)));
                }
            }
            System.out.println("Vendedor salvo com sucesso!");
            return v;
        } catch (SQLException e) {
            System.err.println("Erro ao salvar vendedor: " + e.getMessage());
            return null;
        }
    }

    public static ObservableList<TelaLivraria.Vendedor> carregarVendedores() {
        ObservableList<TelaLivraria.Vendedor> lista = FXCollections.observableArrayList();
        String sql = "SELECT id_vendedor, nome, senha FROM Vendedor";
        try (Connection conn = conectar(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(new TelaLivraria.Vendedor(
                    String.valueOf(rs.getInt("id_vendedor")),
                    rs.getString("nome"),
                    rs.getString("senha")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Erro ao carregar vendedores: " + e.getMessage());
        }
        return lista;
    }

    public static TelaLivraria.Comprador salvarComprador(TelaLivraria.Comprador c) {
        String cpfDefault = gerarCpfUnico("C");
        String sql = "INSERT INTO Comprador (nome, cpf_nif, email, senha) VALUES (?, ?, ?, ?)";
        try (Connection conn = conectar(); PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, c.getNome());
            pstmt.setString(2, cpfDefault);
            pstmt.setString(3, c.getEmail());
            pstmt.setString(4, c.getSenha());
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    c.setId(rs.getInt(1));
                }
            }
            System.out.println("Comprador salvo com sucesso!");
            return c;
        } catch (SQLException e) {
            System.err.println("Erro ao salvar comprador: " + e.getMessage());
            return null;
        }
    }

    public static ObservableList<TelaLivraria.Comprador> carregarCompradores() {
        ObservableList<TelaLivraria.Comprador> lista = FXCollections.observableArrayList();
        String sql = "SELECT id_comprador, nome, email, senha FROM Comprador";
        try (Connection conn = conectar(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(new TelaLivraria.Comprador(
                    rs.getInt("id_comprador"),
                    rs.getString("nome"),
                    rs.getString("email"),
                    rs.getString("senha")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Erro ao carregar compradores: " + e.getMessage());
        }
        return lista;
    }

    public static TelaLivraria.Livro salvarLivro(TelaLivraria.Livro l) {
        try (Connection conn = conectar()) {
            conn.setAutoCommit(false);
            int idCategoria = buscarOuCriarCategoria(conn, l.getCategoria());
            String sqlLivro = "INSERT INTO Livro (nome_livro, encadernacao, ano, id_categoria, preco, estoque, id_vendedor) VALUES (?, 'Brochura', YEAR(CURDATE()), ?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sqlLivro, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setString(1, l.getTitulo());
                pstmt.setInt(2, idCategoria);
                pstmt.setDouble(3, l.getPreco());
                pstmt.setInt(4, l.getEstoque());
                pstmt.setInt(5, parseId(l.getVendedorId()));
                pstmt.executeUpdate();
                try (ResultSet rsKeys = pstmt.getGeneratedKeys()) {
                    if (rsKeys.next()) {
                        int idLivro = rsKeys.getInt(1);
                        l.setIdLivro(idLivro);
                        int idAutor = buscarOuCriarAutor(conn, l.getAutor());
                        vincularLivroAutor(conn, idLivro, idAutor);
                        ProsaDiscorde.vincular(conn, idLivro);
                    } else throw new SQLException("Livro sem ID");
                }
            }
            conn.commit();
            System.out.println("Livro e relacionamentos salvos no MySQL!");
            return l;
        } catch (SQLException e) {
            System.err.println("Erro ao salvar livro: " + e.getMessage());
            return null;
        }
    }

    public static ObservableList<TelaLivraria.Livro> carregarLivros() {
        try { return FXCollections.observableArrayList(consultarLivros(null)); }
        catch (SQLException e) {
            System.err.println("Erro ao carregar livros do MySQL: " + e.getMessage());
            return FXCollections.observableArrayList();
        }
    }

    static java.util.List<TelaLivraria.Livro> consultarLivros(String vendedor) throws SQLException {
        var lista = new java.util.ArrayList<TelaLivraria.Livro>();
        String sql = "SELECT l.id_livro, l.nome_livro, l.preco, l.estoque, l.id_vendedor, " +
                     "c.nome_categoria, v.nome AS vendedor_nome, " +
                     "COALESCE(GROUP_CONCAT(a.nome_autor SEPARATOR ', '), 'Autor Desconhecido') AS autor_nome " +
                     "FROM Livro l " +
                     "LEFT JOIN Categoria c ON l.id_categoria = c.id_categoria " +
                     "LEFT JOIN Livro_Autor la ON l.id_livro = la.id_livro " +
                     "LEFT JOIN Autor a ON la.id_autor = a.id_autor " +
                     "LEFT JOIN Vendedor v ON l.id_vendedor = v.id_vendedor " +
                     (vendedor == null ? "" : "WHERE l.id_vendedor = ? ") +
                     "GROUP BY l.id_livro, l.nome_livro, l.preco, l.estoque, l.id_vendedor, c.nome_categoria, v.nome ORDER BY l.id_livro";

        try (Connection conn = conectar(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (vendedor != null) stmt.setInt(1, parseId(vendedor));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    double preco = rs.getDouble("preco");
                    if (rs.wasNull()) {
                        preco = 29.90;
                    }
                    int estoque = rs.getInt("estoque");
                    if (rs.wasNull()) {
                        estoque = 10;
                    }
                    int idVendedor = rs.getInt("id_vendedor");
                    String vendedorId = rs.wasNull() ? "0" : String.valueOf(idVendedor);
                    String vendedorNome = rs.getString("vendedor_nome");
                    if (vendedorNome == null || vendedorNome.isBlank()) {
                        vendedorNome = "Sem vendedor";
                    }
                    lista.add(new TelaLivraria.Livro(
                        rs.getInt("id_livro"),
                        rs.getString("nome_livro"),
                        rs.getString("autor_nome"),
                        rs.getString("nome_categoria") != null ? rs.getString("nome_categoria") : "Geral",
                        preco,
                        estoque,
                        vendedorId,
                        vendedorNome
                    ));
                }
            }
        }
        return lista;
    }

    static boolean reabastecer(int livro, String vendedor, int unidades) throws SQLException {
        if (unidades <= 0) throw new IllegalArgumentException("Quantidade precisa ser positiva");
        try (Connection c = conectar(); PreparedStatement p = c.prepareStatement("""
            UPDATE Livro SET estoque = COALESCE(estoque, 0) + ?
            WHERE id_livro = ? AND id_vendedor = ? AND COALESCE(estoque, 0) <= ?
            """)) {
            p.setInt(1, unidades); p.setInt(2, livro); p.setInt(3, parseId(vendedor));
            p.setInt(4, Integer.MAX_VALUE - unidades);
            return p.executeUpdate() == 1;
        }
    }

    static long registrarVenda(int comprador, TelaLivraria.Livro livro, JornadaLeitor.Cotacao cotacao) throws SQLException {
        var preco = cotacao.subtotal();
        int vendedor = parseId(livro.getVendedorId());
        try (Connection c = conectar()) {
            c.setAutoCommit(false);
            try {
                try (var p = c.prepareStatement("UPDATE Livro SET estoque = estoque - 1 WHERE id_livro = ? AND id_vendedor = ? AND preco = ? AND estoque > 0")) {
                    p.setInt(1, livro.getIdLivro()); p.setInt(2, vendedor); p.setBigDecimal(3, preco);
                    if (p.executeUpdate() != 1) throw new SQLException("A oferta mudou ou está esgotada.", "45000");
                }
                long venda;
                try (var p = c.prepareStatement("INSERT INTO Venda (valor_total,id_comprador,id_vendedor) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    p.setBigDecimal(1, cotacao.total()); p.setInt(2, comprador); p.setInt(3, vendedor); p.executeUpdate();
                    try (var r = p.getGeneratedKeys()) {
                        if (!r.next()) throw new SQLException("Venda sem número");
                        venda = r.getLong(1);
                    }
                }
                try (var p = c.prepareStatement("INSERT INTO Item_Venda (id_venda,id_livro,quantidade,preco_unitario) VALUES (?,?,1,?)")) {
                    p.setLong(1, venda); p.setInt(2, livro.getIdLivro()); p.setBigDecimal(3, cotacao.total()); p.executeUpdate();
                }
                JornadaLeitor.criarEntrega(c, venda, cotacao);
                PerfilLoja.removerComprado(c, comprador, livro.getIdLivro());
                c.commit();
                return venda;
            } catch (SQLException erro) {
                try { c.rollback(); } catch (SQLException rollback) { erro.addSuppressed(rollback); }
                throw erro;
            }
        }
    }

    public static boolean removerLivro(int livro, String vendedor) throws SQLException {
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM Livro WHERE id_livro = ? AND id_vendedor = ?")) {
            ps.setInt(1, livro);
            ps.setInt(2, parseId(vendedor));
            return ps.executeUpdate() == 1;
        }
    }

    public static boolean editarOferta(int livro, String vendedor, double preco, int estoque) throws SQLException {
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(
                "UPDATE Livro SET preco = ?, estoque = ? WHERE id_livro = ? AND id_vendedor = ?")) {
            ps.setDouble(1, preco);
            ps.setInt(2, estoque);
            ps.setInt(3, livro);
            ps.setInt(4, parseId(vendedor));
            return ps.executeUpdate() == 1;
        }
    }

    private static int buscarOuCriarCategoria(Connection conn, String nomeCategoria) throws SQLException {
        String sqlBusca = "SELECT id_categoria FROM Categoria WHERE nome_categoria = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sqlBusca)) {
            pstmt.setString(1, nomeCategoria);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id_categoria");
                }
            }
        }
        String sqlInsere = "INSERT INTO Categoria (nome_categoria) VALUES (?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sqlInsere, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, nomeCategoria);
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 1;
    }

    private static int buscarOuCriarAutor(Connection conn, String nomeAutor) throws SQLException {
        String sqlBusca = "SELECT id_autor FROM Autor WHERE nome_autor = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sqlBusca)) {
            pstmt.setString(1, nomeAutor);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id_autor");
                }
            }
        }
        String sqlInsere = "INSERT INTO Autor (nome_autor) VALUES (?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sqlInsere, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, nomeAutor);
            pstmt.executeUpdate();
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 1;
    }

    private static void vincularLivroAutor(Connection conn, int idLivro, int idAutor) throws SQLException {
        String sql = "INSERT INTO Livro_Autor (id_livro, id_autor) VALUES (?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, idLivro);
            pstmt.setInt(2, idAutor);
            pstmt.executeUpdate();
        }
    }

    private static String gerarCpfUnico(String prefixo) {
        return prefixo + String.format("%011d", Math.abs(System.nanoTime() % 100000000000L));
    }

    private static String gerarLoginUnico(String nome) {
        String base = nome.toLowerCase().replaceAll("[^a-z0-9]", ".");
        if (base.length() > 30) {
            base = base.substring(0, 30);
        }
        return base + "." + (System.currentTimeMillis() % 100000);
    }

    private static int parseId(String valor) {
        try {
            return Integer.parseInt(valor);
        } catch (Exception e) {
            return 0;
        }
    }
}
