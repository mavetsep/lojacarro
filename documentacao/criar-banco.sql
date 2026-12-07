-- LojaCarro - criacao do banco (MySQL/MariaDB)
-- No servidor do professor o banco "paulo" e o usuario "aluno" ja existem: pule os dois primeiros comandos.
CREATE DATABASE IF NOT EXISTS paulo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- (somente simulacao local, como root)
-- CREATE USER IF NOT EXISTS 'aluno'@'localhost' IDENTIFIED BY '12345';
-- GRANT ALL PRIVILEGES ON paulo.* TO 'aluno'@'localhost';

-- As TABELAS sao criadas automaticamente pelas aplicacoes na primeira execucao
-- (spring.jpa.hibernate.ddl-auto=update: so cria/acrescenta, nunca apaga dados).
-- carros-api cria: usuario, carro, test_drive, venda, movimentacao, operacao_adm
-- logs-api  cria: log_operacao
-- O esquema real (colunas, tipos e indices) esta no diagrama documentacao/der.svg.
-- Restricao importante para o agendamento (criada pelo Hibernate a partir da entidade TestDrive):
--   UNIQUE (carro_id, slot_ativo)  -> impede dois test drives ativos no mesmo carro e horario.
