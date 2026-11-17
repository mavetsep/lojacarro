# LojaCarro

Backend de uma loja de carros feito em **Java 17, Spring Boot, MySQL e RabbitMQ**.

## Pastas

- `carros-api`: API principal (porta 8080).
- `logs-api`: microservico de logs (porta 8081).

## Perfis de acesso

| Funcionalidade | ADMIN | GERENTE | VENDEDOR | CLIENT |
| --- | --- | --- | --- | --- |
| Consultar carros | Sim | Sim | Sim | Sim |
| Cadastrar/alterar carros e fotos | Sim | Sim | Sim | Nao |
| Cadastrar clientes | Sim | Sim | Sim | Cadastro publico |
| Cadastrar vendedor | Sim | Sim | Nao | Nao |
| Cadastrar gerente/admin | Sim | Nao | Nao | Nao |
| Gerenciar vendas | Sim | Sim | Sim | Nao |
| Agendar test-drive | Sim | Sim | Sim | Para si |
| Gerenciar todos os test-drives | Sim | Sim | Sim | Nao |
| Contabilidade, operacoes administrativas e logs | Sim | Nao | Nao | Nao |

- `POST /auth/register`: cadastro publico, sempre como CLIENT.
- `POST /auth/login`: devolve token JWT.
- `POST /usuarios`: exige token de funcionario. Somente ADMIN pode cadastrar GERENTE/ADMIN; GERENTE pode cadastrar VENDEDOR e CLIENT; VENDEDOR pode cadastrar CLIENT.
- Somente ADMIN pode mudar o perfil de uma conta existente.
- CLIENT ve e cancela apenas seus proprios agendamentos.

## Requisitos

- Java 17 e Maven (ou os scripts `mvnw.cmd` / `mvnw`).
- MySQL.
- RabbitMQ.

## Configuracao

O arquivo `application.properties` de cada servico usa variaveis de ambiente.
Defina **nos dois microservicos** o mesmo `JWT_SECRET` (pelo menos 32 caracteres).
Configure `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_USERNAME` e `RABBITMQ_PASSWORD`.
Para criar o primeiro ADMIN, defina `ADMIN_EMAIL` e `ADMIN_PASSWORD` (8+ caracteres).
A senha nao deve ser salva no GitHub.

Os bancos padrao sao `loja_carros` e `loja_logs`. As portas sao 8080 e 8081.
A fila principal e `paulo`.

Execute em dois terminais:

```powershell
cd logs-api
.\mvnw.cmd spring-boot:run
```

```powershell
cd carros-api
.\mvnw.cmd spring-boot:run
```

O Spring JPA esta configurado para atualizar as tabelas automaticamente no ambiente de desenvolvimento.

## Exemplos

Cadastro de CLIENT: `POST http://localhost:8080/auth/register`

```json
{"nome":"Cliente Teste","email":"cliente@example.com","senha":"Cliente123"}
```

Cadastro de VENDEDOR por ADMIN ou GERENTE: `POST http://localhost:8080/usuarios` com Bearer token:

```json
{"nome":"Vendedor Teste","email":"vendedor@example.com","senha":"Vendedor123","perfil":"VENDEDOR"}
```

Cadastro de GERENTE: mesma rota, mas com `"perfil":"GERENTE"` e token ADMIN.

Test-drive do cliente: `POST /test-drives` com Bearer CLIENT:

```json
{"carroId":1,"dataHora":"2026-11-18T10:00:00"}
```

Test-drive marcado por vendedor, gerente ou admin em nome de cliente:

```json
{"carroId":1,"dataHora":"2026-11-18T10:30:00","clienteId":3}
```

Regras de test-drive: carro disponivel, dia/horario de funcionamento, intervalo de 30 minutos e horario livre.

## Rotas principais

- `/auth/register`, `/auth/login`, `/auth/me`
- `/usuarios`
- `/carros` e `/carros/{id}/foto`
- `/test-drives`, `/test-drives/meus`, `/test-drives/{id}/cancelar`
- `/vendas`
- `/contabilidade` (ADMIN)
- `/adm/operacoes` (ADMIN)
- `http://localhost:8081/logs` (ADMIN)

As operacoes enviam eventos para o RabbitMQ, consumidos pelo microservico de logs.

## Testes para conferir

1. Fazer login como cada perfil.
2. VENDEDOR cria CLIENT (esperado: 201) e tenta criar GERENTE (403).
3. GERENTE cria VENDEDOR (201) e tenta criar ADMIN (403).
4. CLIENT tenta criar carro (403).
5. VENDEDOR cria carro (201) e agenda test-drive para cliente (201).
6. CLIENT consulta `/test-drives/meus` e nao consegue ver o agendamento de outro cliente.
7. ADMIN consulta os logs no `logs-api` depois das operacoes.

**Estado:** os arquivos e as permissoes foram atualizados no GitHub; ainda e necessario executar e testar os dois servicos com MySQL e RabbitMQ para confirmar o funcionamento.
