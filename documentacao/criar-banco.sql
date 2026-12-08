-- LojaCarro - criacao do banco "paulo" (MySQL/MariaDB). So e necessario se o banco ainda NAO existir.
--
-- COMO EXECUTAR (Windows, no computador do MySQL), com um usuario que tenha permissao de criar bancos
-- (normalmente "root" ou o administrador indicado pelo professor):
--   1) mysql -h localhost -P 3306 -u root -p                       (ajuste host/porta se o MySQL estiver em outra maquina)
--   2) cole os comandos abaixo, ou:  mysql -u root -p < criar-banco.sql
--   3) confira como o usuario do trabalho:
--        mysql -h localhost -P 3306 -u aluno -p12345 -e "SHOW DATABASES; SHOW GRANTS FOR CURRENT_USER();"
--   (sem cliente de linha de comando: MySQL Workbench ou phpMyAdmin, colando os mesmos comandos)
--
-- Se o usuario "aluno" JA consegue criar bancos, pode rodar so o primeiro comando como "aluno".

CREATE DATABASE IF NOT EXISTS paulo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Somente se o usuario "aluno" ainda nao existir ou nao tiver acesso ao banco (executar como administrador do MySQL):
-- CREATE USER IF NOT EXISTS 'aluno'@'localhost' IDENTIFIED BY '12345';
-- GRANT ALL PRIVILEGES ON paulo.* TO 'aluno'@'localhost';
-- FLUSH PRIVILEGES;
-- Acesso vindo de outra maquina: troque 'localhost' pelo IP/host de origem (ou use '%').

-- As TABELAS sao criadas automaticamente pelas aplicacoes na primeira execucao
-- (spring.jpa.hibernate.ddl-auto=update: so cria/acrescenta, nunca apaga dados).
-- O usuario precisa das permissoes SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER e INDEX no banco (ALL PRIVILEGES cobre tudo).
-- carros-api cria: usuario, carro, test_drive, venda, movimentacao, operacao_adm
-- logs-api  cria: log_operacao
-- O esquema real (colunas, tipos e indices) esta no diagrama documentacao/der.svg.
-- Restricao importante para o agendamento (criada pelo Hibernate a partir da entidade TestDrive):
--   UNIQUE (carro_id, slot_ativo)  -> impede dois test drives ativos no mesmo carro e horario.
