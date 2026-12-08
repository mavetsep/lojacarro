# Guia de execução e publicação (Windows 11; Linux funciona igual)

Os dois microsserviços rodam direto pelo terminal, com `java -jar`, lendo um arquivo `.env` que fica na **pasta de execução**.
Nenhum script (.bat/.ps1/.sh) é necessário. Nada abaixo cria contêineres, instala o RabbitMQ ou altera usuários do MySQL do professor.

## 1. Pasta de entrega

```
carros-api.jar     microsserviço principal (porta 8080)
logs-api.jar       microsserviço de logs de auditoria (porta 8081)
frontend.zip       site React compilado
.env               configuração (hosts, portas, senhas, filas, JWT, demonstração, CORS)
criar-banco.sql    cria o banco "paulo" (somente se ainda não existir)
README.md          (depois da aprovação)
```

## 2. Pré-requisitos no computador

- **Java 17 ou superior** (`java -version`). Os JARs foram compilados para Java 17 e testados com Java 21.
- **MySQL** ligado, com o banco `paulo` e o usuário `aluno` (ver seção 7 se o banco não existir).
- **RabbitMQ** ligado, com o usuário `aluno`.
- Portas **8080** e **8081** livres (ou outras, no `.env`).

Não é necessário: IntelliJ, Maven, código-fonte, Docker, Node.js, Python, Apache, Nginx nem XAMPP.

## 3. Executar

Copie a pasta para o computador (por exemplo `C:\LojaCarro`). Em **dois terminais** (PowerShell ou Prompt de Comando), **dentro dessa pasta**:

```
java -jar logs-api.jar
```
```
java -jar carros-api.jar
```

Para encerrar, `Ctrl+C` em cada terminal. Cada JAR usa a porta padrão (8081 e 8080) e lê o `.env` do diretório atual — por isso é preciso
entrar na pasta antes (`cd C:\LojaCarro`). Se editar o `.env`, pare e inicie de novo; não é preciso recompilar nada.

## 4. O arquivo `.env`

Formato `CHAVE=VALOR`, sem aspas e sem espaços nas pontas; `#` inicia comentário. **Não deixe chave com valor vazio** (comente a linha).
Variáveis de ambiente do Windows com o mesmo nome têm prioridade sobre o `.env`. Valores prontos (professor): banco `paulo`, MySQL `aluno`/`12345`,
RabbitMQ `aluno`/`12345`, hosts `localhost`, portas 3306 e 5672, vhost `/`.

| Variável | carros-api | logs-api | Exemplo / padrão |
|---|:-:|:-:|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | sim | sim | `localhost`, `3306`, `paulo` |
| `DB_USERNAME`, `DB_PASSWORD` | sim | sim | `aluno`, `12345` |
| `DB_URL` (URL JDBC completa; substitui as três primeiras), `DB_PARAMS` | sim | sim | opcionais |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST` | sim | sim | `localhost`, `5672`, `/` |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | sim | sim | `aluno`, `12345` (padrão interno: `guest`/`guest`) |
| `RABBITMQ_FILA_LOGS` | sim | sim | `paulo.lojacarro.logs` |
| `RABBITMQ_FILA_ADM` | sim | — | `paulo.lojacarro.adm` |
| `JWT_SECRET` (mín. 32 caracteres) | sim | sim | **obrigatório; o mesmo arquivo = o mesmo segredo nos dois** |
| `JWT_EXPIRATION_MINUTES` | sim | — | `60` |
| `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | sim | — | administrador inicial (opcional; criado só se e-mail e senha existirem e o e-mail ainda não estiver cadastrado) |
| `DEMO_USERS_ENABLED`, `DEMO_USERS_PASSWORD` | sim | — | `true` / senha de demonstração: cria Paulo, Lucas, Brunno e Emanuel (padrão: desligado) |
| `DEMO_CARS_ENABLED` | sim | — | `true`: cria os 5 veículos de demonstração com fotos do JAR (padrão: desligado) |
| `CARROS_PORT` / `LOGS_PORT` | sim / — | — / sim | `8080` / `8081` (`SERVER_PORT` também funciona, mas não use no `.env` compartilhado) |
| `UPLOADS_DIR` | sim | — | `./uploads` (use `/` mesmo no Windows) |
| `FRONTEND_DIR` | sim | — | `./frontend` (pasta do site) |
| `CORS_ALLOWED_ORIGINS` | sim | sim | `http://localhost:8080,http://127.0.0.1:8080` |

Mudar o IP do MySQL ou do RabbitMQ = editar `DB_HOST` / `RABBITMQ_HOST` e reiniciar os JARs.
Não há senha privada no código: sem `JWT_SECRET` os JARs não iniciam, e sem `ADMIN_EMAIL`/`ADMIN_PASSWORD` nenhum administrador é criado.
O banco **precisa existir**; as tabelas são criadas pelos JARs (o usuário precisa poder criar tabelas e índices nele).

## 5. Frontend compilado no Windows 11 (sem servidor de desenvolvimento)

O `frontend.zip` contém `index.html`, `config.js` e `assets/` (rotas com `#`, caminhos relativos: funciona na raiz ou em subpasta, sem regras de reescrita).

**Opção A (recomendada, não instala nada): a própria carros-api entrega o site.**

1. Extraia o `frontend.zip` para uma pasta chamada `frontend` ao lado dos JARs (botão direito > *Extrair tudo...*, ou
   `Expand-Archive frontend.zip -DestinationPath frontend`). Resultado: `C:\LojaCarro\frontend\index.html`.
2. Inicie os JARs como na seção 3 e abra **http://localhost:8080** no navegador.
3. O `frontend\config.js` já vem com `API_URL: ""` (mesmo endereço do site) e `LOGS_URL: "http://localhost:8081"`.

**Outro computador acessando o site:** abra `http://IP-DO-COMPUTADOR:8080`, edite `frontend\config.js` com
`LOGS_URL: "http://IP-DO-COMPUTADOR:8081"`, ponha `CORS_ALLOWED_ORIGINS=http://IP-DO-COMPUTADOR:8080` no `.env` e reinicie.
As portas 8080 e 8081 precisam estar liberadas no firewall do Windows (não alteramos o firewall nem a infraestrutura do professor).
O navegador fala só com as duas APIs, nunca com o MySQL nem com o RabbitMQ (`DB_HOST`/`RABBITMQ_HOST` são vistos pelos JARs, não pelo navegador).

**Opção B: outro servidor web que já exista no computador.** Aponte-o para a pasta extraída (IIS: novo site com a pasta; Nginx/Apache: `root`;
Python: `python -m http.server 8090 --directory frontend`; Node: `npx serve frontend -l 8090`). Nesse caso edite `frontend\config.js` com
`API_URL: "http://localhost:8080"` e `LOGS_URL: "http://localhost:8081"` e ponha a origem do site (`http://localhost:8090`) em `CORS_ALLOWED_ORIGINS`.

## Dados de demonstração (usuários e veículos iniciais)

Só para a apresentação acadêmica, habilitados explicitamente no `.env` (`DEMO_USERS_ENABLED=true`, `DEMO_USERS_PASSWORD=...`, `DEMO_CARS_ENABLED=true`).
São criados **automaticamente quando o `carros-api.jar` inicia**, sem cadastro manual, e **uma única vez**: o que já existe nunca é alterado, as senhas não são
redefinidas a cada reinício, veículo excluído não volta, veículo vendido não volta a DISPONIVEL e a foto trocada não é sobrescrita.

| Usuário | E-mail | Perfil |
|---|---|---|
| Paulo | `paulo@lojacarro.com` | ADMIN |
| Lucas | `lucas@lojacarro.com` | GERENTE |
| Brunno | `brunno@lojacarro.com` | VENDEDOR |
| Emanuel | `emanuel@lojacarro.com` | CLIENT |

Senha de demonstração: o valor de `DEMO_USERS_PASSWORD` no `.env` (não existe senha no código; no banco fica em BCrypt).

| Veículo | Ano | Preço | Cor (pela foto) | Km | Combustível / câmbio |
|---|---|---|---|---|---|
| Peugeot 208 | 2014 | R$ 35.900 | Branco | 78.000 | Flex / Manual |
| Chevrolet Corsa Classic | 2012 | R$ 24.900 | Prata | 112.000 | Flex / Manual |
| Nissan Sentra | 2012 | R$ 34.900 | Preto | 98.000 | Flex / CVT |
| Toyota Corolla | 2020 | R$ 109.900 | Branco | 42.000 | Flex / CVT |
| Ford Focus Hatch | 2018 | R$ 65.900 | Cinza | 61.000 | Flex / Automático |

Todos nascem `DISPONIVEL`, com ano de fabricação igual ao ano do modelo e descrição fictícia.

**Como as fotografias acompanham o JAR:** as cinco imagens (`classic.jpg`, `corolla.jpg`, `fordfous.jpg`, `peugeot.jpg`, `sentra.jpg`) ficam em
`carros-api/src/main/resources/demo/fotos/` e portanto **dentro do `carros-api.jar`**. Ao cadastrar cada veículo, o inicializador lê a imagem do JAR e a grava em
`UPLOADS_DIR` com `ArmazenamentoImagens` (o mesmo código do upload: tipo pelo conteúdo, limite de 5 MB, nome gerado por UUID); no banco fica só o nome do arquivo
(nada de BLOB). Novas fotos enviadas pelo frontend continuam indo para `UPLOADS_DIR`, nunca para dentro do JAR. O computador do professor não precisa da pasta original das fotos.
Se `UPLOADS_DIR` ainda não tiver o arquivo de um veículo existente (por exemplo, pasta apagada), basta enviar a foto de novo pelo frontend.

## 6. Validar a auditoria (RabbitMQ → logs-api → MySQL)

1. Abra `http://localhost:8080`, entre como administrador (`paulo@lojacarro.com`) e cadastre ou edite um veículo.
2. Menu **Logs de auditoria** → **Atualizar**: aparece `CARRO_CRIADO` com horário, usuário, ação e detalhes.
3. No terminal da carros-api: `Evento enviado: ...`; no da logs-api: `Log salvo: ...`.
4. No MySQL: `SELECT acao, usuario, ocorrido_em FROM log_operacao ORDER BY recebido_em DESC LIMIT 5;`

Com o RabbitMQ indisponível, as operações continuam (o dado é salvo), o erro aparece no terminal da carros-api e o log daquela operação é **perdido** (sem reenvio).

## 7. Criar o banco `paulo` com `criar-banco.sql` (se ainda não existir)

O arquivo `criar-banco.sql` contém apenas:

```sql
CREATE DATABASE IF NOT EXISTS paulo
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Não apaga nada, não altera usuários, senhas nem permissões e não tem dados de teste; pode ser executado mais de uma vez. As **tabelas** são criadas pelo Hibernate
(`ddl-auto=update`) quando os JARs iniciam, e os **dados iniciais** pelos inicializadores Java do carros-api; não é preciso importar dump.

**Pelo terminal do MySQL (Windows):**

```
mysql -h localhost -P 3306 -u aluno -p
```
Digite a senha informada pelo professor (`12345`) quando for pedida. Dentro do MySQL:
```
SOURCE D:/Entrega-Final-LojaCarro/criar-banco.sql;
```
**Adapte o caminho** para a pasta onde os arquivos estiverem no servidor (por exemplo `SOURCE C:/LojaCarro/criar-banco.sql;`), sempre com barras normais (`/`).
Alternativa sem entrar no MySQL: `mysql -h localhost -P 3306 -u aluno -p < "C:\LojaCarro\criar-banco.sql"`. Conferir: `SHOW DATABASES;` deve listar `paulo`.

**Pelo MySQL Workbench:** conectar com o usuário `aluno` (host `localhost`, porta 3306), abrir o arquivo (*File > Open SQL Script*) e executar (ícone de raio).

**Sem permissão:** se o usuário `aluno` não tiver permissão para criar bancos (erro `Access denied` / `command denied`), **solicite ao professor** que disponibilize o banco `paulo`.
Nós não criamos usuários, não damos permissões e não alteramos a infraestrutura do servidor.

## 8. Diagnóstico

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| `JWT_SECRET nao definido` / `pelo menos 32 caracteres` | `.env` não encontrado (pasta errada) ou sem `JWT_SECRET` | `cd` para a pasta do `.env`; preencher `JWT_SECRET` |
| `Access denied for user` | usuário/senha do MySQL | corrigir `DB_USERNAME`/`DB_PASSWORD` |
| `Unknown database` | banco inexistente | criar (seção 7) ou corrigir `DB_NAME` |
| `Communications link failure` / `Connection refused` (MySQL) | host/porta errados ou MySQL desligado | `DB_HOST`/`DB_PORT` |
| `CREATE/ALTER command denied` | usuário sem permissão de criar tabelas | `GRANT` no banco |
| `Connection refused` ou `ACCESS_REFUSED` (RabbitMQ) | host/porta ou usuário/senha | `RABBITMQ_*` (alternativa autorizada: `admin`/`admin`) |
| `ACCESS_REFUSED ... access to queue` | sem permissão de *configure* | usar `admin` ou pedir a criação das filas `paulo.lojacarro.logs` e `.adm` (duráveis) |
| `Port 8080 was already in use` | porta ocupada | mudar `CARROS_PORT`/`LOGS_PORT` (e `LOGS_URL` no `config.js`) |
| `UnsupportedClassVersionError` | Java anterior ao 17 | instalar Java 17+ |
| Mudei o `.env` e nada mudou | JAR não reiniciado ou iniciado em outra pasta | `Ctrl+C`, `cd` para a pasta e iniciar de novo |
| Valor com `\` no `.env` virou texto estranho | no formato `.env` a barra invertida é caractere de escape | usar `/` (ex.: `C:/LojaCarro/fotos`) |
| Erro de CORS (F12) | origem do site fora de `CORS_ALLOWED_ORIGINS` | igualar exatamente ao endereço da barra do navegador |
| Site abre sem veículos/fotos | `API_URL` do `config.js` errado | corrigir e Ctrl+F5 |
| Menu *Logs de auditoria* vazio/erro | logs-api parada ou `LOGS_URL` errado | iniciar a logs-api; corrigir `config.js` |
| 401 / 403 / 404 | token expirado (60 min) / perfil sem permissão / dado de outro cliente | novo login / entrar como ADMIN / — |

## 9. Linux

Os mesmos arquivos e comandos: `java -jar logs-api.jar` e `java -jar carros-api.jar` na pasta do `.env`; caminhos com `/` (`UPLOADS_DIR=/home/usuario/fotos`).
`deploy/linux` traz scripts opcionais (`iniciar.sh`/`parar.sh`) e um exemplo de variáveis — não são necessários.

## 10. Alternativa de desenvolvimento: simulação local

`deploy\simulacao-local.ps1` (Windows) sobe os mesmos JARs com MariaDB local e RabbitMQ em Docker, e `deploy\validar-simulacao.ps1 -ConfigEnv .env`
executa 28 verificações pela API. São **opcionais** e usados só neste computador de desenvolvimento.

## 11. Valores a preencher no dia (não inventados)

| Dado | Valor |
|---|---|
| Versão do Java instalada | `________` |
| MySQL: versão, IP/porta, banco `paulo` já existe? | `________` |
| RabbitMQ: versão, IP/porta, usuário/senha, permissões | `________` |
| Portas 8080 e 8081 livres? | `________` |
| Site aberto neste computador ou em outro (IP)? | `________` |
