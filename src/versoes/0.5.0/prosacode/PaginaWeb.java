package prosacode;

import java.net.URI;
import java.util.Objects;
import javafx.concurrent.Worker;
import javafx.scene.web.WebView;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import netscape.javascript.JSObject;

/** Executa uma interface local e expõe apenas a ponte específica da tela. */
final class PaginaWeb extends StackPane {
    private final Object ponte;
    private final WebView web = new WebView();

    PaginaWeb(String recurso, Object ponte, Runnable voltar, Object... argumentos) {
        this.ponte = ponte;
        var url = Objects.requireNonNull(getClass().getResource(recurso));
        var engine = web.getEngine();
        engine.setCreatePopupHandler(p -> null);
        engine.getLoadWorker().stateProperty().addListener((ob, antes, estado) -> {
            if (estado == Worker.State.SUCCEEDED) {
                try {
                    if (!url.sameFile(URI.create(engine.getLocation()).toURL())) return;
                    var janela = (JSObject) engine.executeScript("window");
                    janela.setMember("prosa", this.ponte);
                    janela.call("iniciar", argumentos);
                } catch (java.net.MalformedURLException | RuntimeException ex) {
                    System.err.println("Falha na página " + recurso + ": " + ex.getMessage());
                    falha(voltar);
                }
            } else if (estado == Worker.State.FAILED) falha(voltar);
        });
        sceneProperty().addListener((ob, antes, atual) -> {
            if (engine.getLoadWorker().getState() == Worker.State.SUCCEEDED)
                engine.executeScript(atual == null ? "if(window.pausar)pausar()" : "if(window.retomar)retomar()");
        });
        getChildren().add(web);
        engine.load(url.toExternalForm());
    }

    void atualizar() {
        if (web.getEngine().getLoadWorker().getState() == Worker.State.SUCCEEDED)
            web.getEngine().executeScript("if(window.retomar)retomar()");
    }

    private void falha(Runnable voltar) {
        var fechar = new Button("Voltar ao menu");
        fechar.setOnAction(e -> voltar.run());
        getChildren().setAll(new VBox(12, new Label("Não foi possível abrir esta tela."), fechar));
    }
}
