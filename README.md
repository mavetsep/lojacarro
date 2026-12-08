# LojaCarro

Sistema web de gerenciamento de uma loja de veículos, desenvolvido individualmente no IFRN por **Paulo** como trabalho final da disciplina.
O visitante consulta o catálogo com fotografias, o cliente cria conta e agenda test drives, e a equipe da loja gerencia veículos, agendamentos e vendas e acompanha os logs de auditoria.
São dois microsserviços Java (Spring Boot) que se comunicam por RabbitMQ, um banco MySQL e um frontend React.

> **Situação da publicação:** o sistema **ainda não foi publicado** no servidor do professor. O endereço da aplicação publicada será informado aqui após a demonstração.
> **Endereço publicado: _a informar_**.

## Sumário
[Tecnologias](#tecnologias) · [Arquitetura](#arquitetura) · [Estrutura](#estrutura-do-projeto) · [Funcionalidades](#funcionalidades) · [MySQL e RabbitMQ](#mysql-e-rabbitmq) · [Criação do banco](#criação-do-banco) ·
[Execução no Windows](#execução-no-windows) · [`.env`](#arquivo-env) · [Demonstração](#usuários-e-veículos-de-demonstração) · [Fotografias](#fotografias) · [API](#documentação-da-api) ·
[Testes](#testes) · [Publicação](#publicação-no-servidor) · [Limitações](#limitações-conhecidas)

## Tecnologias

| Componente | Tecnologia |
|---|---|
| Backend | Java 17 (compilado com JDK 21), Spring Boot 3.5.7, Spring Data JPA/Hibernate, Bean Validation |
| Segurança | Spring Security, JWT (HS256), BCrypt |
| Banco de dados | MySQL (testado também com MariaDB 10.4); H2 em memória somente nos testes |
| Mensageria | RabbitMQ (Spring AMQP) |
| Frontend | React 18 + Vite 6 (frontend livre, conforme a tabela de tecnologias do trabalho) |
| Testes | JUnit 5, Mockito, Spring Boot Test, MockMvc, Selenium WebDriver; cobertura com JaCoCo |
| API | Swagger UI (springdoc-openapi) |

## Arquitetura

![Arquitetura](documentacao/arquitetura.png)

- **carros-api** (porta 8080): regras de negócio, segurança (JWT, perfis, CORS), veículos, fotografias, test drives, usuários e vendas. Depois de cada operação confirmada no banco, **publica um evento** na fila `paulo.lojacarro.logs` (*producer*).
- **logs-api** (porta 8081): **consome** a fila, grava o log (horário, usuário, ação e detalhes) e oferece `GET /logs` somente ao administrador (*consumer*).
- **MySQL**: banco `paulo`. A carros-api cria `usuario`, `carro`, `test_drive`, `venda`, `movimentacao` e `operacao_adm`; a logs-api cria `log_operacao`.
- **RabbitMQ**: filas duráveis `paulo.lojacarro.logs` e `paulo.lojacarro.adm`.
- **Frontend**: arquivos estáticos entregues pela própria carros-api. **Fotografias**: arquivos em `UPLOADS_DIR`, com o nome guardado no banco.

Diagrama entidade-relacionamento: ![DER](documentacao/der.png)

## Estrutura do projeto

```
carros-api/       microsserviço principal (controllers, services, repository, model, dto, security, messaging, config)
logs-api/         microsserviço de auditoria (consumer RabbitMQ e GET /logs)
frontend/         React + Vite
selenium-tests/   testes de tela
deploy/           exemplo de .env (entrega/) e scripts opcionais
documentacao/     DEPLOY.md, ENDPOINTS.md, RESULTADOS-TESTES.md, criar-banco.sql, DER e arquitetura
```

## Funcionalidades

- **Veículos:** cadastro, edição, consulta, listagem, busca por marca e modelo, filtros (preço, ano, combustível, câmbio e outros, na API), situação (`DISPONIVEL`, `RESERVADO`, `VENDIDO`) e exclusão lógica.
- **Fotografias:** envio e substituição, com validação no backend (JPG/JPEG, PNG ou WebP, até 5 MB, tipo conferido pelo conteúdo).
- **Usuários:** cadastro público (sempre CLIENT), login com JWT, senhas em BCrypt, perfis ADMIN, GERENTE, VENDEDOR e CLIENT, e proteção de rotas e dos dados de cada usuário.
- **Test drive:** 30 minutos por agendamento; conflito de horário impedido no backend (inclusive em requisições simultâneas); regras de data e expediente; cancelamento que libera o horário; consulta dos próprios agendamentos (cliente) e de todos (equipe).
- **Vendas:** a venda marca o veículo como `VENDIDO` e cancela os test drives futuros dele.
- **Logs de auditoria:** microsserviço separado, comunicação por RabbitMQ e tela "Logs de auditoria" para o administrador.
- **Dados de demonstração** opcionais (usuários e veículos com fotografias que acompanham o JAR).

## MySQL e RabbitMQ

A infraestrutura (MySQL e RabbitMQ) **já existe no servidor** e não é alterada pelo sistema. Valores informados pelo professor:

| | Host | Porta | Banco / vhost | Usuário | Senha |
|---|---|---|---|---|---|
| MySQL | `localhost` | `3306` | banco `paulo` | `aluno` | `12345` |
| RabbitMQ | `localhost` | `5672` | vhost `/` | `aluno` | `12345` |

Se estiverem em outro computador, basta trocar o IP em `DB_HOST` e `RABBITMQ_HOST` no `.env` (sem recompilar).
As **tabelas** são criadas automaticamente pelo Hibernate quando os JARs iniciam (não há dump para importar) e as **filas** são declaradas automaticamente pelos JARs.

## Criação do banco

O banco `paulo` precisa existir antes de iniciar os JARs. O arquivo `criar-banco.sql` o cria se ainda não existir (não apaga nada e não altera usuários, senhas nem permissões):

```sql
CREATE DATABASE IF NOT EXISTS paulo
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

O comando `mysql` precisa estar no PATH; se não estiver, use o caminho completo do `mysql.exe` da instalação do MySQL. Ajuste o caminho do arquivo para a pasta usada no servidor.

**Interativo (igual no CMD e no PowerShell)** — a senha é pedida:
```
mysql -h localhost -P 3306 -u aluno -p
```
e, dentro do MySQL (use barras normais `/`):
```
SOURCE D:/Entrega-Final-LojaCarro/criar-banco.sql;
```

**Em uma única linha:**

- **CMD:**
  ```
  mysql -h localhost -P 3306 -u aluno -p < "D:\Entrega-Final-LojaCarro\criar-banco.sql"
  ```
- **PowerShell** (o operador `<` não funciona no PowerShell; use o CMD por dentro):
  ```
  cmd /c 'mysql -h localhost -P 3306 -u aluno -p < "D:\Entrega-Final-LojaCarro\criar-banco.sql"'
  ```

**MySQL Workbench:** conecte com o usuário `aluno`, abra o arquivo (*File > Open SQL Script*) e execute (ícone de raio).

Se o usuário `aluno` **não tiver permissão para criar bancos**, solicite ao professor a disponibilização do banco `paulo`.

## Execução no Windows

**Pasta de entrega:** `carros-api.jar`, `logs-api.jar`, `frontend.zip`, `.env`, `criar-banco.sql` e `README.md`.
**Pré-requisitos:** Java **17 ou superior** (os JARs foram compilados para Java 17 e testados com Java 21.0.12), MySQL e RabbitMQ em execução. Não é preciso Maven, Node, IntelliJ, Docker nem scripts.

1. Confira o Java: `java -version`.
2. Crie o banco, se necessário (seção anterior).
3. **Extraia o frontend:** extraia o `frontend.zip` para uma pasta chamada `frontend` **ao lado dos JARs** (botão direito > *Extrair tudo...*, ou no PowerShell `Expand-Archive frontend.zip -DestinationPath frontend`). Deve existir `frontend\index.html`.
4. **Configure** o `.env` (próxima seção) e, se o site for aberto de **outro computador**, o `frontend\config.js` (veja abaixo).
5. Em **dois terminais** (CMD ou PowerShell), abertos **na pasta de entrega** (`cd C:\LojaCarro`, por exemplo):
   ```
   java -jar logs-api.jar
   ```
   ```
   java -jar carros-api.jar
   ```
6. Abra **http://localhost:8080**. Para encerrar, `Ctrl+C` em cada terminal; depois de editar o `.env`, reinicie os JARs.

No primeiro início em banco novo, o log da carros-api mostra `Usuarios de demonstracao: 4 criado(s)` e `Veiculos de demonstracao: 5 criado(s)`.

**Acesso de outro computador:** no `frontend\config.js`, troque `localhost` pelo IP do computador dos JARs em `LOGS_URL` (`API_URL` fica vazio: o site e a API têm o mesmo endereço); inclua a origem usada no navegador (ex.: `http://IP:8080`) em `CORS_ALLOWED_ORIGINS`;
as portas 8080 e 8081 precisam estar acessíveis. O sistema não altera firewall nem regras de rede. O navegador conversa só com as APIs; MySQL e RabbitMQ são acessados apenas pelos JARs.

## Arquivo `.env`

Fica **na pasta dos JARs** e é carregado automaticamente pelos dois (`spring.config.import=optional:file:./.env[.properties]`). Formato `CHAVE=VALOR`, sem aspas nem espaços nas pontas, caminhos com `/`, sem chaves vazias. Variáveis de ambiente do sistema têm prioridade.
O `.env` real **não é versionado**; há um modelo em `deploy/entrega/.env.exemplo`. Mudou algo? Reinicie os JARs.

```
DB_HOST=localhost
DB_PORT=3306
DB_NAME=paulo
DB_USERNAME=aluno
DB_PASSWORD=12345
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=aluno
RABBITMQ_PASSWORD=12345
RABBITMQ_VHOST=/
RABBITMQ_FILA_LOGS=paulo.lojacarro.logs
RABBITMQ_FILA_ADM=paulo.lojacarro.adm
JWT_SECRET=<segredo aleatório com 32 ou mais caracteres; o mesmo .env vale para os dois JARs>
DEMO_USERS_ENABLED=true
DEMO_USERS_PASSWORD=<senha de demonstração>
DEMO_CARS_ENABLED=true
CARROS_PORT=8080
LOGS_PORT=8081
UPLOADS_DIR=./uploads
CORS_ALLOWED_ORIGINS=http://localhost:8080,http://127.0.0.1:8080
```

| Variável | Uso |
|---|---|
| `DB_*` (ou `DB_URL`, `DB_PARAMS`) | conexão com o MySQL (carros-api e logs-api) |
| `RABBITMQ_*`, `RABBITMQ_FILA_LOGS`, `RABBITMQ_FILA_ADM` | conexão e filas do RabbitMQ |
| `JWT_SECRET` | obrigatório (mínimo 32 caracteres) e **igual nos dois serviços**; gere um próprio |
| `JWT_EXPIRATION_MINUTES` | validade do token (padrão 60) |
| `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | administrador inicial opcional |
| `DEMO_USERS_ENABLED`, `DEMO_USERS_PASSWORD`, `DEMO_CARS_ENABLED` | dados de demonstração (desligados por padrão) |
| `CARROS_PORT`, `LOGS_PORT` | portas (padrão 8080 e 8081) |
| `UPLOADS_DIR`, `FRONTEND_DIR` | pasta das fotografias (criada automaticamente) e do site (padrão `./frontend`) |
| `CORS_ALLOWED_ORIGINS` | origens do site autorizadas, separadas por vírgula |

## Usuários e veículos de demonstração

> **Atenção:** credenciais **exclusivamente acadêmicas**, para a demonstração do trabalho. **Não use em produção.**

Com `DEMO_USERS_ENABLED=true` e `DEMO_CARS_ENABLED=true`, o `carros-api.jar` cria os dados abaixo sozinho em um banco novo, **uma única vez**: o que já existe não é alterado, senhas não são redefinidas, veículo excluído não volta e veículo vendido não volta a `DISPONIVEL`.

| Usuário | E-mail | Perfil | Senha de demonstração |
|---|---|---|---|
| Paulo | paulo@lojacarro.com | ADMIN | `teste12345` |
| Lucas | lucas@lojacarro.com | GERENTE | `teste12345` |
| Brunno | brunno@lojacarro.com | VENDEDOR | `teste12345` |
| Emanuel | emanuel@lojacarro.com | CLIENT | `teste12345` |

A senha vem de `DEMO_USERS_PASSWORD` no `.env`; não há senha no código nem nos JARs, e no banco ela fica em BCrypt.

| Veículo | Ano | Preço |
|---|---|---|
| Peugeot 208 | 2014 | R$ 35.900 |
| Chevrolet Corsa Classic | 2012 | R$ 24.900 |
| Nissan Sentra | 2012 | R$ 34.900 |
| Toyota Corolla | 2020 | R$ 109.900 |
| Ford Focus Hatch | 2018 | R$ 65.900 |

Perfis: **ADMIN** acessa tudo (inclusive financeiro e logs); **GERENTE** e **VENDEDOR** gerenciam veículos, agendamentos, usuários e vendas; **CLIENT** consulta veículos e agenda e cancela os próprios test drives.

## Fotografias

- As cinco fotografias iniciais ficam **dentro do `carros-api.jar`**. Ao cadastrar cada veículo de demonstração, o sistema as copia para `UPLOADS_DIR` com o mesmo mecanismo do upload (tipo verificado pelo conteúdo, limite de 5 MB, nome gerado por UUID). No banco fica só o nome do arquivo (sem BLOB).
- Fotografias enviadas pelo frontend (novo veículo ou substituição) também vão para `UPLOADS_DIR`, nunca para dentro do JAR, e permanecem após reiniciar.
- O computador que executa os JARs não precisa da pasta original das imagens.

## Documentação da API

Swagger UI: **http://localhost:8080/swagger-ui/index.html** (faça `POST /auth/login`, copie o `token` e use **Authorize**). Tabela de endpoints, perfis e códigos HTTP: `documentacao/ENDPOINTS.md`. A logs-api expõe `GET /logs` (somente ADMIN).

## Testes

Pré-requisitos: JDK 17+ (cada projeto tem o Maven Wrapper) e o navegador Microsoft Edge (testes de tela). Execute **no PowerShell, a partir da raiz do repositório**:

```powershell
cd carros-api
.\mvnw clean verify                       # unitários + integração (H2 em memória) + relatório JaCoCo
cd ..\logs-api
.\mvnw clean verify
cd ..
.\selenium-tests\rodar-selenium.ps1       # testes de tela (ambiente isolado com H2)
```

No CMD, use `mvnw clean verify` (sem `.\`). Um teste específico (dentro de `carros-api`): `.\mvnw test -Dtest="TestDriveIT#conflitoDeHorario"`.
Um teste de tela visível (na raiz): `.\selenium-tests\rodar-selenium.ps1 -Visivel -Teste "TestDriveTest#clienteAgendaTestDrive"`. Os testes não usam o MySQL nem o RabbitMQ reais.

**Resultados (07/12/2026): 167 testes aprovados, 0 falhas, 0 erros, 0 ignorados.**

| Tipo | Ferramentas | Testes | Aprovados |
|---|---|---|---|
| Unitários | JUnit 5, Mockito | 24 | 24 |
| Integração | Spring Boot Test, MockMvc, H2 | 91 | 91 |
| Tela (frontend) | Selenium | 52 | 52 |

**Cobertura de linhas (JaCoCo):** carros-api **79,9%** (702/879) e logs-api **96,6%** (115/119); branches 64,7% e 61,1%. Relatório: `target/site/jacoco/index.html` de cada módulo. Detalhes: `documentacao/RESULTADOS-TESTES.md`.

## Publicação no servidor

Guia completo em `documentacao/DEPLOY.md`. Resumo: copiar a pasta de entrega; conferir Java, MySQL e RabbitMQ; criar o banco (`criar-banco.sql`); **extrair o `frontend.zip`**; ajustar o `.env` (e o `config.js`, se o acesso for de outro computador);
executar `java -jar logs-api.jar` e `java -jar carros-api.jar` em dois terminais; abrir o sistema, entrar com os usuários de demonstração e conferir veículos, fotografias, cadastro de veículo e a tela de logs.

## Limitações conhecidas

- A **publicação ainda não foi realizada**; versões e permissões do MySQL, RabbitMQ e Java do servidor do professor são desconhecidas (o usuário precisa criar tabelas e filas).
- Não há grade visual de **horários disponíveis**: os horários são de 30 em 30 minutos e a disponibilidade é verificada na confirmação do agendamento.
- A interface não tem filtros de faixa de preço e ano nem de data e veículo nos agendamentos (a API tem); o indicador de carregamento é discreto.
- Um veículo pode ser cadastrado **sem fotografia** (o envio é uma segunda etapa).
- O banco **não tem chaves estrangeiras físicas** (relacionamentos lógicos); o frontend é um único `App.jsx` com subcomponentes.
- Se o RabbitMQ estiver indisponível, a operação continua, mas o **log daquela operação é perdido**; consultas e falhas de login não são auditadas.
- O logout é feito no navegador; o JWT emitido vale até expirar. Os JARs foram testados apenas com Java 21; os testes de tela, apenas no Edge.

## Documentos e diagramas

`documentacao/DEPLOY.md` · `documentacao/ENDPOINTS.md` · `documentacao/RESULTADOS-TESTES.md` · `documentacao/criar-banco.sql` · `documentacao/der.png` e `der.svg` · `documentacao/arquitetura.png` e `arquitetura.svg`.
