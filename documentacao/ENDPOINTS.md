# Documentação dos endpoints REST

A documentação interativa (Swagger/OpenAPI) fica em `http://ENDERECO-DA-CARROS-API:8080/swagger-ui/index.html`
e o JSON em `/v3/api-docs`. Para testar rotas protegidas: faça `POST /auth/login`, copie o `token` e use o botão
**Authorize** (formato Bearer).

Perfis: `ADMIN`, `GERENTE`, `VENDEDOR` (funcionários) e `CLIENT` (cliente). Os endereços abaixo são da **carros-api**
(porta padrão 8080), exceto a última seção (**logs-api**, porta padrão 8081).

Códigos comuns: `400` dados inválidos · `401` sem token, token inválido ou expirado · `403` perfil sem permissão ·
`404` não encontrado (também usado para dados de outro cliente) · `409` conflito.

## Autenticação

| Método | Caminho | Finalidade | Acesso | Corpo | Respostas |
|---|---|---|---|---|---|
| POST | `/auth/register` | Cadastro público de cliente (o perfil é sempre `CLIENT`) | Público | `nome`, `email`, `senha` (8 a 72 caracteres) | 201, 400, 409 (e-mail já cadastrado) |
| POST | `/auth/login` | Login; devolve o JWT | Público | `email`, `senha` | 200 (`token`, `tipo`, `expiraEm`), 400, 401 (`Credenciais invalidas.`) |
| GET | `/auth/me` | Dados do usuário do token | Qualquer usuário autenticado | — | 200, 401 |

## Veículos e fotografias

| Método | Caminho | Finalidade | Acesso | Parâmetros / corpo | Respostas |
|---|---|---|---|---|---|
| GET | `/carros` | Lista veículos. Visitantes e clientes veem só `DISPONIVEL`; `ADMIN` pode filtrar por `status` | Público | Filtros: `marca`, `modelo`, `cor`, `combustivel`, `cambio`, `anoMin`, `anoMax`, `precoMin`, `precoMax`, `kmMax`, `status` | 200 |
| GET | `/carros/{id}` | Detalhes de um veículo (indisponível ou excluído: 404, exceto `ADMIN`) | Público | — | 200, 404 |
| GET | `/carros/{id}/foto` | Baixa a fotografia | Público | — | 200 (imagem), 404 |
| POST | `/carros` | Cadastra veículo | ADMIN, GERENTE, VENDEDOR | `marca`, `modelo`, `anoFabricacao`, `anoModelo`, `cor`, `quilometragem`, `combustivel`, `cambio`, `preco`, `descricao`, `status` | 201, 400, 401, 403 |
| PUT | `/carros/{id}` | Edita veículo | ADMIN, GERENTE, VENDEDOR | mesmo corpo do cadastro | 200, 400, 404 |
| PATCH | `/carros/{id}/status` | Altera o status (`DISPONIVEL`, `RESERVADO`, `VENDIDO`). Se não for `DISPONIVEL`, cancela os test drives futuros | ADMIN, GERENTE, VENDEDOR | `status` | 200, 404 |
| DELETE | `/carros/{id}` | Exclusão **lógica** (o registro continua no banco) | ADMIN, GERENTE, VENDEDOR | — | 204, 404 |
| POST | `/carros/{id}/foto` | Envia/substitui a foto (JPG, PNG ou WebP, até 5 MB; o conteúdo do arquivo é conferido) | ADMIN, GERENTE, VENDEDOR | `multipart/form-data`, campo `arquivo` | 200, 400, 401, 403, 404 |

## Test drives (30 minutos por agendamento)

| Método | Caminho | Finalidade | Acesso | Parâmetros / corpo | Respostas |
|---|---|---|---|---|---|
| POST | `/test-drives` | Agenda. Cliente agenda sempre para si; funcionário informa `clienteId` | Autenticado (`CLIENT` e funcionários) | `carroId`, `dataHora` (ex.: `2030-01-08T10:00:00`), `clienteId` (só funcionário) | 201, 400 (data passada, fora do expediente, domingo), 404, 409 (horário ocupado, carro indisponível, agendamento duplicado) |
| GET | `/test-drives/meus` | Agendamentos do usuário logado | Autenticado | — | 200 |
| GET | `/test-drives/{id}` | Um agendamento. Cliente só vê o próprio (de outro: 404) | Autenticado | — | 200, 404 |
| PATCH | `/test-drives/{id}/cancelar` | Cancela e libera o horário. Cliente só cancela o próprio, antes do horário | Autenticado | — | 200, 404, 409 |
| GET | `/test-drives` | Lista todos, com filtros | ADMIN, GERENTE, VENDEDOR | `clienteId`, `carroId`, `data`, `status` | 200, 403 |
| PATCH | `/test-drives/{id}/status` | Conclui o test drive (`CONCLUIDO`) | ADMIN, GERENTE, VENDEDOR | `status` | 200, 404, 409 |

## Usuários, vendas, financeiro e operações administrativas

| Método | Caminho | Finalidade | Acesso |
|---|---|---|---|
| GET, POST | `/usuarios` | Lista / cria usuário (`nome`, `email`, `senha`, `perfil`) | ADMIN, GERENTE, VENDEDOR |
| GET, PUT, DELETE | `/usuarios/{id}` | Consulta / edita / remove usuário | ADMIN, GERENTE, VENDEDOR |
| GET, POST | `/vendas` | Lista / registra venda (`carroId`, `usuarioId`, `valor`). Ao registrar, o carro passa a `VENDIDO`; carro já vendido: 409 | ADMIN, GERENTE, VENDEDOR |
| GET, PUT, DELETE | `/vendas/{id}` | Consulta / edita / remove venda | ADMIN, GERENTE, VENDEDOR |
| GET, POST | `/contabilidade` | Lista / cria movimentação (`tipo` RECEITA ou DESPESA, `descricao`, `valor`) | ADMIN |
| GET, PUT, DELETE | `/contabilidade/{id}` | Consulta / edita / remove movimentação | ADMIN |
| GET, POST | `/adm/operacoes` | Lista / cria operação administrativa (`descricao`); a confirmação volta pelo RabbitMQ | ADMIN |
| GET | `/adm/operacoes/{id}` | Consulta uma operação | ADMIN |

Qualquer rota não prevista exige `ADMIN` (padrão seguro).

## logs-api (serviço de auditoria)

| Método | Caminho | Finalidade | Acesso | Respostas |
|---|---|---|---|---|
| GET | `/logs?pagina=0` | Registros de auditoria (50 por página, mais recentes primeiro): `ocorridoEm` (horário), `usuario`, `acao`, `descricao` (detalhes), `modulo`, `entidadeId` | Somente ADMIN (mesmo JWT da carros-api) | 200, 401, 403 |

Ações registradas (nomes reais no código): `LOGIN`, `USUARIO_CRIADO`, `USUARIO_ATUALIZADO`, `USUARIO_EXCLUIDO`,
`CARRO_CRIADO`, `CARRO_ATUALIZADO`, `CARRO_STATUS_ALTERADO`, `CARRO_EXCLUIDO`, `CARRO_FOTO_ATUALIZADA`,
`TEST_DRIVE_AGENDADO`, `TEST_DRIVE_CANCELADO`, `TEST_DRIVE_CONCLUIDO`, `VENDA_CRIADA`, `VENDA_ATUALIZADA`,
`VENDA_EXCLUIDA`, `MOVIMENTACAO_CRIADA`, `MOVIMENTACAO_ATUALIZADA`, `MOVIMENTACAO_EXCLUIDA` e `ADM_OPERACAO_REGISTRADA`.
Senhas e tokens não são registrados. O login só é registrado quando tem sucesso.
