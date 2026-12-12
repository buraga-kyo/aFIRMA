#!/usr/bin/env python3
"""Atende ao botão de limpeza de um único ambiente local de instalação."""

import argparse
import json
import re
import socket
import subprocess
import threading
from pathlib import Path

argumentos = argparse.ArgumentParser(description=__doc__)
argumentos.add_argument("--projeto", required=True)
argumentos.add_argument("--canal", type=Path, required=True)
argumentos.add_argument("--env-file", action="append", default=[])
argumentos.add_argument("-f", "--arquivo", action="append", required=True)
opcoes = argumentos.parse_args()
if not re.fullmatch(r"afirma-instalacao-[0-9]+", opcoes.projeto):
    argumentos.error("Use um projeto Docker dedicado à instalação local.")

compose = ["docker", "compose", "--project-name", opcoes.projeto]
for arquivo in opcoes.env_file:
    compose.extend(["--env-file", arquivo])
for arquivo in opcoes.arquivo:
    compose.extend(["-f", arquivo])

estado = "PRONTO"
bloqueio = threading.Lock()


def reiniciar():
    global estado
    resultado = "FALHOU"
    try:
        configuracao = json.loads(subprocess.check_output(
            [*compose, "config", "--format", "json"], text=True
        ))
        for volume in configuracao.get("volumes", {}).values():
            if not volume.get("external") and not volume["name"].startswith(opcoes.projeto + "_"):
                raise ValueError("O Compose contém um volume fora do projeto de teste.")
        subprocess.run([*compose, "down", "--volumes", "--remove-orphans"], check=True)
        subprocess.run([*compose, "up", "-d", "--no-build"], check=True)
        resultado = "CONCLUIDO"
    except (OSError, ValueError, subprocess.CalledProcessError) as erro:
        print(f"Falha ao recriar instalação: {erro}", flush=True)
    finally:
        with bloqueio:
            estado = resultado


opcoes.canal.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
with socket.socket(socket.AF_UNIX) as servidor:
    try:
        servidor.bind(str(opcoes.canal))
        opcoes.canal.chmod(0o600)
        servidor.listen()
        while True:
            conexao, _ = servidor.accept()
            with conexao:
                conexao.settimeout(2)
                try:
                    pedido = conexao.makefile("rb").readline(32)
                    with bloqueio:
                        if pedido == b"REINICIAR\n":
                            if estado != "REINICIANDO":
                                estado = "REINICIANDO"
                                threading.Thread(target=reiniciar).start()
                            resposta = "REINICIANDO"
                        elif pedido == b"ESTADO\n":
                            resposta = estado
                        else:
                            resposta = "INVALIDO"
                    conexao.sendall((resposta + "\n").encode("ascii"))
                except OSError:
                    continue
    finally:
        if servidor.getsockname():
            opcoes.canal.unlink(missing_ok=True)
