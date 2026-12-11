#!/usr/bin/env bash
set -euo pipefail
umask 077
if (( EUID == 0 )); then echo 'Rode este script como seu usuário, sem sudo na frente.' >&2; exit 1; fi
autorizado=false
if [[ ${1:-} == --autorizado ]]; then autorizado=true; shift; fi
if [[ $# -gt 1 ]]; then echo 'Uso: bash configurar-banco.sh [USUARIO_ADMIN_MYSQL]' >&2; exit 2; fi
pasta="$HOME/.config/prosacode"
config="$pasta/mysql.properties"
ler_config() {
    usuario=$(sed -n 's/^user=//p' "$config")
    senha=$(sed -n 's/^password=//p' "$config")
    [[ $usuario =~ ^prosa_[0-9a-f]{10}$ && $senha =~ ^Aa9_[0-9a-f]{48}$ ]] || {
        echo 'Configuração inválida; nenhum usuário foi alterado.' >&2; exit 1;
    }
}
testar() {
    mysql --defaults-extra-file=<(printf '[client]\nuser=%s\npassword=%s\n' "$usuario" "$senha") --protocol=TCP -h localhost livraria_db -Nse 'SELECT 1' >/dev/null
}
if [[ -e "$config" ]]; then
    ler_config
    if testar 2>/dev/null; then echo 'O acesso ao banco já funciona.'; exit 0; fi
fi
if [[ $autorizado != true ]]; then
    printf 'Autoriza preparar o banco local livraria_db e a conta do Prosa Code? [s/N] '
    read -r resposta || resposta=''
    case "$resposta" in
        s|S|sim|SIM|Sim) ;;
        *) echo 'Configuração cancelada. Nada foi criado.'; exit 0 ;;
    esac
fi
command -v mysql >/dev/null || { echo 'Cliente MySQL não encontrado. Instale e inicie o MySQL antes.' >&2; exit 1; }
admin=(sudo mysql --protocol=SOCKET)
if [[ $# == 1 ]]; then
    admin=(mysql --protocol=SOCKET -u "$1" -p)
else
    sudo -v
    if ! "${admin[@]}" -Nse 'SELECT 1' >/dev/null 2>&1; then
        admin=(sudo mysql --defaults-file=/etc/mysql/debian.cnf --protocol=SOCKET)
        if ! "${admin[@]}" -Nse 'SELECT 1' >/dev/null 2>&1; then
            echo 'Sem acesso administrativo pelo Linux. Rode bash configurar-banco.sh NOME_DO_ADMIN_MYSQL com uma conta administrativa válida do MySQL.' >&2
            exit 1
        fi
    fi
fi
# Guarde a mesma conta local para permitir tentar novamente se a configuração do servidor falhar.
if [[ ! -e "$config" ]]; then
    command -v openssl >/dev/null || { echo 'O comando openssl é necessário para gerar as credenciais.' >&2; exit 1; }
    mkdir -p "$pasta"
    tmp=$(mktemp "$pasta/.mysql.XXXXXXXX")
    trap 'rm -f "$tmp"' EXIT
    login_hex=$(openssl rand -hex 5)
    senha_hex=$(openssl rand -hex 24)
    printf 'user=prosa_%s\npassword=Aa9_%s\n' "$login_hex" "$senha_hex" > "$tmp"
    if ! ln "$tmp" "$config"; then [[ -e "$config" ]] || exit 1; fi
fi
ler_config
"${admin[@]}" <<SQL
CREATE DATABASE IF NOT EXISTS livraria_db;
CREATE USER IF NOT EXISTS '$usuario'@'localhost' IDENTIFIED WITH caching_sha2_password BY '$senha';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON livraria_db.* TO '$usuario'@'localhost';
SQL
testar
echo 'Conexão com livraria_db confirmada.'
