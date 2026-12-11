package prosacode;

import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.IntConsumer;
import static prosacode.TelaLivraria.Livro;

/** Vitrine e carrinho de demonstração de Prosa Code – Comprador.html. */
final class CompradorPixel {
    private final StackPane raiz = new StackPane();
    private final FlowPane grade = new FlowPane(26,26), chips = new FlowPane(10,10);
    private final TextField busca = new TextField();
    private final ToggleButton filtroCurtidos = new ToggleButton();
    private final Button btnCarrinho = new Button();
    private final Label aviso = new Label();
    private final PauseTransition espera = new PauseTransition(Duration.millis(1500));
    private final Map<Integer,Integer> carrinho = new LinkedHashMap<>();
    private final Set<Integer> curtidas = new HashSet<>();
    private final List<Livro> livros;
    private final StackPane cortina = new StackPane();
    private final VBox gaveta = new VBox(), itens = new VBox(16), rodape = new VBox(10);
    private String categoria = "Todas";
    private boolean escuro;

    CompradorPixel(String nome,List<Livro> livros,Runnable perfil,Runnable chats,Runnable sair) {
        this.livros = livros;
        raiz.getStyleClass().addAll("pixel-vitrine","comprador-html");
        busca.setPromptText("Buscar por título, autor ou loja..."); busca.setMinWidth(0);
        busca.textProperty().addListener((o,a,b)->renderizar());
        HBox.setHgrow(busca,Priority.ALWAYS);
        var pesquisar = new HBox(8,icone("mag",18),busca); pesquisar.setAlignment(Pos.CENTER_LEFT);
        pesquisar.getStyleClass().add("html-busca");
        Button discord = botao("PROSA DISCORDE",chats); discord.setGraphic(icone("chat",20)); discord.getStyleClass().add("pixel-destaque");
        Button me = botao("MEU PERFIL",perfil); me.setGraphic(rotulo(iniciais(nome),"html-avatar"));
        filtroCurtidos.setOnAction(e->renderizar()); filtroCurtidos.setAccessibleText("Filtrar produtos curtidos");
        btnCarrinho.setOnAction(e->abrirCarrinho()); btnCarrinho.setAccessibleText("Abrir carrinho");
        Button exit=botao("",sair); exit.setGraphic(icone("exit",24)); exit.setAccessibleText("Sair"); exit.setTooltip(new Tooltip("Sair"));
        var acoes=new FlowPane(10,10,discord,me,filtroCurtidos,btnCarrinho,exit);
        var topo=new HBox(12,new VBox(10,pesquisar,acoes),luminaria());
        HBox.setHgrow(topo.getChildren().getFirst(),Priority.ALWAYS);
        topo.getStyleClass().add("html-topo");
        var titulo=rotulo("MARKETPLACE / BEM-VINDO(A), "+nome.toUpperCase(Locale.ROOT),"titulo"); titulo.setWrapText(true);
        grade.setPrefWrapLength(0); grade.setMinWidth(0); grade.setRowValignment(VPos.TOP);
        var vitrine=new VBox(18,titulo,chips,grade); vitrine.getStyleClass().add("html-vitrine"); vitrine.setMinWidth(0); vitrine.setMaxWidth(1400);
        var centro=new StackPane(vitrine); centro.setMinWidth(0); StackPane.setAlignment(vitrine,Pos.TOP_CENTER);
        var pagina=rolagem(centro); pagina.getStyleClass().add("html-rolagem");
        raiz.getChildren().add(new BorderPane(pagina,topo,null,null,null));
        prepararCarrinho();
        aviso.getStyleClass().add("html-toast"); aviso.setVisible(false); aviso.setMouseTransparent(true); aviso.setWrapText(true);
        StackPane.setAlignment(aviso,Pos.BOTTOM_CENTER); StackPane.setMargin(aviso,new Insets(12)); raiz.getChildren().add(aviso);
        espera.setOnFinished(e->{var fade=new FadeTransition(Duration.millis(220),aviso);fade.setToValue(0);fade.setOnFinished(x->{if(espera.getStatus()!=Animation.Status.RUNNING)aviso.setVisible(false);});fade.play();});
        raiz.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ESCAPE && cortina.isVisible()){cortina.setVisible(false);e.consume();}});
        montarChips(); renderizar();
    }
    Parent tela(){return raiz;}
    private void montarChips(){
        var nomes=new LinkedHashSet<String>(); nomes.add("Todas"); for(var l:livros)nomes.add(l.getCategoria());
        var grupo=new ToggleGroup();
        for(String nome:nomes){var b=new ToggleButton(nome.toUpperCase(Locale.ROOT)); b.setToggleGroup(grupo); b.setSelected(nome.equals(categoria));
            b.setOnAction(e->{b.setSelected(true);categoria=nome; renderizar();}); chips.getChildren().add(b);}
    }
    private void renderizar(){
        contador(filtroCurtidos,filtroCurtidos.isSelected()?"hf":"ho",curtidas.size()); contador(btnCarrinho,"cart",carrinho.values().stream().mapToInt(Integer::intValue).sum());
        String termo=busca.getText().strip().toLowerCase(Locale.ROOT); grade.getChildren().clear();
        for(var livro:livros){
            if ((!categoria.equals("Todas")&&!categoria.equals(livro.getCategoria())) || (filtroCurtidos.isSelected()&&!curtidas.contains(livro.getIdLivro())) ||
                    !(livro.getTitulo()+" "+livro.getAutor()+" "+livro.getVendedorNome()).toLowerCase(Locale.ROOT).contains(termo)) continue;
            VBox card=card(livro); card.prefWidthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(()->{
                double w=grade.getWidth(),gap=grade.getHgap(); int col=Math.max(1,(int)((w+gap)/(210+gap))); return w<=0?210:Math.floor((w-(col-1)*gap)/col);
            },grade.widthProperty())); card.setMinWidth(Region.USE_PREF_SIZE); card.setMaxWidth(Region.USE_PREF_SIZE); grade.getChildren().add(card);
        }
        if(grade.getChildren().isEmpty())grade.getChildren().add(rotulo("NENHUM LIVRO ENCONTRADO","titulo"));
    }
    private VBox card(Livro l){
        var capa=new VBox(10,rotulo(l.getTitulo(),"pixel-capa-titulo"),new Label(l.getAutor()));
        capa.setAlignment(Pos.CENTER); capa.getStyleClass().addAll("pixel-capa","html-capa","html-capa-"+Math.floorMod(l.getIdLivro(),4));
        if(l.getEstoque()<1){capa.getStyleClass().add("html-esgotado");capa.getChildren().add(rotulo("ESGOTADO","html-badge"));}
        var comprar=botao("Comprar",()->{if(adicionar(l,1))abrirCarrinho();});
        var curtir=botao("",()->{if(!curtidas.add(l.getIdLivro()))curtidas.remove(l.getIdLivro());renderizar();});
        configurarIcone(curtir, curtidas.contains(l.getIdLivro())?"hf":"ho", "Curtir");
        var add=botao("",()->{if(adicionar(l,1))mostrar("ADICIONADO AO CARRINHO");}); configurarIcone(add,"cart","Adicionar ao carrinho");
        comprar.setDisable(l.getEstoque()<1);add.setDisable(l.getEstoque()<1);
        var info=new VBox(8,rotulo(l.getTitulo(),"titulo"),rotulo(l.getAutor(),"html-texto"),rotulo(l.getVendedorNome(),"html-texto"),
                rotulo(l.getCategoria(),"pixel-selo"),new FlowPane(8,5,rotulo(preco(l,1),"pixel-preco"),new Label(l.getEstoque()+" em estoque")),new FlowPane(6,7,comprar,curtir,add));
        info.getStyleClass().add("html-info");
        var card=new VBox(capa,info); card.getStyleClass().add("html-card");
        capa.minHeightProperty().bind(card.widthProperty().multiply(4.0/3));
        for(Node n:capa.getChildren())if(n instanceof Label label)label.setWrapText(true);
        return card;
    }
    private boolean adicionar(Livro livro,int delta){
        int id=livro.getIdLivro(), qtd=carrinho.getOrDefault(id,0)+delta;
        if(qtd>livro.getEstoque()){mostrar("ESTOQUE MÁXIMO");return false;}
        if(qtd<=0)carrinho.remove(id);else carrinho.put(id,qtd);
        renderizar(); if(cortina.isVisible())desenharCarrinho(); return true;
    }
    private void prepararCarrinho(){
        var fechar=botao("X",()->cortina.setVisible(false)); fechar.setAccessibleText("Fechar carrinho");
        var topo=new HBox(10,rotulo("MEU CARRINHO","titulo"),new Region(),fechar); HBox.setHgrow(topo.getChildren().get(1),Priority.ALWAYS);
        topo.getStyleClass().add("html-topo"); topo.setAlignment(Pos.CENTER_LEFT);
        var lista=rolagem(itens); VBox.setVgrow(lista,Priority.ALWAYS); itens.getStyleClass().add("html-info"); rodape.getStyleClass().add("html-topo");
        gaveta.getChildren().addAll(topo,lista,rodape); gaveta.getStyleClass().add("html-gaveta"); gaveta.setMinWidth(0);
        gaveta.maxWidthProperty().bind(javafx.beans.binding.Bindings.min(420,raiz.widthProperty()));
        cortina.getStyleClass().add("html-cortina"); cortina.getChildren().add(gaveta); StackPane.setAlignment(gaveta,Pos.CENTER_RIGHT);
        cortina.setOnMouseClicked(e->{if(e.getTarget()==cortina)cortina.setVisible(false);}); cortina.setVisible(false); raiz.getChildren().add(cortina);
    }
    private void abrirCarrinho(){
        desenharCarrinho(); cortina.setVisible(true);
        var deslizar=new TranslateTransition(Duration.millis(200),gaveta); deslizar.setFromX(Math.min(420,raiz.getWidth()));deslizar.setToX(0);deslizar.play();
    }
    private void desenharCarrinho(){
        itens.getChildren().clear(); BigDecimal soma=BigDecimal.ZERO;
        for(var l:livros){int q=carrinho.getOrDefault(l.getIdLivro(),0);if(q==0)continue;
            soma=soma.add(BigDecimal.valueOf(l.getPreco()).multiply(BigDecimal.valueOf(q)));
            var rem=botao("X",()->{carrinho.remove(l.getIdLivro());renderizar();desenharCarrinho();});rem.setAccessibleText("Remover livro");
            var linha=new VBox(6,rotulo(l.getTitulo(),"titulo"),rotulo(l.getAutor(),"html-texto"),new Label(preco(l,1)),
                    new FlowPane(8,6,botao("−",()->adicionar(l,-1)),new Label(""+q),botao("+",()->adicionar(l,1)),rem));
            linha.getStyleClass().addAll("html-card","html-info"); itens.getChildren().add(linha);
        }
        rodape.getChildren().clear(); rodape.setVisible(!itens.getChildren().isEmpty());rodape.setManaged(rodape.isVisible());
        if(!rodape.isVisible()){itens.getChildren().add(rotulo("CARRINHO VAZIO\nADICIONE UM LIVRO","titulo"));return;}
        rodape.getChildren().addAll(rotulo("TOTAL  "+PagamentoSimulado.valor(soma),"titulo"),botao("Finalizar compra",()->{
            carrinho.clear();renderizar();cortina.setVisible(false);mostrar("PEDIDO ENVIADO! · SIMULAÇÃO");
        }));
    }
    private Node luminaria(){
        var lamp=new VBox(1); lamp.setAlignment(Pos.TOP_CENTER);lamp.getStyleClass().add("html-lamp");
        var c=new Region(); c.getStyleClass().add("html-corrente"); c.setPrefSize(4,18);c.setMaxWidth(4);
        var puxar=new Button();puxar.getStyleClass().add("html-puxar");puxar.setAccessibleText("Puxar para trocar o tema");
        Runnable trocar=()->{escuro=!escuro;raiz.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("escuro"),escuro);
            var t=new RotateTransition(Duration.millis(120),lamp);t.setFromAngle(-7);t.setToAngle(6);t.setAutoReverse(true);t.setCycleCount(4);t.setOnFinished(e->lamp.setRotate(0));t.play();mostrar(escuro?"TEMA ESCURO":"TEMA CLARO");};
        double[] inicio={0};puxar.setOnMousePressed(e->inicio[0]=e.getScreenY());
        puxar.setOnMouseDragged(e->c.setPrefHeight(18+Math.clamp(e.getScreenY()-inicio[0],0,28)));
        puxar.setOnMouseReleased(e->{c.setPrefHeight(18); if(e.getScreenY()-inicio[0]>=12){puxar.disarm();trocar.run();}});puxar.setOnAction(e->trocar.run());
        lamp.getChildren().addAll(icone("lamp",34),icone("bulb",16),c,puxar);return lamp;
    }
    private void mostrar(String texto){aviso.setText(texto);aviso.setVisible(true);aviso.setOpacity(1);espera.playFromStart();}
    private static String preco(Livro l,int q){return PagamentoSimulado.valor(BigDecimal.valueOf(l.getPreco()).multiply(BigDecimal.valueOf(q)));}
    private static String iniciais(String nome){return nome.isBlank()?"?":new String(Character.toChars(nome.codePointAt(0))).toUpperCase(Locale.ROOT);}
    private static Label rotulo(String t,String classe){var l=new Label(t);l.setWrapText(true);l.getStyleClass().add(classe);return l;}
    private static Button botao(String t,Runnable r){var b=new Button(t);b.setOnAction(e->r.run());return b;}
    private static ScrollPane rolagem(Node n){var sc=new ScrollPane(n);sc.setFitToWidth(true);sc.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);return sc;}
    private static void configurarIcone(Button b,String forma,String texto){b.setGraphic(icone(forma,19));b.setAccessibleText(texto);b.setTooltip(new Tooltip(texto));}
    private static void contador(Labeled alvo,String forma,int n){var numero=rotulo(""+n,"html-badge");alvo.setGraphic(new HBox(5,icone(forma,22),numero));}
    private static Node icone(String nome,int tamanho){
        String[] desenho=ICONES.get(nome).split(" ");double px=tamanho/(double)desenho[0].length();var p=new Pane();
        p.setMinSize(tamanho,px*desenho.length);p.setPrefSize(tamanho,px*desenho.length);p.setMaxSize(tamanho,px*desenho.length);
        for(int y=0;y<desenho.length;y++)for(int x=0;x<desenho[y].length();x++)if(desenho[y].charAt(x)=='#'){
            var pixel=new Rectangle(Math.round(x*px),Math.round(y*px),Math.round((x+1)*px)-Math.round(x*px),Math.round((y+1)*px)-Math.round(y*px));pixel.getStyleClass().add("html-pixel");p.getChildren().add(pixel);
        }return p;
    }
    private static final Map<String,String> ICONES=Map.of(
      "mag","...####..... ..#....#.... .#......#... .#......#... .#......#... ..#....#.... ...####.#... .......###.. ........###. .........### ..........##",
      "ho",".###.###. #...#...# #.......# #.......# .#.....#. ..#...#.. ...#.#... ....#....",
      "hf",".###.###. ######### ######### ######### .#######. ..#####.. ...###... ....#....",
      "cart","##.......... .#.......... .#.########. .#.#......#. .#..#....#.. .#..######.. .#.......... .########... ............ ..##....##.. ..##....##..",
      "exit","......#..... ......##.... #########... ###########. #########... ......##.... ......#.....",
      "chat",".########. #........# #.#.#.#..# #........# .########. ..##...... .##.......",
      "lamp",".....###..... ...#######... ..#########.. .###########. #############",
      "bulb","..###.. .#####. .#####. ..###..");
}
