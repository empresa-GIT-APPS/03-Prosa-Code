#!/usr/bin/env bash
set -euo pipefail
umask 077
if (( EUID == 0 )); then echo 'Rode este script como seu usuário, sem sudo na frente.' >&2; exit 1; fi
pasta="$HOME/.config/prosacode"
mkdir -p "$pasta"
config="$pasta/mysql.properties"
if [[ ! -e "$config" ]]; then
    tmp=$(mktemp "$pasta/.mysql.XXXXXXXX")
    trap 'rm -f "$tmp"' EXIT
    printf 'user=prosa_%s\npassword=Aa9_%s\n' "$(openssl rand -hex 5)" "$(openssl rand -hex 24)" > "$tmp"
    ln "$tmp" "$config"
fi
usuario=$(sed -n 's/^user=//p' "$config")
senha=$(sed -n 's/^password=//p' "$config")
[[ $usuario =~ ^prosa_[0-9a-f]{10}$ && $senha =~ ^Aa9_[0-9a-f]{48}$ ]] || { echo 'Configuração inválida; nenhum usuário foi alterado.' >&2; exit 1; }
testar() {
    mysql --defaults-extra-file=<(printf '[client]\nuser=%s\npassword=%s\n' "$usuario" "$senha") --protocol=TCP -h localhost livraria_db -Nse 'SELECT 1' >/dev/null
}
if testar 2>/dev/null; then echo 'O acesso ao banco já funciona.'; exit 0; fi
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
"${admin[@]}" <<SQL
CREATE DATABASE IF NOT EXISTS livraria_db;
CREATE USER IF NOT EXISTS '$usuario'@'localhost' IDENTIFIED WITH caching_sha2_password BY '$senha';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON livraria_db.* TO '$usuario'@'localhost';
SQL
testar
echo 'Conexão com livraria_db confirmada.'
