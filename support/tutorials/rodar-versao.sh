#!/usr/bin/env bash
set -euo pipefail
raiz=$(cd "$(dirname "$0")/../.." && pwd)
versao=${1:-}
modo=${2:-}
if [[ $# -gt 2 || ( -n $modo && $modo != --compilar ) || ! $versao =~ ^(0\.0\.([1-9]|10)|0\.[1-5]\.0|0\.5\.1)$ ]]; then
    echo 'Uso: bash support/tutorials/rodar-versao.sh VERSÃO [--compilar]' >&2
    echo 'Versões: 0.0.1 a 0.0.10, 0.1.0 a 0.5.0 e 0.5.1.' >&2
    exit 2
fi
src="$raiz/src/versoes/$versao/prosacode"
recursos="$raiz/resources/versoes/$versao/prosacode"
saida="${PROSA_BUILD_ROOT:-$raiz/build-terminal}/$versao"
[[ -f "$src/Main.java" ]] || { echo "Versão não encontrada neste pacote: $versao" >&2; exit 1; }
if command -v javac >/dev/null; then
    compilador=javac
else
    candidatos=(/snap/eclipse/current/plugins/org.eclipse.justj.*/jre/bin/javac)
    compilador=${candidatos[0]}
    [[ -x $compilador ]] || { echo 'Instale um JDK 21 ou superior.' >&2; exit 1; }
fi

opcoes=()
libs=()
jars=""
case "$versao" in
    0.0.*) ;;
    *)
        fx=${JAVAFX_LIB:-/usr/share/openjfx/lib}
        [[ -r "$fx/javafx.controls.jar" ]] || { echo 'JavaFX não encontrado. Aponte JAVAFX_LIB para a pasta lib do JavaFX.' >&2; exit 1; }
        fx=$(cd "$fx" && pwd)
        modulos=javafx.controls
        case "$versao" in
            0.4.0|0.5.0|0.5.1) modulos+=,javafx.web ;;
        esac
        case "$versao" in
            0.3.0|0.4.0|0.5.0|0.5.1)
                modulos+=,jdk.httpserver
                zxing="$raiz/resources/lib/core-3.5.4.jar"
                [[ -r "$zxing" ]] || { echo "Biblioteca QR ausente: $zxing" >&2; exit 1; }
                libs=(-cp "$zxing")
                jars=":$zxing"
                ;;
        esac
        opcoes=(--module-path "$fx" --add-modules "$modulos")
        ;;
esac
mkdir -p "$saida"
saida=$(cd "$saida" && pwd)
classpath="$saida$jars"
"$compilador" --release 21 -encoding UTF-8 "${opcoes[@]}" "${libs[@]}" -d "$saida" "$src"/*.java
if [[ -d "$recursos" ]]; then
    mkdir -p "$saida/prosacode"
    cp -R "$recursos/." "$saida/prosacode/"
fi
if [[ $modo == --compilar ]]; then printf '%s: compilação concluída.\n' "$versao"; exit 0; fi
case "$versao" in
    0.3.0|0.4.0|0.5.0|0.5.1)
        jdbc=${MYSQL_CONNECTOR_JAR:-$HOME/Downloads/mysql-connector-j-26.7.0/mysql-connector-j-26.7.0.jar}
        [[ -r "$jdbc" ]] || { echo 'Informe MYSQL_CONNECTOR_JAR com o caminho do MySQL Connector/J.' >&2; exit 1; }
        jdbc="$(cd "$(dirname "$jdbc")" && pwd)/$(basename "$jdbc")"
        classpath+=":$jdbc"
        cd "$raiz/database/scripts/versoes/$versao"
        if [[ $versao == 0.3.0 || $versao == 0.4.0 ]]; then bash ./configurar-banco.sh; fi
        ;;
esac
exec java "${opcoes[@]}" -cp "$classpath" prosacode.Main
