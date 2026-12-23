-- V9 - Allow USER accounts to manage their private exercises without granting official catalog administration.
INSERT INTO permissoes(id,codigo,descricao) VALUES(UUID_TO_BIN('11000000-0000-4000-8000-000000000013'),'EXERCISE_WRITE_SELF','Criar e gerenciar exercícios e variações particulares');
INSERT INTO papel_permissoes(papel_id,permissao_id)
SELECT p.id, x.id FROM papeis p CROSS JOIN permissoes x
WHERE p.codigo IN ('USER','ADMIN') AND x.codigo='EXERCISE_WRITE_SELF';
