# Como testar localmente a versão final

> Material de documentação elaborado para esta entrega com base no código. Não representa registro histórico, ata ou evidência de validação já realizada.

Na raiz do repositório, execute `bash support/tutorials/rodar-versao.sh 0.5.0 --compilar`. Nesse modo, o programa não abre janela, e o script não acessa o MySQL. Para abrir a janela, rode o mesmo comando sem `--compilar`, com JavaFX e MySQL local já instalados.

Para testar o site, execute `python3 resources/versoes/0.5.0/abrir-site.py` e use o endereço mostrado no terminal. Mantenha o terminal aberto durante o teste.

Use [o checklist de validação](../documents/checklist-0.5.0.md) para anotar o resultado observado.
