package prosacode;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/** Consulta antes de modificar o banco; apenas o usuário pode aprovar a preparação. */
final class BancoPrimeiroAcesso {
    private enum Estado { PRONTO, PREPARAR_TABELAS, CONFIGURAR_ACESSO }
    private record Verificacao(boolean podeContinuar, String mensagem) {}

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
        String mensagem = estado == Estado.CONFIGURAR_ACESSO
                ? "O Prosa Code precisa preparar o banco livraria_db no MySQL deste computador. Isso pode criar o banco, uma conta local, uma configuração no seu usuário e as tabelas do aplicativo. Não instala o MySQL nem apaga os dados existentes."
                : "Autoriza criar ou atualizar as tabelas que faltam no banco local livraria_db? Os dados existentes não serão apagados.";
        if (!confirmar("Permissão para o banco de dados", "Autoriza preparar o banco de dados local?", mensagem, "Autorizar")) {
            cancelar();
            return;
        }
        // Autorizar a verificação não executa o script nem cria tabelas.
        emSegundoPlano(() -> {
            Verificacao verificacao = verificarMySql(estado);
            Platform.runLater(() -> mostrarVerificacao(estado, verificacao, continuar));
        });
    }

    private static Verificacao verificarMySql(Estado estado) {
        if (estado == Estado.PREPARAR_TABELAS) {
            // Já temos acesso ao banco. Use o JDBC; nessa etapa o cliente de terminal não é necessário.
            try (var conn = DatabaseHelper.conectar()) {
                if (conn.isValid(2)) {
                    return new Verificacao(true, "O MySQL está respondendo e o aplicativo já consegue entrar no banco livraria_db.\n\nDeseja criar ou atualizar as tabelas que faltam?");
                }
            } catch (SQLException e) {
                return new Verificacao(false, "A conexão com o banco deixou de funcionar. Confira se o MySQL está em execução e tente abrir o Prosa Code novamente.");
            }
            return new Verificacao(false, "Não foi possível confirmar a conexão com o banco. Confira se o MySQL está em execução.");
        }

        boolean cliente;
        try {
            cliente = clienteMySqlDisponivel();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Verificacao(false, "A verificação do MySQL foi interrompida.");
        }

        boolean portaAberta;
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress(DatabaseHelper.HOST_MYSQL, DatabaseHelper.PORTA_MYSQL), 1500);
            portaAberta = true;
        } catch (IOException e) {
            portaAberta = false;
        }
        String endereco = DatabaseHelper.HOST_MYSQL + ":" + DatabaseHelper.PORTA_MYSQL;
        String resultado = (cliente ? "Cliente mysql: encontrado." : "Cliente mysql: não encontrado ou não executável no PATH.")
                + "\nEndereço local " + endereco + (portaAberta ? ": porta acessível." : ": sem conexão.");
        if (!cliente || !portaAberta) {
            return new Verificacao(false, resultado + "\n\nInstale o cliente mysql, se necessário, e confirme que o servidor MySQL está rodando nesse endereço. Depois abra o Prosa Code novamente.");
        }
        return new Verificacao(true, resultado
                + "\n\nA conexão com o banco ainda será validada na configuração. Deseja continuar?");
    }

    private static boolean clienteMySqlDisponivel() throws InterruptedException {
        try {
            var processo = new ProcessBuilder("mysql", "--version")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try {
                return processo.waitFor(2, TimeUnit.SECONDS) && processo.exitValue() == 0;
            } finally {
                if (processo.isAlive()) processo.destroyForcibly();
            }
        } catch (IOException e) {
            return false;
        }
    }

    private static void mostrarVerificacao(Estado estado, Verificacao verificacao, Runnable continuar) {
        if (!verificacao.podeContinuar()) {
            var aviso = new Alert(Alert.AlertType.WARNING, verificacao.mensagem(), ButtonType.CLOSE);
            aviso.setTitle("Prosa Code — Verificação do MySQL");
            aviso.setHeaderText("Não foi possível preparar o banco");
            aviso.showAndWait();
            cancelar();
            return;
        }
        if (!confirmar("Verificação do MySQL", "Resultado da verificação do MySQL", verificacao.mensagem(), "Continuar")) {
            cancelar();
            return;
        }
        var script = Path.of("configurar-banco.sh").toAbsolutePath();
        if (estado == Estado.CONFIGURAR_ACESSO && (System.console() == null || !Files.isRegularFile(script))) {
            falhar("Abra um terminal na raiz do repositório e rode:\n\nbash support/tutorials/rodar-versao.sh 0.5.1\n\nO terminal é necessário para uma eventual autenticação do administrador.");
            return;
        }
        emSegundoPlano(() -> preparar(estado, script, continuar));
    }

    private static boolean confirmar(String titulo, String cabecalho, String mensagem, String acao) {
        var botao = new ButtonType(acao, ButtonBar.ButtonData.OK_DONE);
        var janela = new Alert(Alert.AlertType.CONFIRMATION, mensagem, botao, ButtonType.CANCEL);
        janela.setTitle("Prosa Code — " + titulo);
        janela.setHeaderText(cabecalho);
        var painel = janela.getDialogPane();
        ((javafx.scene.control.Button) painel.lookupButton(botao)).setDefaultButton(false);
        ((javafx.scene.control.Button) painel.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        return janela.showAndWait().orElse(ButtonType.CANCEL) == botao;
    }

    private static void cancelar() {
        System.out.println("Preparação do banco interrompida. Nenhuma alteração foi feita.");
        Platform.exit();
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
