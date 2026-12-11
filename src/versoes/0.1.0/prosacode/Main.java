package prosacode;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public final class Main extends Application {
    @Override public void start(Stage janela) {
        var livraria = new Livraria();
        var titulo = new TextField(); titulo.setPromptText("Título");
        var busca = new TextField(); busca.setPromptText("Buscar por título, autor ou categoria");
        var resultado = new TextArea(livraria.executar("listar")); resultado.setEditable(false);
        resultado.setWrapText(true);
        busca.textProperty().addListener((obs, antes, atual) -> resultado.setText(livraria.executar(
                atual.isBlank() ? "listar" : "buscar;" + atual.replace(';', ' '))));
        var cadastrar = new Button("Cadastrar livro");
        var aviso = new Label();
        cadastrar.setOnAction(e -> {
            aviso.setText(livraria.executar("livro;" + titulo.getText().replace(';', ' ')));
            titulo.clear(); busca.clear(); resultado.setText(livraria.executar("listar"));
        });
        var painel = new VBox(12, new Label("PROSA CODE — CATÁLOGO"), titulo, cadastrar, aviso, busca, resultado);
        painel.setPadding(new Insets(20));
        janela.setTitle("Prosa Code 0.1.0"); janela.setScene(new Scene(painel, 550, 400)); janela.show();
    }
    public static void main(String[] args) { launch(args); }
}
