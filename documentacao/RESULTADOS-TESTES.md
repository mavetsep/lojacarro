# Resultados reais dos testes e da cobertura

Execução de 07/12/2026 (Windows, Java 21, Maven Wrapper, MariaDB/H2). Os números vêm dos relatórios gerados em
`target/surefire-reports` e `target/site/jacoco` (resumo gerado por `python deploy/resumo-testes.py`).

## Resumo

| Tipo | Ferramentas | Quantidade | Aprovados | Falhas / erros / ignorados |
|---|---|---|---|---|
| Unitários (backend) | JUnit 5, Mockito, AssertJ | 22 | 22 | 0 / 0 / 0 |
| Integração (backend) | Spring Boot Test, MockMvc, H2 | 84 | 84 | 0 / 0 / 0 |
| Tela (frontend) | Selenium WebDriver, JUnit 5, Edge | 52 | 52 | 0 / 0 / 0 |
| **Total** | | **158** | **158** | **0 / 0 / 0** |

Exigência do trabalho: pelo menos 8 unitários, 5 de integração e 5 de frontend — atendida.

## Por classe

**carros-api (96 testes)**

| Classe | Tipo | Testes | Cenários principais |
|---|---|---|---|
| `HorarioFuncionamentoTest` | unitário | 4 | expediente, domingo, passado, minutos quebrados, limite de 90 dias |
| `AuthServiceTest` | unitário (Mockito) | 4 | cadastro sempre CLIENT com BCrypt, e-mail duplicado, login válido com auditoria, 401 sem revelar se o e-mail existe |
| `CarroServiceTest` | unitário (Mockito) | 4 | VENDIDO cancela test drives, exclusão lógica, 404 |
| `VendaServiceTest` | unitário (Mockito) | 3 | venda marca VENDIDO, carro já vendido (409), carro inexistente |
| `JwtServiceTest` | unitário | 2 | conteúdo do token sem senha, token expirado/outra chave rejeitados |
| `AutenticacaoIT` | integração | 18 | cadastro, login, perfis, 401/403, token expirado |
| `VeiculosIT` | integração | 10 | CRUD, filtros, exclusão lógica |
| `FotosIT` | integração | 10 | JPG/PNG/WebP, limite de 5 MB, conteúdo falso, substituição |
| `TestDriveIT` | integração | 27 | conflito de horário, concorrência (6 pedidos simultâneos), cancelamento, evento RabbitMQ, RabbitMQ fora do ar |
| `SegurancaTestDriveIT` | integração | 8 | visitante 401, cliente não vê agendamento alheio (404), perfis |
| `CorsIT` | integração | 4 | origem permitida, origem negada, preflight, CORS não substitui JWT |
| `VendasIT` | integração | 2 | venda marca carro VENDIDO e some do catálogo, venda dupla 409 |

**logs-api (10 testes)**: `LogConsumerTest` (5, unitário com Mockito: grava, duplicado, sem eventoId, resposta só ao ADM, formato antigo) e
`LogControllerIT` (5: 401 sem token, token inválido/expirado/emissor errado, 403 para cliente/vendedor/gerente, ADMIN consulta, CORS).

**selenium-tests (52 testes)**: `AutenticacaoTest` 12, `CatalogoTest` 9, `GerenciamentoVeiculosTest` 11, `TestDriveTest` 20.
Rodam em ambiente isolado (backend com H2 em memória na porta 8085 e Vite na 5174): não tocam no MySQL real.

## Cobertura (JaCoCo; testes unitários e de integração juntos)

| Módulo | Linhas | Branches | Instruções |
|---|---|---|---|
| carros-api | 655 / 827 = **79,2 %** | 211 / 338 = **62,4 %** | 80,3 % |
| logs-api | 115 / 119 = **96,6 %** | 22 / 36 = **61,1 %** | 94,1 % |

Relatórios HTML: `carros-api/target/site/jacoco/index.html` e `logs-api/target/site/jacoco/index.html` (gerados por `mvnw test`).
O frontend não tem relatório de cobertura: é validado pelos testes de tela (Selenium), que exercitam a interface pelo navegador.

## Como executar

```powershell
cd carros-api; .\mvnw clean verify      # 96 testes + relatório JaCoCo
cd logs-api;   .\mvnw clean verify      # 10 testes + relatório JaCoCo
cd ..; .\selenium-tests\rodar-selenium.ps1   # 52 testes de tela
```

## Validação com os artefatos finais (simulação local)

`deploy/validar-simulacao.ps1` executa 28 verificações contra os JARs reais com MariaDB, RabbitMQ (Docker local) e frontend
compilado em outra origem (`127.0.0.1:5180`): cadastro, login, veículo, foto, edição, agendamento, conflito 409, cancelamento,
liberação, 401/403, CORS, consumo pelo logs-api e consulta dos logs por ADMIN. Resultado: todas aprovadas.
Esta validação **não** foi feita no MySQL nem no RabbitMQ do servidor do professor.
