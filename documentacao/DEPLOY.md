# Guia de publicação no AWS EC2

Campos que ainda **não são conhecidos** e devem ser preenchidos no dia (não foram inventados):

| Dado | Valor |
|---|---|
| IP público / domínio do servidor | `________` |
| Usuário SSH e chave (.pem) | `________` |
| Portas livres para carros-api / logs-api / frontend | `____ / ____ / ____` |
| Como o frontend é servido (Nginx, Apache, outro, nada) | `________` |
| Versão do Java no servidor | `________` |
| Versão e permissões do RabbitMQ do professor | `________` |

Dados informados pelo professor: MySQL `localhost`, banco com o nome do aluno (**paulo**), usuário `aluno`, senha `12345`;
RabbitMQ `localhost`, usuário `aluno`/`12345` (ou `admin`/`admin`). A infraestrutura não será alterada por nós.

## 1. O que levar (pasta `D:\Entrega-Final-LojaCarro\artefatos`)

- `carros-api.jar` e `logs-api.jar` (Spring Boot executáveis; exigem **Java 17 ou superior**)
- `frontend.zip` (build do React/Vite; contém `index.html`, `config.js` e `assets/`)
- `deploy/linux/ambiente.exemplo.env`, `iniciar.sh` e `parar.sh`

## 2. Transferir os arquivos (do Windows, PowerShell)

```powershell
scp -i CAMINHO\chave.pem D:\Entrega-Final-LojaCarro\artefatos\*.jar D:\Entrega-Final-LojaCarro\artefatos\frontend.zip USUARIO@IP:~/lojacarro/
scp -i CAMINHO\chave.pem D:\lojacarro\deploy\linux\* USUARIO@IP:~/lojacarro/
```

Antes: `ssh -i CAMINHO\chave.pem USUARIO@IP "mkdir -p ~/lojacarro/uploads"`.

## 3. Conferir o servidor (no SSH)

```bash
java -version                                   # precisa ser 17 ou maior
mysql -ualuno -p12345 -e "SHOW DATABASES;"       # deve listar o banco paulo
mysql -ualuno -p12345 paulo -e "SHOW TABLES;"    # vazio na primeira vez; as APIs criam as tabelas
(ss -ltn || netstat -ltn) | grep -E ':(3306|5672|8080|8081) '   # 3306 e 5672 devem estar abertos; 8080/8081 livres
```

RabbitMQ: o painel costuma ficar em `http://IP:15672` (se estiver liberado). Pela linha de comando só dá para conferir a
porta (`5672`). Se não houver `mysql` no servidor, o teste real é subir a carros-api e ler o log.

## 4. Configurar as variáveis

```bash
cd ~/lojacarro
cp ambiente.exemplo.env ambiente.env
openssl rand -base64 48        # gera o JWT_SECRET: cole em ambiente.env
nano ambiente.env              # ajuste ADMIN_PASSWORD, UPLOADS_DIR, portas e CORS_ALLOWED_ORIGINS
```

Pontos de atenção:

- **JWT_SECRET**: obrigatório, mínimo 32 caracteres, **igual** nas duas APIs (já é, pois ambas leem o mesmo arquivo).
- **ADMIN_EMAIL / ADMIN_PASSWORD**: só criam o administrador inicial se os dois forem preenchidos.
- **UPLOADS_DIR**: pasta gravável; as fotos ficam nela e sobrevivem a reinícios.
- **CORS_ALLOWED_ORIGINS**: a origem do **frontend** exatamente como aparece no navegador
  (ex.: `http://IP:8090`). Mesmo com proxy reverso (mesma origem), o navegador envia o cabeçalho `Origin` nos POST/PUT/PATCH,
  então a origem pública precisa estar na lista.
- Se `8080`/`8081` estiverem ocupadas, troque `CARROS_PORT`/`LOGS_PORT` **e** o `config.js` do frontend.
- Filas: `paulo.lojacarro.logs` e `paulo.lojacarro.adm` (únicas do projeto). Para mudar, use `RABBITMQ_FILA_LOGS` e `RABBITMQ_FILA_ADM`.
  As aplicações **criam as filas** ao subir; se o usuário `aluno` não tiver permissão de *configure*, o log mostra
  `ACCESS_REFUSED` (veja a seção 10).

## 5. Subir as APIs

```bash
cd ~/lojacarro
./iniciar.sh                     # sobe logs-api e depois carros-api, em segundo plano
tail -f logs/carros-api.log      # procure "Started CarrosApplication"
```

Só o seu usuário é afetado: `parar.sh` encerra apenas os PIDs gravados em `logs/pids`. Para reiniciar: `./parar.sh && ./iniciar.sh`.

## 6. Publicar o frontend

```bash
cd ~/lojacarro && mkdir -p frontend && unzip -o frontend.zip -d frontend
nano frontend/config.js
```

Edite o `config.js` (não precisa recompilar):

```js
window.LOJACARRO_CONFIG = {
  API_URL: "http://IP-DO-SERVIDOR:8080",
  LOGS_URL: "http://IP-DO-SERVIDOR:8081"
}
```

Use o endereço que o **navegador** consegue acessar (nunca `localhost`, a menos que o navegador esteja no próprio servidor).
Se houver proxy reverso que repassa `/auth`, `/carros`, `/test-drives`, `/usuarios`, `/vendas`, `/contabilidade`, `/adm` à carros-api
e `/logs` à logs-api, deixe `API_URL: ""` e `LOGS_URL: ""`.

Como servir os arquivos (escolha conforme o servidor):

- **Nginx/Apache já configurado:** copie o conteúdo de `frontend/` para a pasta publicada indicada pelo professor.
- **Sem servidor web, em qualquer porta livre do seu usuário:** `cd ~/lojacarro/frontend && nohup python3 -m http.server 8090 > ../logs/frontend.log 2>&1 &`
  (então `CORS_ALLOWED_ORIGINS=http://IP:8090`).

O frontend usa rotas com `#` (ex.: `#/carros`) e caminhos relativos, então funciona na raiz ou em subdiretório, sem regra de reescrita.

## 7. Testar

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/carros                 # 200
curl -s http://localhost:8080/swagger-ui/index.html -o /dev/null -w "%{http_code}\n"  # 200 (documentação)
curl -s -X POST http://localhost:8080/auth/login -H 'Content-Type: application/json' \
     -d '{"email":"paulo@lojacarro.com","senha":"SENHA_DO_ADMIN"}'                    # devolve o token
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8081/logs                   # 401 (sem token)
```

No navegador: `http://IP:PORTA-DO-FRONTEND`.

## 8. Validar a auditoria (RabbitMQ → logs-api → MySQL)

1. Entre no frontend como administrador e cadastre um veículo.
2. Abra **Logs de auditoria** no menu: deve aparecer `CARRO_CRIADO` com horário, usuário e detalhes.
3. Nos logs: `grep "Evento enviado\|Publica" logs/carros-api.log` e `grep "Log salvo" logs/logs-api.log`.
4. No banco: `mysql -ualuno -p12345 paulo -e "SELECT acao,usuario,ocorrido_em FROM log_operacao ORDER BY recebido_em DESC LIMIT 5;"`.

## 9. Diferença entre a simulação local e a AWS

| Item | Simulação local (meu PC) | AWS (servidor do professor) |
|---|---|---|
| MySQL | XAMPP (MariaDB 10.4), banco `paulo`, usuário `aluno` criado por mim | MySQL do servidor, banco e usuário já criados |
| RabbitMQ | Contêiner Docker `lojacarro-rabbit` (3.13), usuário `aluno`, portas só em 127.0.0.1, dados em volume Docker | RabbitMQ já instalado no servidor (sem Docker, não alteramos nada) |
| Frontend | `python -m http.server` em `127.0.0.1:5180` | Servidor web/estático do professor ou da forma definida no dia |
| Scripts | `deploy/simulacao-local.ps1` (Windows) | `deploy/linux/iniciar.sh` |
| Variáveis | Definidas só no processo do script | `ambiente.env` carregado pelo `iniciar.sh` |
| Fotografias | `D:\Simulacao-LojaCarro\uploads` | `UPLOADS_DIR` no servidor |

Os **mesmos JARs** são usados nos dois ambientes; só mudam as variáveis de ambiente e o `config.js`.
Nenhum microsserviço depende de Docker.

## 10. Diagnóstico

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| `Access denied for user 'aluno'` | Senha/usuário errados ou usuário sem acesso ao banco | Conferir `DB_USERNAME`/`DB_PASSWORD`; testar `mysql -ualuno -p12345 paulo` |
| `Unknown database 'paulo'` | Banco com outro nome | Ajustar `DB_URL` (o aluno não precisa criar bancos: as APIs não usam `createDatabaseIfNotExist` quando `DB_URL` é informado) |
| `CREATE command denied` / `ALTER command denied` | Usuário sem permissão de criar tabelas | Pedir `GRANT` no banco ou rodar o DDL (veja `documentacao/criar-banco.sql` e `der.svg`) |
| `Connection refused` ao RabbitMQ | Porta/host errados ou serviço parado | Conferir `RABBITMQ_HOST/PORT`; `ss -ltn | grep 5672` |
| `ACCESS_REFUSED - Login was refused` | Usuário/senha do RabbitMQ errados | Tentar `admin`/`admin` (autorizado pelo professor) em `RABBITMQ_USERNAME/PASSWORD` |
| `ACCESS_REFUSED ... access to queue ... refused` / `NOT_ALLOWED` | Sem permissão de *configure* no vhost | Usar o usuário `admin` ou pedir a criação das filas `paulo.lojacarro.logs` e `paulo.lojacarro.adm` (duráveis) |
| `Port 8080 was already in use` | Outro aluno usa a porta | Trocar `CARROS_PORT`/`LOGS_PORT` e o `config.js` |
| `UnsupportedClassVersionError` | Java anterior ao 17 | Usar um Java 17+ (`java -version`) |
| `JWT_SECRET nao definido` / `deve ter pelo menos 32 caracteres` | Variável ausente ou curta | Preencher no `ambiente.env` |
| Erro de CORS no navegador (console) | Origem do frontend fora de `CORS_ALLOWED_ORIGINS` | Incluir `http://IP:PORTA` exatamente igual e reiniciar a carros-api e a logs-api |
| Frontend chama `localhost` | `config.js` não ajustado | Editar `frontend/config.js` e recarregar com Ctrl+F5 |
| 401 | Token ausente, expirado (60 min) ou inválido | Fazer login de novo |
| 403 | Perfil sem permissão (ex.: cliente em `/usuarios` ou `/logs`) | Entrar como administrador |
| 404 | Rota errada, ou dado de outro cliente (propositalmente 404) | Conferir o caminho e o dono do registro |
| 500 | Erro interno | `tail -n 100 logs/carros-api.log` e ler a exceção |
| Fotos não carregam | `UPLOADS_DIR` sem permissão ou `API_URL` errado no `config.js` | `ls -ld $UPLOADS_DIR`; abrir `http://IP:8080/carros/ID/foto` direto |
| Logs não aparecem | logs-api parada, fila errada ou `JWT_SECRET` diferente | Ver `logs/logs-api.log`; conferir `RABBITMQ_FILA_LOGS` iguais nas duas APIs |
| Frontend sem comunicação com a API | API fora do ar, porta bloqueada no *security group* ou `config.js` errado | `curl http://IP:8080/carros` de fora; conferir a porta liberada |

Comportamento com RabbitMQ indisponível: a operação continua funcionando (o dado é salvo no MySQL), o erro de publicação
aparece no log da carros-api e **o registro de auditoria daquela operação é perdido** (não há reenvio).
