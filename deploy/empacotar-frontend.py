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
# config.js da entrega: o site e a API ficam na mesma origem (carros-api serve a pasta ./frontend); os logs ficam na logs-api (8081).
# Para outro endereco, edite frontend/config.js depois de descompactar (nao precisa recompilar).
CONFIG_ENTREGA = '''// Enderecos das APIs vistos pelo NAVEGADOR (arquivo publico: sem senhas).
//   API_URL  : "" = mesmo endereco do site (carros-api entregando a pasta ./frontend)
//   LOGS_URL : endereco da logs-api, ex.: "http://IP-DESTA-MAQUINA:8081"
window.LOJACARRO_CONFIG = {
  API_URL: "",
  LOGS_URL: "http://localhost:8081"
}
'''
with zipfile.ZipFile(destino, 'w', zipfile.ZIP_DEFLATED) as z:
    for raiz, _, arquivos in os.walk(origem):
        for nome in arquivos:
            caminho = os.path.join(raiz, nome)
            rel = os.path.relpath(caminho, origem).replace(os.sep, '/')
            if rel == 'config.js':
                z.writestr(rel, CONFIG_ENTREGA)
            else:
                z.write(caminho, rel)
print(zipfile.ZipFile(destino).namelist())
