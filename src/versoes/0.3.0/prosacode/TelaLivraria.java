package prosacode;

import java.net.URL;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class TelaLivraria extends Application {

    private Stage janelaPrincipal;
    private javafx.scene.Parent telaInicial;

    // =========================================================================
    // MODELOS DE DADOS
    // =========================================================================

    // MODELO: VENDEDOR
    public static class Vendedor {
        private String id;
        private String nome;
        private String senha;

        public Vendedor(String id, String nome) {
            this(id, nome, "");
        }

        public Vendedor(String id, String nome, String senha) {
            this.id = id;
            this.nome = nome;
            this.senha = senha;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getNome() { return nome; }
        public String getSenha() { return senha; }
        void atualizarNome(String nome) { this.nome = nome; }
    }

    // MODELO: COMPRADOR
    public static class Comprador {
        private int id;
        private String nome;
        private String email;
        private String senha;

        public Comprador(String nome, String email, String senha) {
            this(0, nome, email, senha);
        }

        public Comprador(int id, String nome, String email, String senha) {
            this.id = id;
            this.nome = nome;
            this.email = email;
            this.senha = senha;
        }

        public int getId() { return id; }
        public void setId(int id) { this.id = id; }
        public String getNome() { return nome; }
        public String getEmail() { return email; }
        public String getSenha() { return senha; }
    }

    // MODELO: LIVRO
    public static class Livro {
        private int idLivro;
        private String titulo;
        private String autor;
        private String categoria;
        private double preco;
        private int estoque;
        private String vendedorId;
        private String vendedorNome;

        public Livro(String titulo, String autor, String categoria, double preco, int estoque, String vendedorId, String vendedorNome) {
            this(0, titulo, autor, categoria, preco, estoque, vendedorId, vendedorNome);
        }

        public Livro(int idLivro, String titulo, String autor, String categoria, double preco, int estoque, String vendedorId, String vendedorNome) {
            this.idLivro = idLivro;
            this.titulo = titulo;
            this.autor = autor;
            this.categoria = categoria;
            this.preco = preco;
            this.estoque = estoque;
            this.vendedorId = vendedorId;
            this.vendedorNome = vendedorNome;
        }

        public int getIdLivro() { return idLivro; }
        public void setIdLivro(int idLivro) { this.idLivro = idLivro; }
        public String getTitulo() { return titulo; }
        public String getAutor() { return autor; }
        public String getCategoria() { return categoria; }
        public double getPreco() { return preco; }
        public int getEstoque() { return estoque; }
        public void setEstoque(int estoque) { this.estoque = estoque; }
        public String getVendedorId() { return vendedorId; }
        public String getVendedorNome() { return vendedorNome; }
    }

    private ObservableList<Vendedor> listaVendedores = FXCollections.observableArrayList();
    private ObservableList<Comprador> listaCompradores = FXCollections.observableArrayList();
    private ObservableList<Livro> listaLivros = FXCollections.observableArrayList();

    // USUÁRIOS LOGADOS
    private Vendedor vendedorLogado = null;
    private Comprador compradorLogado = null;

    @Override
    public void start(Stage primaryStage) {
        try {
            DatabaseHelper.inicializarBanco();
        } catch (java.sql.SQLException e) {
            System.err.println("Falha ao abrir o banco: " + e.getMessage());
            exibirAlerta("Banco de dados indisponível", e.getMessage());
            javafx.application.Platform.exit();
            return;
        }
        recarregarDados();
        janelaPrincipal = primaryStage;
        telaInicial = criarTelaInicial();
        janelaPrincipal.setTitle("Prosa Code");
        janelaPrincipal.setMinWidth(340);
        janelaPrincipal.setMinHeight(280);
        var area = javafx.stage.Screen.getPrimary().getVisualBounds();
        Scene cena = new Scene(telaInicial, Math.min(920, area.getWidth() - 32), Math.min(680, area.getHeight() - 64));
        carregarCss(cena);
        janelaPrincipal.setScene(cena);
        janelaPrincipal.show();
    }

    private void recarregarDados() {
        listaVendedores.setAll(DatabaseHelper.carregarVendedores());
        listaCompradores.setAll(DatabaseHelper.carregarCompradores());
        listaLivros.setAll(DatabaseHelper.carregarLivros());
    }

    // -------------------------------------------------------------------------
    // 1. TELA INICIAL (MENU DE SELEÇÃO DE PERFIL)
    // -------------------------------------------------------------------------
    private Parent criarTelaInicial() {
        var menu = new VBox(16, titulo("PROSA CODE"), new Label("Escolha seu perfil"),
                acao("Entrar como comprador", () -> navegar(criarAcesso(false))),
                acao("Entrar como vendedor", () -> navegar(criarAcesso(true))));
        return pagina(menu, true);
    }

    private Parent criarAcesso(boolean loja) {
        var acesso = new Acesso(loja);
        var entrada = new TextField(); entrada.setPromptText(loja ? "Nome da loja ou login" : "E-mail");
        var senha = new PasswordField(); senha.setPromptText("Senha");
        var avisoLogin = new Label(); avisoLogin.setWrapText(true);
        var entrar = new VBox(10, entrada, senha, acao("Entrar", () -> avisoLogin.setText(acesso.entrar(entrada.getText(), senha.getText()))), avisoLogin);
        var nome = new TextField(); nome.setPromptText(loja ? "Nome da loja" : "Nome completo");
        var email = new TextField(); email.setPromptText("E-mail");
        var nova = new PasswordField(); nova.setPromptText("Senha (mínimo 6 caracteres)");
        var confirmar = new PasswordField(); confirmar.setPromptText("Confirmar senha");
        var avisoCadastro = new Label(); avisoCadastro.setWrapText(true);
        var cadastro = new VBox(10, nome);
        if (!loja) cadastro.getChildren().add(email);
        cadastro.getChildren().addAll(nova, confirmar, acao("Cadastrar", () -> avisoCadastro.setText(
                acesso.cadastrar(nome.getText(), email.getText(), nova.getText(), confirmar.getText()))), avisoCadastro);
        entrar.setPadding(new Insets(12)); cadastro.setPadding(new Insets(12));
        var abas = new TabPane(new Tab("Entrar", entrar), new Tab(loja ? "Nova loja" : "Criar conta", cadastro));
        abas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return pagina(new VBox(14, titulo(loja ? "Área do vendedor" : "Área do comprador"), abas,
                acao("Voltar ao menu", () -> navegar(telaInicial))), true);
    }

    public final class Acesso {
        private final boolean loja;
        private boolean entrando;
        Acesso(boolean loja) { this.loja = loja; }

        public String entrar(String login, String senha) {
            if (entrando) return "";
            login = login.strip();
            senha = senha.strip();
            if (login.isEmpty() || senha.isEmpty()) return "Preencha seu login e senha.";
            if (loja) {
                var vendedor = DatabaseHelper.autenticarVendedor(login, senha);
                if (vendedor == null) return "Nome da loja, login ou senha incorretos.";
                entrarNaLoja(vendedor);
            } else {
                var comprador = DatabaseHelper.autenticarComprador(login, senha);
                if (comprador == null) return "E-mail ou senha incorretos.";
                entrarNoCatalogo(comprador);
            }
            return "";
        }

        public String cadastrar(String nome, String email, String senha, String repetir) {
            if (entrando) return "";
            nome = nome.strip(); email = email.strip(); senha = senha.strip();
            if (nome.isEmpty() || nome.length() > 40) return "Informe um nome de até 40 caracteres.";
            if (senha.length() < 6 || senha.length() > 100 || !senha.equals(repetir.strip()))
                return "Confira a senha e a confirmação (de 6 a 100 caracteres).";
            if (loja) {
                if (DatabaseHelper.existeVendedorNome(nome)) return "Já existe uma loja com este nome.";
                var vendedor = DatabaseHelper.salvarVendedor(new Vendedor("", nome, senha));
                if (vendedor == null) return "Não foi possível cadastrar a loja.";
                entrarNaLoja(vendedor);
            } else {
                if (email.length() > 100 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) return "Digite um e-mail válido.";
                if (DatabaseHelper.existeCompradorEmail(email)) return "Este e-mail já está cadastrado.";
                var comprador = DatabaseHelper.salvarComprador(new Comprador(nome, email, senha));
                if (comprador == null) return "Não foi possível criar a conta.";
                entrarNoCatalogo(comprador);
            }
            return "";
        }

        private void entrarNaLoja(Vendedor vendedor) {
            entrando = true;
            javafx.application.Platform.runLater(() -> {
                vendedorLogado = vendedor; compradorLogado = null;
                recarregarDados(); navegar(criarTelaVendedor());
            });
        }

        private void entrarNoCatalogo(Comprador comprador) {
            entrando = true;
            javafx.application.Platform.runLater(() -> {
                compradorLogado = comprador; vendedorLogado = null;
                recarregarDados(); navegar(criarTelaComprador());
            });
        }

        public void voltar() { javafx.application.Platform.runLater(() -> navegar(telaInicial)); }
    }

    private void navegar(javafx.scene.Parent tela) { janelaPrincipal.getScene().setRoot(tela); }

    private CompradorPixel compradorPixel;

    private Parent criarTelaComprador() {
        if (compradorPixel == null) {
            compradorPixel = new CompradorPixel(compradorLogado.getNome(), listaLivros, this::editarPerfil,
                    () -> abrirDiscorde(null), () -> {
                        compradorLogado = null; compradorPixel = null; navegar(telaInicial);
                    });
        }
        return compradorPixel.tela();
    }

    private Parent criarTelaVendedor() {
        var cabecalho = new FlowPane(8, 8, acao("Prosa Discorde", () -> abrirDiscorde(null)),
                acao("Perfil da loja", this::editarPerfil), acao("Sair", () -> {
                    vendedorLogado = null; navegar(telaInicial);
                }));
        var nome = new TextField(); nome.setPromptText("Título");
        var autor = new TextField(); autor.setPromptText("Autor");
        var categoria = new TextField(); categoria.setPromptText("Categoria");
        var preco = new TextField(); preco.setPromptText("Preço");
        var estoque = new TextField("1"); estoque.setPromptText("Estoque");
        var aviso = new Label(); aviso.setWrapText(true);
        var lista = new VBox(10);
        Runnable carregar = () -> {
            lista.getChildren().clear();
            try {
                for (var livro : DatabaseHelper.consultarLivros(vendedorLogado.getId())) {
                    var precoOferta = new TextField(String.valueOf(livro.getPreco()));
                    var estoqueOferta = new TextField(String.valueOf(livro.getEstoque()));
                    var acoes = new FlowPane(8, 8, acao("Salvar oferta", () -> {
                        try {
                            var p = moedaOferta(precoOferta.getText()); var n = estoqueOferta(estoqueOferta.getText());
                            aviso.setText(DatabaseHelper.editarOferta(livro.getIdLivro(), vendedorLogado.getId(), p, n)
                                    ? "Oferta salva." : "Oferta não encontrada.");
                        } catch (IllegalArgumentException | java.sql.SQLException e) { aviso.setText("Confira o preço e o estoque."); }
                    }), acao("Discussão do livro", () -> {
                        try { abrirDiscorde(ProsaDiscorde.doLivro(livro.getIdLivro())); }
                        catch (java.sql.SQLException e) { aviso.setText("Grupo indisponível."); }
                    }));
                    lista.getChildren().add(new VBox(6, titulo(livro.getTitulo()), new Label(livro.getAutor() + " · " + livro.getCategoria()),
                            new Label("Preço"), precoOferta, new Label("Estoque"), estoqueOferta, acoes));
                }
                if (lista.getChildren().isEmpty()) lista.getChildren().add(new Label("Nenhum livro cadastrado."));
            } catch (java.sql.SQLException e) { aviso.setText("Não foi possível consultar as ofertas."); }
        };
        var formulario = new VBox(8, nome, autor, categoria, preco, estoque, acao("Cadastrar livro", () -> {
            String t = nome.getText().strip(), a = autor.getText().strip(), c = categoria.getText().strip();
            if (t.isEmpty() || a.isEmpty() || t.length() > 150 || a.length() > 100 || c.length() > 100) {
                aviso.setText("Confira título, autor e categoria."); return;
            }
            try {
                var livro = new Livro(t, a, c.isEmpty() ? "Outros" : c, moedaOferta(preco.getText()), estoqueOferta(estoque.getText()),
                        vendedorLogado.getId(), vendedorLogado.getNome());
                if (DatabaseHelper.salvarLivro(livro) == null) { aviso.setText("Livro não cadastrado."); return; }
                aviso.setText("Livro cadastrado.");
                for (var campo : new TextField[]{nome, autor, categoria, preco}) campo.clear();
                estoque.setText("1"); carregar.run();
            } catch (IllegalArgumentException e) { aviso.setText("Confira o preço e o estoque."); }
        }));
        var cadastrar = new TitledPane("Cadastrar livro", formulario); cadastrar.setExpanded(false);
        carregar.run();
        return pagina(new VBox(12, titulo(vendedorLogado.getNome()), cabecalho, cadastrar, aviso, titulo("Minhas ofertas"), lista), false);
    }

    private static int estoqueOferta(String s) {
        int n = Integer.parseInt(s.strip());
        if (n < 0) throw new IllegalArgumentException();
        return n;
    }

    private static double moedaOferta(String s) {
        String valor = s.strip().replace(',', '.');
        if (!valor.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException();
        return Double.parseDouble(valor);
    }

    private ScrollPane pagina(VBox conteudo, boolean compacta) {
        conteudo.getStyleClass().add("pagina");
        conteudo.setMinWidth(0);
        if (compacta) conteudo.setMaxWidth(540);
        StackPane pagina = new StackPane(conteudo);
        StackPane.setAlignment(conteudo, Pos.TOP_CENTER);
        ScrollPane scroll = new ScrollPane(pagina);
        scroll.getStyleClass().add("rolagem-pagina");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }

    private Label titulo(String texto) {
        Label rotulo = new Label(texto);
        rotulo.setWrapText(true);
        rotulo.getStyleClass().add("titulo");
        return rotulo;
    }

    private void abrirDiscorde(ProsaDiscorde.Grupo grupo) {
        boolean loja = vendedorLogado != null;
        var eu = loja ? new Comunidade.Pessoa(true, Integer.parseInt(vendedorLogado.getId()), vendedorLogado.getNome())
                : new Comunidade.Pessoa(false, compradorLogado.getId(), compradorLogado.getNome());
        var painelAnterior = janelaPrincipal.getScene().getRoot();
        var tela = new TelaComunidade(eu, janelaPrincipal,
                () -> navegar(loja ? painelAnterior : criarTelaComprador()), this::painelLivro);
        navegar(tela.criar(grupo));
    }

    private Button acao(String texto, Runnable tarefa) {
        Button botao = new Button(texto);
        botao.setOnAction(e -> tarefa.run());
        return botao;
    }

    private void editarPerfil() {
        boolean loja = vendedorLogado != null;
        int id = loja ? Integer.parseInt(vendedorLogado.getId()) : compradorLogado.getId();
        String nome = loja ? vendedorLogado.getNome() : compradorLogado.getNome();
        PerfilLoja.Perfil perfil;
        try { perfil = PerfilLoja.carregar(id, loja); }
        catch (java.sql.SQLException e) { exibirAlerta("Perfil indisponível", "Não foi possível abrir o perfil."); return; }
        var dialogo = new Dialog<ButtonType>();
        dialogo.initOwner(janelaPrincipal);
        dialogo.setTitle("Meu perfil");
        dialogo.setResizable(true);
        var foto = new java.util.concurrent.atomic.AtomicReference<byte[]>(perfil.foto());
        var imagem = new javafx.scene.image.ImageView();
        imagem.setFitWidth(96); imagem.setFitHeight(96); imagem.setPreserveRatio(true);
        Runnable atualizar = () -> imagem.setImage(foto.get() == null ? null : new javafx.scene.image.Image(new java.io.ByteArrayInputStream(foto.get())));
        atualizar.run();
        Label estado = new Label();
        estado.setWrapText(true);
        Button escolher = acao("Escolher foto", () -> {
            var seletor = new javafx.stage.FileChooser();
            seletor.setTitle("Escolha uma imagem sem dados pessoais");
            seletor.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("JPEG ou PNG", "*.jpg", "*.jpeg", "*.png"));
            var arquivo = seletor.showOpenDialog(dialogo.getDialogPane().getScene().getWindow());
            if (arquivo == null) return;
            try { foto.set(FotoLivro.preparar(arquivo)); atualizar.run(); estado.setText(""); }
            catch (java.io.IOException e) { estado.setText("Escolha uma imagem JPEG ou PNG de até 2 MB."); }
        });
        var favoritos = new TextArea(perfil.favoritos());
        favoritos.setPromptText("Um título por linha. Podem ser livros de fora da loja.");
        favoritos.setWrapText(true); favoritos.setPrefRowCount(5);
        var salvar = new ButtonType("Salvar perfil", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(salvar, ButtonType.CANCEL);
        var painel = new VBox(8, titulo(nome), imagem, new FlowPane(8, 8, escolher,
                acao("Remover foto", () -> { foto.set(null); atualizar.run(); })), new Label("Meus livros favoritos"), favoritos, estado);
        painel.getChildren().add(1, new Label("Foto e favoritos ficam visíveis na comunidade."));
        if (!loja) painel.getChildren().add(acao("Pagamento e CEP", this::editarPreferencia));
        dialogo.getDialogPane().setContent(painel);
        dialogo.getDialogPane().lookupButton(salvar).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            try { PerfilLoja.salvar(id, loja, new PerfilLoja.Perfil(favoritos.getText().strip(), foto.get())); }
            catch (IllegalArgumentException ex) { estado.setText("Use até 2.000 caracteres para os favoritos."); e.consume(); }
            catch (java.sql.SQLException ex) { estado.setText("Não foi possível salvar seu perfil."); e.consume(); }
        });
        dialogo.showAndWait();
    }

    private void abrirLista(PerfilLoja.Lista tipo) {
        boolean carrinho = tipo == PerfilLoja.Lista.CARRINHO;
        int cliente = compradorLogado.getId();
        String nome = carrinho ? "Meu carrinho" : "Produtos curtidos";
        VBox itens = new VBox(10);
        Runnable atualizar = new Runnable() {
            @Override public void run() {
                itens.getChildren().clear();
                try {
                    var ids = PerfilLoja.itens(cliente, tipo);
                    for (Livro livro : listaLivros) if (ids.contains(livro.getIdLivro())) {
                        Label info = new Label(livro.getAutor() + " · " + livro.getVendedorNome()
                                + " · " + PagamentoSimulado.valor(java.math.BigDecimal.valueOf(livro.getPreco())));
                        info.setWrapText(true);
                        Button comprar = acao(livro.getEstoque() > 0 ? "Comprar este livro" : "Esgotado", () -> comprarLivro(livro));
                        comprar.setDisable(livro.getEstoque() <= 0);
                        Button remover = acao("Remover", () -> {
                            try { PerfilLoja.definir(cliente, livro.getIdLivro(), tipo, false); run(); }
                            catch (java.sql.SQLException e) { exibirAlerta("Item não removido", "Tente novamente."); }
                        });
                        VBox linha = new VBox(6, titulo(livro.getTitulo()), info, new FlowPane(8, 8, comprar, remover));
                        linha.getStyleClass().add("card-produto");
                        itens.getChildren().add(linha);
                    }
                    if (itens.getChildren().isEmpty()) itens.getChildren().add(new Label("Nenhum produto nesta lista ainda."));
                } catch (java.sql.SQLException e) { itens.getChildren().add(new Label("Não foi possível consultar a lista.")); }
            }
        };
        recarregarDados();
        atualizar.run();
        var painel = new VBox(12, titulo(nome), acao("Voltar ao catálogo", () -> navegar(criarTelaComprador())), itens);
        if (carrinho) painel.getChildren().add(2, new Label("Nesta versão, cada livro é pago separadamente."));
        navegar(pagina(painel, false));
    }

    private void mostrarJornada() {
        try {
            var progresso = JornadaLeitor.progresso(compradorLogado.getId());
            exibirAlerta("Minha jornada", progresso.resumo()
                    + "\n\nConta até um comentário de 20 caracteres ou mais por grupo por dia. O cupom do nível é aplicado automaticamente.");
        } catch (java.sql.SQLException e) { exibirAlerta("Jornada indisponível", "Confira a conexão com o banco."); }
    }

    private void editarPreferencia() {
        try { configurarEntrega(JornadaLeitor.preferencia(compradorLogado.getId())); }
        catch (java.sql.SQLException e) { exibirAlerta("Preferência indisponível", "Confira a conexão com o banco."); }
    }

    private JornadaLeitor.Preferencia configurarEntrega(JornadaLeitor.Preferencia anterior) {
        var dialogo = new Dialog<ButtonType>();
        dialogo.initOwner(janelaPrincipal);
        dialogo.setTitle("Pagamento e entrega de teste");
        var metodo = new ComboBox<JornadaLeitor.Metodo>();
        metodo.getItems().setAll(JornadaLeitor.Metodo.values());
        metodo.setValue(anterior == null ? JornadaLeitor.Metodo.PIX : anterior.metodo());
        var cep = new TextField(anterior == null ? "00000-000" : anterior.cep());
        var aviso = new Label("Use um CEP fictício. Não informe número de cartão, chave Pix ou endereço real.");
        aviso.setWrapText(true);
        aviso.setPrefWidth(310);
        var erro = new Label();
        erro.setWrapText(true);
        var salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(salvar, ButtonType.CANCEL);
        dialogo.getDialogPane().setContent(new VBox(8, aviso, new Label("Forma de pagamento"), metodo, new Label("CEP de teste"), cep, erro));
        var resultado = new java.util.concurrent.atomic.AtomicReference<JornadaLeitor.Preferencia>();
        dialogo.getDialogPane().lookupButton(salvar).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            String valor = cep.getText().strip();
            if (!valor.matches("[0-9]{5}-?[0-9]{3}")) { erro.setText("Digite um CEP com 8 dígitos."); e.consume(); return; }
            var pref = new JornadaLeitor.Preferencia(metodo.getValue(), valor.replace("-", ""));
            try { JornadaLeitor.salvarPreferencia(compradorLogado.getId(), pref); resultado.set(pref); }
            catch (java.sql.SQLException ex) { erro.setText("Não foi possível salvar a preferência."); e.consume(); }
        });
        return dialogo.showAndWait().orElse(ButtonType.CANCEL) == salvar ? resultado.get() : null;
    }

    private void mostrarPedidos() {
        int cliente = compradorLogado.getId();
        Stage janela = new Stage();
        janela.initOwner(janelaPrincipal);
        janela.initModality(javafx.stage.Modality.WINDOW_MODAL);
        janela.setTitle("Meus pedidos");
        ListView<JornadaLeitor.Pedido> lista = new ListView<>();
        lista.setPrefHeight(200);
        lista.setPlaceholder(new Label("Nenhum pedido simulado ainda."));
        Label detalhes = new Label();
        detalhes.setWrapText(true);
        Button avancar = new Button("Avançar entrega simulada");
        Button grupo = new Button("Abrir chat para postar foto");
        Runnable atualizar = () -> {
            var atual = lista.getSelectionModel().getSelectedItem();
            try {
                lista.getItems().setAll(JornadaLeitor.pedidos(cliente));
                for (var pedido : lista.getItems()) if (atual != null && pedido.id() == atual.id()) {
                    lista.getSelectionModel().select(pedido); return;
                }
                lista.getSelectionModel().selectFirst();
            } catch (java.sql.SQLException e) { detalhes.setText("Não foi possível consultar os pedidos."); }
        };
        java.util.function.Consumer<JornadaLeitor.Pedido> mostrar = pedido -> {
            avancar.setDisable(pedido == null || pedido.etapa() == 2);
            grupo.setDisable(pedido == null || pedido.etapa() != 2 || pedido.grupo() == 0);
            detalhes.setText(pedido == null ? "" : pedido.status() + " · " + PagamentoSimulado.valor(pedido.total())
                    + "\n" + pedido.metodo() + " · CEP de teste: " + pedido.cep());
        };
        mostrar.accept(null);
        lista.getSelectionModel().selectedItemProperty().addListener((o, antes, atual) -> mostrar.accept(atual));
        avancar.setOnAction(e -> {
            var pedido = lista.getSelectionModel().getSelectedItem();
            try { JornadaLeitor.avancar(cliente, pedido); atualizar.run(); }
            catch (java.sql.SQLException ex) { detalhes.setText("Não foi possível atualizar a entrega."); }
        });
        grupo.setOnAction(e -> {
            try {
                var destino = ProsaDiscorde.peloId(lista.getSelectionModel().getSelectedItem().grupo());
                janela.close(); abrirConversa(destino);
            } catch (java.sql.SQLException ex) { detalhes.setText("Não foi possível abrir o grupo."); }
        });
        atualizar.run();
        Scene cena = new Scene(pagina(new VBox(10, titulo("Meus pedidos"), new Label("Rastreio fictício — nada será enviado."),
                lista, detalhes, new FlowPane(8, 8, avancar, grupo)), false), 510, 390);
        carregarCss(cena);
        janela.setScene(cena); janela.show();
    }

    private void abrirConversa(ProsaDiscorde.Grupo grupo) { abrirDiscorde(grupo); }

    private Region painelLivro(ProsaDiscorde.Grupo grupo) {
        boolean vendedor = vendedorLogado != null;
        int leitor = vendedor ? Integer.parseInt(vendedorLogado.getId()) : compradorLogado.getId();
        ListView<ProsaDiscorde.Mensagem> historico = new ListView<>();
        historico.setPlaceholder(new Label("Nenhum comentário ainda."));
        historico.setCellFactory(lista -> new ListCell<>() {
            @Override protected void updateItem(ProsaDiscorde.Mensagem item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(null);
                if (vazio || item == null) { setGraphic(null); return; }
                Label nome = titulo(item.nome());
                FlowPane cabecalho = new FlowPane(8, 4);
                cabecalho.getChildren().add(nome);
                if (item.vendedorDaObra()) {
                    Label tag = new Label("VENDEDOR DESTE LIVRO");
                    tag.getStyleClass().add("tag-vendedor");
                    cabecalho.getChildren().add(tag);
                }
                Label corpo = new Label(item.texto());
                corpo.setWrapText(true);
                VBox mensagem = new VBox(4, cabecalho, new Label(item.data()), corpo);
                mensagem.prefWidthProperty().bind(lista.widthProperty().subtract(42));
                if (item.foto() != 0) mensagem.getChildren().add(acao("Ver foto", () -> verFoto(item.foto(), grupo.id())));
                setGraphic(mensagem);
            }
        });
        Label estado = new Label("Carregando conversa…");
        var leitura = new javafx.concurrent.ScheduledService<java.util.List<ProsaDiscorde.Mensagem>>() {
            @Override protected javafx.concurrent.Task<java.util.List<ProsaDiscorde.Mensagem>> createTask() {
                return new javafx.concurrent.Task<>() {
                    @Override protected java.util.List<ProsaDiscorde.Mensagem> call() throws Exception {
                        return ProsaDiscorde.ler(grupo.id());
                    }
                };
            }
        };
        leitura.setPeriod(javafx.util.Duration.seconds(5));
        leitura.setRestartOnFailure(true);
        leitura.setOnFailed(e -> estado.setText("Sem conexão. Tentando novamente…"));
        leitura.setOnSucceeded(e -> {
            estado.setText("Até 100 mensagens recentes · atualização automática");
            if (!historico.getItems().equals(leitura.getValue())) {
                historico.getItems().setAll(leitura.getValue());
                if (!historico.getItems().isEmpty()) historico.scrollTo(historico.getItems().size() - 1);
            }
        });
        TextField campo = new TextField();
        campo.setPromptText("Deixe sua opinião (até 1.000 caracteres)");
        var anexo = new java.util.concurrent.atomic.AtomicReference<byte[]>();
        Label nomeAnexo = new Label();
        nomeAnexo.setWrapText(true);
        Button limpar = acao("Remover foto", () -> { anexo.set(null); nomeAnexo.setText(""); });
        Button anexar = acao("Anexar foto", () -> {
            try (var c = DatabaseHelper.conectar()) {
                if (!JornadaLeitor.podePostarFoto(c, leitor, grupo.id())) {
                    nomeAnexo.setText("Depois que o pedido desta obra estiver entregue, você poderá anexar uma foto.");
                    return;
                }
                var seletor = new javafx.stage.FileChooser();
                seletor.setTitle("Foto do livro — evite rostos, etiquetas e dados pessoais");
                seletor.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Fotos JPEG ou PNG", "*.jpg", "*.jpeg", "*.png"));
                var arquivo = seletor.showOpenDialog(janelaPrincipal);
                if (arquivo != null) {
                    anexo.set(FotoLivro.preparar(arquivo));
                    nomeAnexo.setText("Foto pronta para postar. Escreva um comentário sobre a obra.");
                }
            } catch (java.io.IOException | java.sql.SQLException erro) {
                anexo.set(null); nomeAnexo.setText("Não foi possível anexar. Escolha uma foto JPEG ou PNG de até 2 MB.");
            }
        });
        anexar.disableProperty().bind(campo.disabledProperty());
        limpar.disableProperty().bind(campo.disabledProperty());
        Button enviar = new Button("Enviar");
        enviar.disableProperty().bind(campo.disabledProperty().or(campo.textProperty().length().greaterThan(1000))
                .or(javafx.beans.binding.Bindings.createBooleanBinding(() -> campo.getText().isBlank(), campo.textProperty())));
        enviar.setDefaultButton(true);
        enviar.setOnAction(e -> {
            String texto = campo.getText().strip();
            byte[] foto = anexo.get();
            campo.setDisable(true);
            var envio = new javafx.concurrent.Task<Void>() {
                @Override protected Void call() throws Exception {
                    ProsaDiscorde.enviar(grupo.id(), leitor, vendedor, texto, foto);
                    return null;
                }
            };
            envio.setOnSucceeded(ok -> {
                anexo.set(null); nomeAnexo.setText("");
                campo.clear(); campo.setDisable(false);
                if (historico.getScene() != null) { leitura.restart(); campo.requestFocus(); }
            });
            envio.setOnFailed(erro -> {
                campo.setDisable(false);
                if (historico.getScene() != null) exibirAlerta("Mensagem não enviada", "Verifique o MySQL e tente novamente.");
            });
            Thread worker = new Thread(envio, "enviar-comentario");
            worker.setDaemon(true);
            worker.start();
        });
        HBox editor = new HBox(8, campo, enviar);
        HBox.setHgrow(campo, Priority.ALWAYS);
        campo.setMinWidth(0);
        estado.setWrapText(true);
        VBox layout = new VBox(10, historico, estado, editor);
        if (!vendedor) layout.getChildren().addAll(new FlowPane(8, 4, anexar, limpar), nomeAnexo);
        layout.getStyleClass().add("discord-conversa");
        historico.getStyleClass().add("discord-mensagens");
        VBox.setVgrow(historico, Priority.ALWAYS);
        layout.sceneProperty().addListener((o, antes, atual) -> {
            if (atual == null) leitura.cancel(); else leitura.restart();
        });
        return layout;
    }

    private void verFoto(long foto, long grupo) {
        try {
            byte[] dados = ProsaDiscorde.foto(foto, grupo);
            if (dados == null) return;
            var imagem = new javafx.scene.image.ImageView(new javafx.scene.image.Image(new java.io.ByteArrayInputStream(dados)));
            imagem.setFitWidth(380); imagem.setFitHeight(380); imagem.setPreserveRatio(true);
            var dialogo = new Dialog<ButtonType>();
            dialogo.initOwner(janelaPrincipal);
            dialogo.setTitle("Foto do livro");
            dialogo.getDialogPane().setContent(imagem);
            dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialogo.showAndWait();
        } catch (java.sql.SQLException erro) { exibirAlerta("Foto indisponível", "Não foi possível carregar a foto."); }
    }

    private void comprarLivro(Livro livro) {
        JornadaLeitor.Cotacao cotacao;
        try {
            int cliente = compradorLogado.getId();
            var destino = JornadaLeitor.preferencia(cliente);
            if (destino == null) destino = configurarEntrega(null);
            if (destino == null) return;
            cotacao = new JornadaLeitor.Cotacao(java.math.BigDecimal.valueOf(livro.getPreco()),
                    JornadaLeitor.progresso(cliente).nivel().desconto, destino);
        } catch (java.sql.SQLException e) { exibirAlerta("Checkout indisponível", "Não foi possível consultar seu desconto e CEP."); return; }
        Stage checkout = new Stage();
        checkout.initOwner(janelaPrincipal);
        checkout.initModality(javafx.stage.Modality.WINDOW_MODAL);
        checkout.setTitle("Pagamento simulado");
        VBox painel = new VBox(10);
        Scene cena = new Scene(pagina(painel, true), 440, 520);
        carregarCss(cena);
        checkout.setScene(cena);
        checkout.setMinWidth(300);
        checkout.setMinHeight(250);
        Label detalhes = new Label(livro.getTitulo() + "\n" + livro.getAutor() + "\nLoja: " + livro.getVendedorNome()
                + "\nSubtotal: " + PagamentoSimulado.valor(cotacao.subtotal()) + " · Cupom: " + cotacao.desconto() + "%"
                + "\nTotal: " + PagamentoSimulado.valor(cotacao.total()) + " · " + cotacao.destino().metodo());
        detalhes.setWrapText(true);
        try {
            var pagamento = new PagamentoSimulado(livro, compradorLogado.getId(), cotacao, pedido -> javafx.application.Platform.runLater(() -> {
                recarregarDados();
                if (compradorLogado != null) navegar(criarTelaComprador());
                if (!checkout.isShowing()) return;
                checkout.setTitle("Compra simulada confirmada");
                Button fechar = new Button("Voltar ao catálogo");
                fechar.setOnAction(e -> checkout.close());
                painel.getChildren().setAll(titulo("Obrigado pela compra!"), detalhes,
                        new Label("Pedido simulado nº " + pedido + " · 1 unidade"),
                        acao("Acompanhar pedido", () -> { checkout.close(); mostrarPedidos(); }), fechar);
            }));
            checkout.setOnHidden(e -> pagamento.close());
            javafx.scene.image.ImageView qr;
            try { qr = new javafx.scene.image.ImageView(pagamento.qr()); }
            catch (com.google.zxing.WriterException e) { pagamento.close(); throw e; }
            Label aviso = new Label(pagamento.aceitaCelular()
                    ? "Escaneie na mesma rede Wi-Fi e confirme no navegador. O código expira em 5 minutos."
                    : "Sem rede local detectada. Use o botão para testar neste computador.");
            aviso.setWrapText(true);
            Button abrir = new Button("Abrir simulação no navegador");
            abrir.setOnAction(e -> getHostServices().showDocument(pagamento.url()));
            painel.getChildren().addAll(titulo("Pagamento simulado"), detalhes, aviso, qr, abrir);
            checkout.show();
        } catch (java.io.IOException | com.google.zxing.WriterException e) {
            exibirAlerta("Checkout indisponível", "Não foi possível abrir a simulação de pagamento.");
        }
    }

    private void carregarCss(Scene cena) {
        URL css = getClass().getResource("style.css");
        if (css != null) cena.getStylesheets().add(css.toExternalForm());
        var fonte = getClass().getResource("visual/PressStart2P-Regular.ttf");
        if (fonte != null) javafx.scene.text.Font.loadFont(fonte.toExternalForm(), 12);
    }

    private void exibirAlerta(String titulo, String mensagem) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}