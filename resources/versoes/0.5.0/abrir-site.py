#!/usr/bin/env python3
"""Serve a página local e abre somente o aplicativo Prosa Code."""
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from secrets import token_urlsafe
from subprocess import Popen
import webbrowser

PASTA = Path(__file__).resolve().parent
PROJETO = PASTA.parents[2]
PAGINAS = {"/": "prosahomepage.html", "/prosahomepage.html": "prosahomepage.html",
           "/agenda.html": "agenda.html", "/contatos.html": "contatos.html"}


class Site(HTTPServer):
    def __init__(self):
        super().__init__(("127.0.0.1", 0), Pagina)
        self.host_local = f"127.0.0.1:{self.server_port}"
        self.url = f"http://{self.host_local}"
        self.abrir = "/abrir/" + token_urlsafe(24)
        self.app = None


class Pagina(BaseHTTPRequestHandler):
    def html(self, status, corpo):
        dados = corpo.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(dados)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header("X-Frame-Options", "DENY")
        self.end_headers()
        self.wfile.write(dados)

    def do_GET(self):
        if self.headers.get("Host") != self.server.host_local:
            self.send_error(403)
            return
        arquivo = PAGINAS.get(self.path)
        if not arquivo:
            self.send_error(404)
            return
        corpo = (PASTA / "web" / arquivo).read_text(encoding="utf-8")
        self.html(200, corpo.replace("/__ABRIR_PROSA__", self.server.abrir))

    def do_POST(self):
        if (self.path != self.server.abrir or self.headers.get("Host") != self.server.host_local
                or self.headers.get("Origin") != self.server.url):
            self.send_error(403)
            return
        try:
            if self.server.app is None or self.server.app.poll() is not None:
                self.server.app = Popen(["bash", "support/tutorials/rodar-versao.sh", "0.5.0"], cwd=PROJETO)
                mensagem = "Abrindo o Prosa Code em uma janela separada."
            else:
                mensagem = "O Prosa Code já está aberto ou iniciando."
            status = 200
        except OSError:
            status = 500
            mensagem = "Não foi possível iniciar o Prosa Code."
        self.html(status, f"""<!doctype html><html lang="pt-BR"><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1"><title>Prosa Code</title>
            <style>body{{background:#d6e1ae;color:#2a1218;font:1rem system-ui;padding:2rem}}a{{color:inherit}}</style>
            <h1>{mensagem}</h1><p>Se a janela não aparecer, confira o terminal. Se o banco ainda não estiver pronto, procure a janela de autorização do Prosa Code.</p>
            <a href="/">← Voltar à página inicial</a></html>""")


if __name__ == "__main__":
    with Site() as site:
        print(f"Página do Prosa Code: {site.url}/\nDeixe este terminal aberto. Para encerrar o site, pressione Ctrl+C.", flush=True)
        if "--sem-navegador" not in __import__("sys").argv:
            webbrowser.open(site.url + "/")
        try:
            site.serve_forever()
        except KeyboardInterrupt:
            print("\nSite local encerrado.")
