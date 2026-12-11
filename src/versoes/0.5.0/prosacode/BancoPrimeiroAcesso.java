package prosacode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/** Consulta antes de modificar o banco; apenas o usuário pode aprovar a preparação. */
final class BancoPrimeiroAcesso {
    private enum Estado { PRONTO, PREPARAR_TABELAS, CONFIGURAR_ACESSO }

    private static final Set<String> TABELAS = Set.of(
            "Categoria", "Autor", "Livro", "Livro_Autor", "Comprador", "Vendedor", "Venda", "Item_Venda",
            "MensagemLivro", "ProsaGrupo", "ProsaLivro", "ProsaMensagem", "ProsaPreferencia", "ProsaEntrega",
            "ProsaFoto", "ProsaPerfil", "ProsaCurtida", "ProsaCarrinho", "ProsaSalaSocial", "ProsaMembroSocial", "ProsaRecadoSocial");

    private static Estado consultar() {
        try (var conn = DatabaseHelper.conectar(); var s = conn.createStatement()) {
            var tabelas = new HashSet<String>();
            try (var r = s.executeQuery("SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()")) {
                while (r.next()) tabelas.add(r.getString(1));
            }
            if (!tabelas.containsAll(TABELAS)) return Estado.PREPARAR_TABELAS;
            try (var r = s.executeQuery("""
                    SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = 'Livro' AND COLUMN_NAME IN ('preco','estoque','id_vendedor')
                    """)) {
                return r.next() && r.getInt(1) == 3 ? Estado.PRONTO : Estado.PREPARAR_TABELAS;
            }
        } catch (SQLException e) {
            return Estado.CONFIGURAR_ACESSO;
        }
    }

    static void abrir(Runnable continuar) {
        // O MySQL e uma eventual autenticação do administrador não devem travar a janela.
        Platform.setImplicitExit(false);
        emSegundoPlano(() -> {
            Estado estado = consultar();
            Platform.runLater(() -> aprovar(estado, continuar));
        });
    }

    private static void aprovar(Estado estado, Runnable continuar) {
        if (estado == Estado.PRONTO) { continuar.run(); return; }
        var permitir = new ButtonType("Autorizar", ButtonBar.ButtonData.OK_DONE);
        var confirmar = new Alert(Alert.AlertType.CONFIRMATION, estado == Estado.CONFIGURAR_ACESSO
                ? "O Prosa Code precisa preparar o banco livraria_db no MySQL deste computador. Isso pode criar o banco, uma conta local, uma configuração no seu usuário e as tabelas do aplicativo. Não instala o MySQL nem apaga os dados existentes."
                : "Autoriza criar ou atualizar as tabelas que faltam no banco local livraria_db? Os dados existentes não serão apagados.",
                permitir, ButtonType.CANCEL);
        confirmar.setTitle("Prosa Code — Permissão para o banco de dados");
        confirmar.setHeaderText("Autoriza preparar o banco de dados local?");
        var painel = confirmar.getDialogPane();
        ((javafx.scene.control.Button) painel.lookupButton(permitir)).setDefaultButton(false);
        ((javafx.scene.control.Button) painel.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != permitir) {
            System.out.println("Configuração cancelada pelo usuário. Nenhuma alteração foi feita.");
            Platform.exit();
            return;
        }

        var script = Path.of("configurar-banco.sh").toAbsolutePath();
        if (estado == Estado.CONFIGURAR_ACESSO && (System.console() == null || !Files.isRegularFile(script))) {
            falhar("Abra um terminal na pasta 0.5.0 e execute bash ./rodar.sh. O MySQL deve estar instalado e em execução.");
            return;
        }
        emSegundoPlano(() -> preparar(estado, script, continuar));
    }

    private static void preparar(Estado estado, Path script, Runnable continuar) {
        try {
            if (estado == Estado.CONFIGURAR_ACESSO) {
                System.out.println("Configuração do MySQL autorizada. Se o terminal pedir, informe a senha administrativa ali.");
                var tarefa = new ProcessBuilder("bash", script.toString(), "--autorizado").inheritIO().start();
                if (tarefa.waitFor() != 0) {
                    Platform.runLater(() -> falhar("Não foi possível configurar o acesso ao MySQL. Confira o terminal. Nenhuma senha deve ser digitada no aplicativo."));
                    return;
                }
            }
            DatabaseHelper.inicializarBanco();
            if (consultar() != Estado.PRONTO) throw new SQLException("A estrutura do banco ainda está incompleta.");
            Platform.runLater(continuar);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Platform.runLater(() -> falhar("Configuração interrompida."));
        } catch (SQLException | java.io.IOException e) {
            System.err.println("Falha na preparação do banco: " + e.getMessage());
            Platform.runLater(() -> falhar("Não foi possível preparar o banco local. Verifique o MySQL e as permissões no terminal."));
        }
    }

    private static void emSegundoPlano(Runnable tarefa) {
        var thread = new Thread(tarefa, "prosa-banco-inicial");
        thread.setDaemon(true);
        thread.start();
    }

    private static void falhar(String mensagem) {
        var alerta = new Alert(Alert.AlertType.ERROR, mensagem);
        alerta.setTitle("Prosa Code — Banco de dados indisponível");
        alerta.setHeaderText(null);
        alerta.showAndWait();
        Platform.exit();
    }
}
