"""Compacta frontend/dist em frontend.zip com barras normais (/) nos caminhos, para abrir sem problemas no Linux.
Uso: python deploy/empacotar-frontend.py [pasta_dist] [arquivo_zip]
"""
import os
import sys
import zipfile

origem = sys.argv[1] if len(sys.argv) > 1 else os.path.join('frontend', 'dist')
destino = sys.argv[2] if len(sys.argv) > 2 else r'D:\Entrega-Final-LojaCarro\artefatos\frontend.zip'
if os.path.exists(destino):
    os.remove(destino)
with zipfile.ZipFile(destino, 'w', zipfile.ZIP_DEFLATED) as z:
    for raiz, _, arquivos in os.walk(origem):
        for nome in arquivos:
            caminho = os.path.join(raiz, nome)
            z.write(caminho, os.path.relpath(caminho, origem).replace(os.sep, '/'))
print(zipfile.ZipFile(destino).namelist())
