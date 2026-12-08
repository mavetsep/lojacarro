# Resultados reais dos testes e da cobertura

Execução de 07/12/2026 (Windows, Java 21, Maven Wrapper, MariaDB/H2), feita a partir de uma cópia limpa do repositório. Os números vêm dos
relatórios gerados em `target/surefire-reports` e `target/site/jacoco` (resumo: `python deploy/resumo-testes.py`).

## Resumo

| Tipo | Ferramentas | Quantidade | Aprovados | Falhas / erros / ignorados |
|---|---|---|---|---|
| Unitários (backend) | JUnit 5, Mockito, AssertJ | 24 | 24 | 0 / 0 / 0 |
| Integração (backend) | Spring Boot Test, MockMvc, H2 | 91 | 91 | 0 / 0 / 0 |
| Tela (frontend) | Selenium WebDriver, JUnit 5, Edge | 52 | 52 | 0 / 0 / 0 |
| **Total** | | **167** | **167** | **0 / 0 / 0** |

Exigência do trabalho: pelo menos 8 unitários, 5 de integração e 5 de frontend — atendida.
Além disso há 3 testes de tela **manuais** (`EntregaDemoManual`, não entram no `mvn test`), usados para validar a entrega com os JARs reais (ver abaixo).

## Por classe

**carros-api (105 testes)**

| Classe | Tipo | Testes | Cenários principais |
|---|---|---|---|
| `HorarioFuncionamentoTest` | unitário | 4 | expediente, domingo, passado, minutos quebrados, limite de 90 dias |
| `AuthServiceTest` | unitário (Mockito) | 4 | cadastro sempre CLIENT com BCrypt, e-mail duplicado, login com auditoria, 401 sem revelar se o e-mail existe |
| `CarroServiceTest` | unitário (Mockito) | 4 | VENDIDO cancela test drives, exclusão lógica, 404 |
| `VendaServiceTest` | unitário (Mockito) | 3 | venda marca VENDIDO, carro já vendido (409), carro inexistente |
| `JwtServiceTest` | unitário | 2 | conteúdo do token sem senha, token expirado/outra chave rejeitados |
| `UsuariosDemoInicializadorTest` | unitário (Mockito) | 2 | sem senha de demonstração nada é criado; só grava quem falta, com BCrypt |
| `AutenticacaoIT` | integração | 18 | cadastro, login, perfis, 401/403, token expirado |
| `VeiculosIT` | integração | 10 | CRUD, filtros, exclusão lógica |
| `FotosIT` | integração | 10 | JPG/PNG/WebP, limite de 5 MB, conteúdo falso, substituição |
| `TestDriveIT` | integração | 27 | conflito de horário, concorrência (6 pedidos simultâneos), cancelamento, evento RabbitMQ, RabbitMQ fora do ar |
| `SegurancaTestDriveIT` | integração | 8 | visitante 401, cliente não vê agendamento alheio (404), perfis |
| `CorsIT` | integração | 4 | origem permitida, origem negada, preflight, CORS não substitui JWT |
| `VendasIT` | integração | 2 | venda marca carro VENDIDO e some do catálogo, venda dupla 409 |
| `DadosDemoIT` | integração | 6 | 4 usuários (perfil, BCrypt, login, permissões), conta existente intocada, 5 veículos DISPONIVEIS com foto no diretório de uploads servida em `/carros/{id}/foto`, sem duplicar nem recriar excluído nem desfazer venda nem trocar foto alterada, fotos dentro dos recursos |
| `DadosDemoDesabilitadosIT` | integração | 1 | sem `DEMO_*_ENABLED` os inicializadores não existem |

**logs-api (10 testes)**: `LogConsumerTest` (5, unitário com Mockito) e `LogControllerIT` (5: 401, 403, ADMIN consulta, CORS).

**selenium-tests (52 testes)**: `AutenticacaoTest` 12, `CatalogoTest` 9, `GerenciamentoVeiculosTest` 11, `TestDriveTest` 20. Rodam em ambiente isolado
(backend com H2 na porta 8085 e Vite na 5174): não tocam no MySQL real.

## Cobertura (JaCoCo; testes unitários e de integração juntos)

| Módulo | Linhas | Branches | Instruções |
|---|---|---|---|
| carros-api | 702 / 879 = **79,9 %** | 229 / 354 = **64,7 %** | 81,5 % |
| logs-api | 115 / 119 = **96,6 %** | 22 / 36 = **61,1 %** | 94,1 % |

Relatórios HTML: `carros-api/target/site/jacoco/index.html` e `logs-api/target/site/jacoco/index.html` (gerados por `mvnw verify`).
O frontend não tem relatório de cobertura: é validado pelos testes de tela (Selenium).

## Validação da entrega (JARs reais, pasta isolada, só `java -jar`, MariaDB + RabbitMQ locais)

`deploy/validar-demo.ps1` (fases A e B) e `EntregaDemoManual`, em bancos **novos**:

- **Inicialização:** 4 usuários e 5 veículos criados automaticamente; fotos copiadas do JAR para `UPLOADS_DIR`; as 5 fotos servidas pela API são **idênticas, byte a byte,** às escolhidas.
- **Login e permissões:** os 4 perfis entram (API e tela) e só veem o permitido (ADMIN: logs e financeiro; GERENTE/VENDEDOR: usuários; CLIENT: nada administrativo).
- **Funcionalidades:** novo veículo, upload de foto nova, substituição de foto, recusa de arquivo falso (415), edição, filtro, novo cliente, test drive e cancelamento, venda (carro vira VENDIDO), exclusão lógica.
- **Logs:** os eventos (LOGIN, USUARIO_CRIADO, CARRO_CRIADO, CARRO_ATUALIZADO, CARRO_FOTO_ATUALIZADA, CARRO_STATUS_ALTERADO, CARRO_EXCLUIDO, TEST_DRIVE_AGENDADO, TEST_DRIVE_CANCELADO, VENDA_CRIADA) passam pelo RabbitMQ, são consumidos pelo logs-api, gravados no MySQL e aparecem na tela **Logs de auditoria** (verificado pelo navegador).
- **Reinício:** sem duplicar usuários nem veículos; Sentra continua VENDIDO; Corsa excluído continua excluído; foto substituída, veículo novo e sua foto persistem.
- **Demonstração desabilitada:** banco novo fica com 0 usuários e 0 veículos; o cadastro normal continua (201).

Esta validação **não** foi feita no MySQL nem no RabbitMQ do ambiente do professor.
