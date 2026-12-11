package prosacode;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public final class Main extends Application {
    private final Livraria livraria = new Livraria();
    private final TextArea resultado = new TextArea();
    @Override public void start(Stage janela) {
        var abas = new TabPane(
                aba("Catálogo", "livro", "listar", "autor", "categoria", "buscar"),
                aba("Vendedor", "loja", "oferta", "estoque"),
                aba("Leitor", "leitor", "adicionar", "carrinho", "perfil", "ver-perfil", "nivel"),
                aba("Comunidade", "mensagem", "chat", "cla"),
                aba("Pedidos", "finalizar", "pedido", "entregar"));
        abas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        resultado.setEditable(false); resultado.setWrapText(true); resultado.setPrefRowCount(6);
        var painel = new VBox(14, new Label("PROSA CODE — PAINEL"), abas, resultado);
        painel.setPadding(new Insets(20)); VBox.setVgrow(resultado, Priority.ALWAYS);
        janela.setTitle("Prosa Code 0.2.0"); janela.setScene(new Scene(painel, 650, 520)); janela.show();
    }
    private Tab aba(String nome, String... comandos) {
        var escolha = new ComboBox<String>(); escolha.getItems().addAll(comandos);
        var campos = new VBox(8);
        escolha.valueProperty().addListener((obs, antes, comando) -> {
            campos.getChildren().clear();
            String[] partes = Livraria.COMANDOS.stream().filter(s -> s.split(";")[0].equals(comando)).findFirst().orElseThrow().split(";");
            var entradas = new java.util.ArrayList<TextField>();
            for (int i = 1; i < partes.length; i++) {
                var campo = new TextField(); var label = new Label(partes[i]); label.setLabelFor(campo);
                entradas.add(campo); campos.getChildren().addAll(label, campo);
            }
            var executar = new Button("Executar"); executar.setOnAction(e -> {
                var linha = new java.util.StringJoiner(";").add(comando);
                if (entradas.stream().anyMatch(t -> t.getText().contains(";"))) {
                    resultado.setText("O caractere ; não é aceito nos campos."); return;
                }
                entradas.forEach(t -> linha.add(t.getText())); resultado.setText(livraria.executar(linha.toString()));
            });
            campos.getChildren().add(executar);
        });
        escolha.getSelectionModel().selectFirst();
        var painel = new VBox(10, escolha, campos); painel.setPadding(new Insets(12));
        var scroll = new ScrollPane(painel); scroll.setFitToWidth(true); scroll.setPrefHeight(330);
        return new Tab(nome, scroll);
    }
    public static void main(String[] args) { launch(args); }
}
