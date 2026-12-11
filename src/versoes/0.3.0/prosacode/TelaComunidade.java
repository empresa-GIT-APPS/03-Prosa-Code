package prosacode;

import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.sql.SQLException;
import java.util.function.Consumer;
import java.util.function.Function;

final class TelaComunidade {
    private final Comunidade.Pessoa eu;
    private final Window janela;
    private final Runnable voltar;
    private final Function<ProsaDiscorde.Grupo, Region> abrirLivro;
    private final VBox trilho = new VBox(12), pessoasPainel = new VBox(10);
    private final StackPane conversa = new StackPane();
    private final HBox corpo = new HBox();
    private final BorderPane raiz = new BorderPane();
    private final ListView<Comunidade.Pessoa> pessoas = new ListView<>();
    private final TextField busca = new TextField();
    private boolean emConversa;
    private final Label aviso = new Label();
    private final ListView<Comunidade.Sala> privadas = new ListView<>(), clas = new ListView<>();

    TelaComunidade(Comunidade.Pessoa eu, Window janela, Runnable voltar, Function<ProsaDiscorde.Grupo, Region> abrirLivro) {
        this.eu=eu; this.janela=janela; this.voltar=voltar; this.abrirLivro=abrirLivro;
    }

    Parent criar(ProsaDiscorde.Grupo inicial) {
        var titulo = rotulo("PROSA DISCORDE", "discord-titulo");
        var topo = new FlowPane(10, 7, botao("Voltar", voltar), titulo,
                botao("Atualizar", this::atualizar), botao("Tema", () -> {
                    if (!raiz.getStyleClass().remove("discord-escuro")) raiz.getStyleClass().add("discord-escuro");
                }));
        topo.getStyleClass().add("discord-topo");
        trilho.getStyleClass().add("discord-trilho");
        trilho.setAlignment(javafx.geometry.Pos.TOP_CENTER);
        var barra = new ScrollPane(trilho);
        barra.setFitToWidth(true);
        barra.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        barra.getStyleClass().add("discord-barra");
        barra.setMinWidth(76); barra.setPrefWidth(86); barra.setMaxWidth(86);
        pessoasPainel.getStyleClass().add("discord-pessoas");
        pessoasPainel.setMinWidth(0);
        pessoasPainel.setPrefWidth(245);
        conversa.getStyleClass().add("discord-area");
        conversa.setMinWidth(0);
        HBox.setHgrow(conversa, Priority.ALWAYS);
        aviso.setWrapText(true);
        aviso.getStyleClass().add("discord-aviso");
        raiz.getStyleClass().add("pixel-comunidade");
        raiz.setTop(topo); raiz.setCenter(corpo); raiz.setBottom(aviso);
        corpo.getChildren().addAll(barra, pessoasPainel, conversa);
        raiz.widthProperty().addListener((o,a,b) -> ajustar());
        mostrarPessoas();
        voltarLista();
        atualizar();
        if (inicial != null) abrirGrupo(inicial);
        return raiz;
    }

    private void ajustar() {
        boolean estreita = raiz.getWidth() < 760;
        pessoasPainel.setVisible(!estreita || !emConversa);
        pessoasPainel.setManaged(pessoasPainel.isVisible());
        HBox.setHgrow(pessoasPainel, estreita ? Priority.ALWAYS : Priority.NEVER);
        conversa.setVisible(!estreita || emConversa);
        conversa.setManaged(conversa.isVisible());
    }
    private void voltarLista() {
        emConversa = false;
        var mensagem = rotulo("ESCOLHA UMA PESSOA OU UM GRUPO\nPARA COMEÇAR A CONVERSAR", "discord-vazio");
        mensagem.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        conversa.getChildren().setAll(mensagem);
        ajustar();
    }
    private void mostrarPessoas() {
        busca.setPromptText("Buscar por nome");
        Runnable pesquisar = () -> tentar(() -> pessoas.getItems().setAll(Comunidade.pessoas(eu, busca.getText())));
        busca.setOnAction(e -> pesquisar.run()); pesquisar.run();
        pessoas.setCellFactory(lista -> new ListCell<>() {
            @Override protected void updateItem(Comunidade.Pessoa pessoa, boolean vazio) {
                super.updateItem(pessoa,vazio); setText(null);
                if (vazio || pessoa == null) { setGraphic(null); return; }
                var avatar = rotulo(sigla(pessoa.nome()),"discord-avatar");
                var nome = rotulo(pessoa.toString(),"discord-contato");
                var linha = new HBox(8,avatar,nome);
                linha.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                setGraphic(linha);
            }
        });
        pessoas.setOnMouseClicked(e -> {
            var selecionada = pessoas.getSelectionModel().getSelectedItem();
            if (e.getClickCount() == 2 && selecionada != null) conversar(selecionada);
        });
        lateral("PESSOAS", pessoas, busca, new FlowPane(6,7, botao("Buscar", pesquisar),
                selecionar("Ver perfil",pessoas,this::perfil), selecionar("Conversar",pessoas,this::conversar)));
    }
    private void lateral(String titulo, Region lista, Region... controles) {
        pessoasPainel.getChildren().setAll(rotulo(titulo,"discord-titulo"), lista);
        pessoasPainel.getChildren().addAll(controles);
        lista.getStyleClass().add("discord-lista");
        VBox.setVgrow(lista, Priority.ALWAYS);
    }
    private void exibir(String titulo, Region painel) {
        var topo = new FlowPane(8,7,botao("Voltar à lista",this::voltarLista),rotulo(titulo,"discord-titulo"));
        topo.getStyleClass().add("discord-topo");
        painel.setMinWidth(0);
        var bloco = new VBox(topo, painel);
        VBox.setVgrow(painel,Priority.ALWAYS);
        conversa.getChildren().setAll(bloco);
        emConversa = true; ajustar();
    }
    private void abrirGrupo(ProsaDiscorde.Grupo grupo) {
        exibir(grupo.toString(), abrirLivro.apply(grupo));
    }
    private Label rotulo(String texto, String estilo) {
        var r = new Label(texto); r.setWrapText(true); r.getStyleClass().add(estilo); return r;
    }
    private Button icone(String sigla,String nome,Runnable acao) {
        var b = botao(sigla,acao); b.getStyleClass().add("discord-icone");
        b.setAccessibleText(nome); b.setTooltip(new Tooltip(nome)); return b;
    }
    private String sigla(String texto) {
        var limpo=texto.strip();
        return limpo.isEmpty()? "?" : limpo.substring(0,limpo.offsetByCodePoints(0,Math.min(2,limpo.codePointCount(0,limpo.length())))).toUpperCase(java.util.Locale.ROOT);
    }

    private FlowPane acoesSalas(ListView<Comunidade.Sala> lista, boolean cla) {
        lista.setPlaceholder(new Label(cla ? "Nenhum clã ou convite." : "Nenhuma conversa ou convite."));
        var abrir = selecionar("Abrir",lista,this::chat);
        var aceitar = selecionar("Aceitar convite",lista,s -> responder(s,true));
        var recusar = selecionar("Recusar",lista,s -> responder(s,false));
        var painel = new FlowPane(8,8,abrir,aceitar,recusar);
        if (cla) painel.getChildren().addAll(botao("Criar clã",this::criarCla), selecionar("Convidar membro",lista,this::convidar));
        return painel;
    }

    private void atualizar() {
        tentar(() -> {
            var salas = Comunidade.salas(eu);
            atualizarLista(privadas, salas.stream().filter(s -> !s.cla()).toList());
            atualizarLista(clas, salas.stream().filter(Comunidade.Sala::cla).toList());
            trilho.getChildren().setAll(rotulo("GRUPOS","discord-mini"), icone("P","Pessoas",() -> { mostrarPessoas(); voltarLista(); }));
            for (var g : ProsaDiscorde.grupos()) trilho.getChildren().add(icone(sigla(g.titulo()),g.toString(),() -> abrirGrupo(g)));
            trilho.getChildren().addAll(rotulo("CLÃS","discord-mini"), icone("+","Criar clã",this::criarCla),
                    icone("CL","Clãs e convites",() -> { lateral("CLÃS",clas,acoesSalas(clas,true)); voltarLista(); }),
                    icone("DM","Conversas privadas",() -> { lateral("CONVERSAS",privadas,acoesSalas(privadas,false)); voltarLista(); }));
            for (var cla : clas.getItems()) if (!cla.convite()) trilho.getChildren().add(icone(sigla(cla.titulo()),cla.titulo(),() -> chat(cla)));
        });
    }

    private void atualizarLista(ListView<Comunidade.Sala> lista, java.util.List<Comunidade.Sala> itens) {
        var selecionada = lista.getSelectionModel().getSelectedItem(); lista.getItems().setAll(itens);
        if (selecionada != null) itens.stream().filter(s -> s.id()==selecionada.id()).findFirst().ifPresent(lista.getSelectionModel()::select);
    }

    private void perfil(Comunidade.Pessoa pessoa) {
        tentar(() -> {
            var dados=PerfilLoja.carregar(pessoa.id(),pessoa.loja());
            var d=new Dialog<ButtonType>(); d.initOwner(janela); d.setTitle("Perfil · "+pessoa);
            var imagem=new javafx.scene.image.ImageView();
            if (dados.foto()!=null) imagem.setImage(new javafx.scene.image.Image(new java.io.ByteArrayInputStream(dados.foto())));
            imagem.setFitWidth(96); imagem.setFitHeight(96); imagem.setPreserveRatio(true);
            var livros=new TextArea(dados.favoritos().isBlank()? "Nenhum livro favorito informado.":dados.favoritos());
            livros.setEditable(false); livros.setWrapText(true); livros.setPrefRowCount(5);
            d.getDialogPane().setContent(new VBox(8,new Label(pessoa.toString()),imagem,new Label("Livros favoritos"),livros));
            var convite=new ButtonType("Convidar para conversar",ButtonBar.ButtonData.OK_DONE);
            d.getDialogPane().getButtonTypes().addAll(convite,ButtonType.CLOSE);
            if(d.showAndWait().orElse(ButtonType.CLOSE)==convite) conversar(pessoa);
        });
    }

    private void conversar(Comunidade.Pessoa pessoa) {
        tentar(() -> { long id=Comunidade.criar(eu,"",pessoa); atualizar(); lateral("CONVERSAS",privadas,acoesSalas(privadas,false));
            privadas.getItems().stream().filter(s -> s.id()==id).findFirst().ifPresent(s -> { privadas.getSelectionModel().select(s); if (!s.convite()) chat(s); });
            aviso.setText("Para trocar mensagens, o convite precisa ser aceito."); });
    }
    private void criarCla() {
        tentar(() -> {
            var d = new Dialog<ButtonType>(); d.initOwner(janela); d.setTitle("Criar clã");
            var nome = new TextField(); nome.setPromptText("Nome do clã");
            nome.setTextFormatter(new TextFormatter<>(mudanca -> mudanca.getControlNewText().length() <= 22 ? mudanca : null));
            var avatar = rotulo("?", "discord-avatar");
            nome.textProperty().addListener((o,a,n) -> avatar.setText(sigla(n)));
            var convites = new FlowPane(8,8);
            var contatos = new java.util.LinkedHashMap<Comunidade.Pessoa, ToggleButton>();
            for (var pessoa : Comunidade.pessoas(eu,"")) {
                var chip = new ToggleButton(pessoa.toString());
                contatos.put(pessoa,chip); convites.getChildren().add(chip);
            }
            var lista = new ScrollPane(convites); lista.setFitToWidth(true); lista.setPrefViewportHeight(140);
            lista.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            var criar = new ButtonType("Criar clã", ButtonBar.ButtonData.OK_DONE);
            d.getDialogPane().setContent(new VBox(10,avatar,nome,new Label("Convidar pessoas"),lista));
            d.getDialogPane().getButtonTypes().addAll(criar,ButtonType.CANCEL);
            d.getDialogPane().lookupButton(criar).disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                    () -> nome.getText().isBlank(),nome.textProperty()));
            if (d.showAndWait().orElse(ButtonType.CANCEL) != criar) return;
            long id = Comunidade.criar(eu,nome.getText().strip(),null);
            for (var entrada : contatos.entrySet()) if (entrada.getValue().isSelected()) Comunidade.convidar(eu,id,entrada.getKey());
            atualizar();
            clas.getItems().stream().filter(c -> c.id()==id).findFirst().ifPresent(this::chat);
            aviso.setText("CLÃ CRIADO!");
        });
    }
    private void convidar(Comunidade.Sala sala) {
        if(!sala.dono()) { aviso.setText("Só quem criou o clã pode convidar membros."); return; }
        tentar(() -> {
            var pessoas=Comunidade.pessoas(eu,"");
            if(pessoas.isEmpty()) { aviso.setText("Não há outros perfis para convidar."); return; }
            var d=new ChoiceDialog<>(pessoas.get(0),pessoas); d.initOwner(janela); d.setTitle("Convidar para o clã");
            d.setHeaderText(sala.titulo());
            var contato=d.showAndWait();
            if(contato.isPresent()) { Comunidade.convidar(eu,sala.id(),contato.get()); aviso.setText("Convite registrado."); }
        });
    }
    private void responder(Comunidade.Sala sala, boolean aceitar) {
        if(sala.convite()) tentar(() -> { Comunidade.responder(eu,sala.id(),aceitar); atualizar(); });
    }

    private void chat(Comunidade.Sala sala) {
        if(sala.convite()) { aviso.setText("Aceite o convite antes de abrir a conversa."); return; }
        var historico=new ListView<Comunidade.Recado>();
        historico.getStyleClass().add("discord-mensagens");
        historico.setPlaceholder(rotulo("DIGA OI PARA COMEÇAR", "discord-vazio"));
        historico.setCellFactory(l -> new ListCell<>() {
            @Override protected void updateItem(Comunidade.Recado item,boolean vazio) {
                super.updateItem(item,vazio); setText(null);
                if (vazio || item == null) { setGraphic(null); return; }
                var balao = new VBox(5, rotulo((item.minha()?"Você":item.autor())+" · "+item.data(),"discord-mini"),
                        rotulo(item.texto(),"discord-texto"));
                balao.getStyleClass().add(item.minha()?"discord-balao-meu":"discord-balao");
                balao.maxWidthProperty().bind(javafx.beans.binding.Bindings.max(100,l.widthProperty().multiply(.72)));
                var linha = new HBox(balao);
                linha.setAlignment(item.minha()?javafx.geometry.Pos.CENTER_RIGHT:javafx.geometry.Pos.CENTER_LEFT);
                setGraphic(linha);
            }
        });
        var campo=new TextField(); campo.setPromptText("Mensagem de até 1.000 caracteres"); campo.setMinWidth(0);
        var estado=new Label(); estado.setWrapText(true);
        Runnable recarregar=() -> {
            try {
                var registros=Comunidade.ler(eu,sala.id());
                if(!historico.getItems().equals(registros)) {
                    historico.getItems().setAll(registros);
                    if(!registros.isEmpty()) historico.scrollTo(registros.size()-1);
                }
            } catch(SQLException e) { estado.setText("Conversa indisponível."); }
        };
        Button enviar=botao("Enviar",() -> {
            String texto=campo.getText().strip();
            if(texto.isEmpty() || texto.length()>1000) { estado.setText("Escreva de 1 a 1.000 caracteres."); return; }
            try {
                if(Comunidade.enviar(eu,sala.id(),texto)) { campo.clear(); estado.setText(""); recarregar.run(); }
                else estado.setText("O convite ainda precisa ser aceito ou esta sala não está disponível.");
            } catch(SQLException e) { estado.setText("Não foi possível enviar."); }
        });
        campo.setOnAction(e -> enviar.fire()); HBox.setHgrow(campo,Priority.ALWAYS);
        var painel=new VBox(8,historico,new HBox(8,campo,enviar),estado);
        VBox.setVgrow(historico,Priority.ALWAYS);
        painel.getStyleClass().add("discord-conversa");
        var ciclo=new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(4),e -> recarregar.run()));
        ciclo.setCycleCount(javafx.animation.Animation.INDEFINITE);
        painel.sceneProperty().addListener((o,antes,atual) -> {
            if (atual == null) ciclo.stop(); else { recarregar.run(); ciclo.play(); }
        });
        exibir(sala.titulo(), painel);
    }

    private Button botao(String texto,Runnable tarefa) { var b=new Button(texto); b.setOnAction(e -> tarefa.run()); return b; }
    private <T> Button selecionar(String texto,ListView<T> lista,Consumer<T> tarefa) {
        var b=botao(texto,() -> tarefa.accept(lista.getSelectionModel().getSelectedItem()));
        b.disableProperty().bind(lista.getSelectionModel().selectedItemProperty().isNull()); return b;
    }
    private interface Consulta { void executar() throws SQLException; }
    private void tentar(Consulta tarefa) {
        try { aviso.setText(""); tarefa.executar(); }
        catch(SQLException e) { aviso.setText("Não foi possível concluir. Confira a conexão com o banco."); }
        catch(IllegalArgumentException e) { aviso.setText(e.getMessage()); }
    }
}
