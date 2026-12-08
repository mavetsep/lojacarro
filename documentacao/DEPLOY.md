# Guia de publicação (Windows 11 em primeiro lugar; Linux como alternativa)

A demonstração será feita em um computador **Windows 11** com MySQL e RabbitMQ já instalados (infraestrutura do professor,
que **não será alterada** por nós). Nada abaixo cria contêineres, instala o RabbitMQ ou altera usuários do MySQL.

## 1. O que levar (pasta `D:\Entrega-Final-LojaCarro\windows`)

| Arquivo | Função |
|---|---|
| `carros-api.jar`, `logs-api.jar` | os dois microsserviços (Spring Boot executáveis; exigem **Java 17 ou superior**) |
| `frontend.zip` | site React compilado |
| `configuracao.env` | **todas** as configurações (editável, sem recompilar) |
| `iniciar.ps1`, `parar.ps1`, `status.ps1` (e atalhos de dois cliques `iniciar.bat`, `parar.bat`, `status.bat`) | scripts de execução |
| `comum.ps1`, `servidor-frontend.ps1` | apoio (servidor estático em PowerShell) |
| `LEIA-ME.txt` | instruções curtas |

Requisitos no computador: **Java 17+** (`java -version`), MySQL e RabbitMQ ligados. **Não é necessário**: IntelliJ, Maven, código-fonte,
Docker, Node.js, Python, Apache, Nginx, XAMPP ou Bash. O frontend é servido por um mini-servidor em PowerShell 5.1 (já vem no Windows 11).

Java mínimo: os JARs foram compilados para a classe versão 61 (**Java 17**). Foram testados somente com Java 21 (único instalado aqui).

## 2. Passo a passo no dia da apresentação

**Valores que precisamos preencher no `configuracao.env`:**

| Pergunta ao professor / ao computador | Variável | Valor padrão já preenchido |
|---|---|---|
| MySQL está nesta máquina? Se não, qual o IP? | `DB_HOST` | `localhost` |
| Porta do MySQL | `DB_PORT` | `3306` |
| Nome do banco | `DB_NAME` | `paulo` |
| Usuário e senha do MySQL | `DB_USERNAME`, `DB_PASSWORD` | `aluno` / `12345` |
| RabbitMQ está nesta máquina? Se não, qual o IP? | `RABBITMQ_HOST` | `localhost` |
| Porta do RabbitMQ | `RABBITMQ_PORT` | `5672` |
| Usuário e senha do RabbitMQ (e *virtual host*) | `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `RABBITMQ_VHOST` | `aluno` / `12345` (alternativa: `admin` / `admin`), `/` |
| Senha do administrador do sistema | `ADMIN_PASSWORD` | **trocar** |
| Portas 8080, 8081 e 8090 estão livres? | `CARROS_PORT`, `LOGS_PORT`, `FRONTEND_PORT` | `8080`, `8081`, `8090` |
| O navegador roda nesta máquina? Se não, IP desta máquina | `FRONTEND_API_URL`, `FRONTEND_LOGS_URL`, `CORS_ALLOWED_ORIGINS` | `localhost` |

Não é preciso preencher: `JWT_SECRET` (vazio = o `iniciar.ps1` gera um na primeira execução) e `UPLOADS_DIR` (padrão `dados\fotos`, relativo à pasta).

**Sequência:**

1. Copiar a pasta `windows` para o computador (por exemplo `C:\LojaCarro`) — pendrive, rede ou o meio que o professor indicar.
2. Conferir: `java -version` (17 ou maior). Conferir se o MySQL e o RabbitMQ estão ligados.
3. Editar `configuracao.env` conforme a tabela.
4. Dois cliques em `iniciar.bat` (ou, no PowerShell da pasta: `powershell -ExecutionPolicy Bypass -File .\iniciar.ps1`).
5. `powershell -ExecutionPolicy Bypass -File .\status.ps1` → tudo **OK**.
6. Abrir `http://localhost:8090`, entrar como administrador e seguir o roteiro (cadastrar veículo → ver em **Logs de auditoria**).
7. Ao terminar: `powershell -ExecutionPolicy Bypass -File .\parar.ps1` (encerra só os processos desta pasta).

## 3. IP do RabbitMQ/MySQL × IP das APIs (não confundir)

- `DB_HOST` e `RABBITMQ_HOST` são vistos **pelos JARs**. Mesma máquina → `localhost`; outra máquina → o IP dela.
- `FRONTEND_API_URL` e `FRONTEND_LOGS_URL` são vistos **pelo navegador** (vão para o `config.js`). Mesma máquina → `localhost`;
  navegador em outro computador → IP **desta** máquina.
- O navegador nunca fala com o MySQL nem com o RabbitMQ.
- `CORS_ALLOWED_ORIGINS` = endereço do **site** como aparece na barra do navegador (`http://localhost:8090`). Mesmo com proxy reverso
  (mesma origem) o navegador envia `Origin` nos POST/PUT/PATCH, então a origem precisa estar na lista.
- Se mudar uma porta, ajuste também `FRONTEND_*_URL` e `CORS_ALLOWED_ORIGINS`.
- Acesso de outro computador: `FRONTEND_ESCUTA=todos` (PowerShell como administrador) e liberar as portas no firewall do Windows.

## 4. Variáveis de ambiente dos JARs (nomes exatos)

Ambos os JARs leem as mesmas variáveis (o `iniciar.ps1` as define só para os processos filhos; nada global é alterado).
Também funcionam como variáveis do Windows (`$env:NOME`) ou argumentos `--propriedade` se rodar `java -jar` manualmente.

| Variável | carros-api | logs-api | Padrão interno |
|---|:-:|:-:|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | sim | sim | `localhost`, `3306`, `loja_carros` / `loja_logs` |
| `DB_URL` (URL JDBC completa; substitui as três) e `DB_PARAMS` (ex.: `?useSSL=false`) | sim | sim | vazio |
| `DB_USERNAME`, `DB_PASSWORD` | sim | sim | `root`, vazio |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST` | sim | sim | `localhost`, `5672`, `/` |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | sim | sim | usuário de desenvolvimento |
| `RABBITMQ_FILA_LOGS` | sim | sim | `paulo.lojacarro.logs` |
| `RABBITMQ_FILA_ADM` | sim | — | `paulo.lojacarro.adm` |
| `SERVER_PORT` | sim | sim | `8080` / `8081` |
| `JWT_SECRET` (mín. 32 caracteres, **igual** nos dois) | sim | sim | obrigatório |
| `JWT_EXPIRATION_MINUTES` | sim | — | `60` |
| `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | sim | — | vazio (não cria administrador) |
| `UPLOADS_DIR` | sim | — | `./uploads` |
| `CORS_ALLOWED_ORIGINS` | sim | sim | `http://localhost:5173,http://127.0.0.1:5173` |

Nenhum endereço está fixo no código. As tabelas são criadas pelo Hibernate (`ddl-auto=update`) no banco informado; o banco **precisa existir**
(as APIs não o criam) e o usuário precisa poder criar tabelas e índices nele.

## 5. Se algo falhar

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| `O MySQL nao responde em ...` | host/porta errados ou MySQL desligado | corrigir `DB_HOST`/`DB_PORT` |
| `Access denied for user` | usuário/senha errados | corrigir `DB_USERNAME`/`DB_PASSWORD` |
| `Unknown database` | banco inexistente | corrigir `DB_NAME` (o script não cria bancos) |
| `CREATE/ALTER command denied` | usuário sem permissão de criar tabelas | pedir permissão no banco |
| `O RabbitMQ nao responde em ...` | host/porta errados | corrigir `RABBITMQ_HOST`/`RABBITMQ_PORT` |
| `ACCESS_REFUSED - Login was refused` | usuário/senha do RabbitMQ | tentar `admin`/`admin` (autorizado pelo professor) |
| `ACCESS_REFUSED ... access to queue` / `NOT_ALLOWED` | sem permissão de *configure* no vhost | usar `admin` ou pedir a criação das filas `paulo.lojacarro.logs` e `paulo.lojacarro.adm` (duráveis) |
| `A porta ... ja esta em uso` | outro programa usa a porta | mudar a porta e os `FRONTEND_*_URL`/CORS |
| `Java N encontrado ... exigem Java 17` | Java antigo | instalar Java 17+ ou apontar `JAVA_EXE` |
| `JWT_SECRET ... pelo menos 32 caracteres` | segredo curto | deixar vazio para gerar |
| Erro de CORS (F12 no navegador) | origem do site ≠ `CORS_ALLOWED_ORIGINS` | igualar e reiniciar |
| Site abre sem veículos/fotos | `FRONTEND_API_URL` errado | corrigir, reiniciar e Ctrl+F5 |
| 401 / 403 / 404 / 500 | token expirado (60 min) / perfil sem permissão / dado de outro cliente / erro interno | novo login / entrar como ADMIN / — / ler `logs\carros-api.log` |
| Logs de auditoria vazios | logs-api parada, filas diferentes ou `JWT_SECRET` diferente | `status.ps1`; ver `logs\logs-api.log` |

Com o RabbitMQ indisponível, as operações continuam (o dado é salvo no MySQL), o erro de publicação aparece no `logs\carros-api.log` e o
registro de auditoria daquela operação é **perdido** (não há reenvio).

## 6. Simulação local × servidor do professor

| Item | Simulação (meu PC) | Servidor do professor |
|---|---|---|
| MySQL | XAMPP (MariaDB 10.4), banco `paulo`, usuário `aluno` criado por mim | o do professor, banco e usuário já existentes |
| RabbitMQ | contêiner Docker `lojacarro-rabbit` (3.13), portas só em 127.0.0.1, dados em volume | o do professor (sem Docker, não alteramos nada) |
| Execução | `deploy\simulacao-local.ps1` e `deploy\windows\*` | `iniciar.ps1` da pasta `windows` |
| Frontend | mini-servidor PowerShell ou `python http.server` | mini-servidor PowerShell do pacote (ou o que o professor indicar) |

Os **mesmos JARs** rodam nos dois: mudam só o `configuracao.env`. Nenhum microsserviço depende de Docker.
Versão do MySQL/RabbitMQ do professor: **desconhecida** (campo a preencher).

## 7. Alternativas para servir o frontend (se o PowerShell estiver restrito)

1. **Mini-servidor do pacote** (padrão, só PowerShell 5.1).
2. **IIS** (recurso do Windows, se já habilitado): criar um site apontando para a pasta `frontend` e ajustar `FRONTEND_API_URL`/CORS.
3. **Nginx/Apache/Node/Python**, se já existirem no computador: servir a pasta `frontend` (o site usa rotas com `#` e caminhos relativos,
   sem regras de reescrita). Ex.: `python -m http.server 8090 --directory frontend`.

Para ajustar o endereço das APIs manualmente, edite `frontend\config.js` (o `iniciar.ps1` o regrava a cada execução com os valores do `configuracao.env`).

## 8. Validar a auditoria (RabbitMQ → logs-api → MySQL)

1. Entrar como administrador e cadastrar um veículo.
2. Menu **Logs de auditoria** → **Atualizar**: aparece `CARRO_CRIADO` com horário, usuário e detalhes.
3. `logs\carros-api.log` ("Evento enviado") e `logs\logs-api.log` ("Log salvo").
4. No MySQL: `SELECT acao, usuario, ocorrido_em FROM log_operacao ORDER BY recebido_em DESC LIMIT 5;`

## 9. Alternativa Linux

Arquivos em `deploy/linux`: `ambiente.exemplo.env`, `iniciar.sh`, `parar.sh` (mesmas variáveis, `CARROS_PORT`/`LOGS_PORT` no lugar de `SERVER_PORT`).
Passos: copiar os JARs e o `frontend.zip`; `cp ambiente.exemplo.env ambiente.env` e editar; `./iniciar.sh`; `unzip frontend.zip -d frontend`,
editar `frontend/config.js` e servir a pasta com o servidor web disponível (ou `python3 -m http.server 8090`); `./parar.sh` para encerrar.
Mesmo diagnóstico da seção 5. Não validado neste projeto em Linux (apenas os JARs em Windows).

## 10. Dados que ainda não conhecemos (não inventados)

| Dado | Valor |
|---|---|
| Computador do professor: Windows 11 (confirmado) — como receberemos os arquivos | `________` |
| Versão do Java instalada | `________` |
| MySQL: versão, IP/porta e se o banco `paulo` já existe | `________` |
| RabbitMQ: versão, IP/porta, usuário/senha e permissões | `________` |
| Portas 8080/8081/8090 livres? | `________` |
| Navegador na mesma máquina? | `________` |
