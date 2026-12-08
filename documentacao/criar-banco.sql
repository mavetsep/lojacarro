-- ============================================================================
-- LojaCarro - criacao do banco de dados "paulo" (MySQL / MariaDB)
--
-- Este script SO cria o banco, e SO se ele ainda nao existir. Ele e seguro para rodar mais de uma vez:
-- nao apaga nada, nao altera usuarios, senhas nem permissoes e nao contem dados de teste.
--
-- As TABELAS nao ficam aqui: sao criadas automaticamente pelo Hibernate (spring.jpa.hibernate.ddl-auto=update)
-- quando os JARs iniciam (carros-api: usuario, carro, test_drive, venda, movimentacao, operacao_adm;
-- logs-api: log_operacao). Os dados iniciais de demonstracao (4 usuarios e 5 veiculos) sao criados pelos
-- inicializadores Java do carros-api, se habilitados no .env (DEMO_USERS_ENABLED e DEMO_CARS_ENABLED).
--
-- Como executar (Windows, no terminal do MySQL):
--   mysql -h localhost -P 3306 -u aluno -p          (a senha sera pedida)
--   SOURCE D:/Entrega-Final-LojaCarro/criar-banco.sql;     (adapte o caminho; use barras normais "/")
-- ou, sem entrar no MySQL:
--   mysql -h localhost -P 3306 -u aluno -p < "D:\Entrega-Final-LojaCarro\criar-banco.sql"
-- ou abra este arquivo no MySQL Workbench e execute (icone de raio).
--
-- Se o usuario nao tiver permissao para criar bancos, peca ao professor que disponibilize o banco "paulo".
-- ============================================================================

CREATE DATABASE IF NOT EXISTS paulo
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Conferencia (somente leitura): deve listar o banco paulo.
SHOW DATABASES LIKE 'paulo';
