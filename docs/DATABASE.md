# VIGORA — Modelo de dados e revisão do banco

## 1. Objetivo e estado

Este documento orienta a modelagem relacional antes da criação das entidades JPA.

**Importante:** as tabelas listadas são o modelo lógico pretendido. Na branch principal analisada, as migrations SQL ainda não estão versionadas. O schema de 35 tabelas revisado anteriormente não deve ser considerado incorporado até que seus arquivos sejam corrigidos, adicionados ao repositório e executados em CI.

A nomenclatura SQL de trabalho utiliza snake_case em português. Os nomes definitivos devem ser uniformes em todas as migrations, entidades e documentação.

## 2. Domínios e entidades lógicas

### 2.1 Identidade e conta

| Tabela | Responsabilidade |
|---|---|
| usuarios | Identidade, credenciais e estado da conta |
| perfis | Nome, data de nascimento, preferências e fuso horário |
| papeis | Papéis disponíveis, incluindo USER e ADMIN |
| usuarios_papeis | Associação N:N entre usuários e papéis |
| refresh_tokens | Tokens renováveis, hash, expiração e revogação |
| password_reset_tokens | Recuperação de acesso, expiração e uso único |
| consentimentos_usuario | Finalidade, versão, data e revogação de consentimento |
| restricoes_alimentares | Restrições declaradas pelo usuário, com origem e observações |

A idade não deve ser persistida como valor fixo. O perfil armazena data de nascimento; a idade é calculada para a data relevante.

### 2.2 Catálogo de exercícios

| Tabela | Responsabilidade |
|---|---|
| grupos_musculares | Grupos musculares catalogados |
| equipamentos | Equipamentos oficiais |
| exercicios | Exercícios oficiais ou particulares |
| variacoes_exercicios | Variações específicas de execução |
| variacoes_equipamentos | Equipamentos auxiliares e papel de cada um |
| variacoes_musculos | Relação com papel primário, secundário ou estabilizador |
| midias_exercicios | Referências para vídeo, imagem, modelo e animação |

Um exercício poderá possuir várias variações. Uma variação deverá apontar para um equipamento principal e poderá possuir equipamentos auxiliares. Cada variação poderá trabalhar vários grupos musculares.

A mídia deve ser associada à variação específica, não apenas ao nome genérico do exercício. Arquivos grandes ficam fora do banco; armazenar URL/chave do objeto, tipo, versão, status e metadados.

### 2.3 Fichas e sessões

| Tabela | Responsabilidade |
|---|---|
| fichas_treino | Fichas pertencentes ao usuário |
| dias_treino | Dias/divisões dentro da ficha |
| exercicios_treino | Variações e ordem dos exercícios planejados |
| prescricoes_series | Prescrição planejada por série |
| sessoes_treino | Sessão efetivamente iniciada/realizada |
| exercicios_sessao | Variações executadas na sessão |
| prescricoes_sessao | Snapshot da prescrição da ficha no momento da sessão |
| series_sessao | Execução real: repetições, carga, duração e distância |
| medidas_corporais | Histórico datado de peso e outras medidas |

A ficha e a sessão devem referenciar a variação concreta (variacao_id), não apenas o exercício genérico.

A prescrição deve permitir diferentes séries para o mesmo exercício, incluindo faixa de repetições, carga-alvo, descanso, duração e distância. A execução real registra os valores realmente realizados.

### 2.4 Nutrição

| Tabela | Responsabilidade |
|---|---|
| fontes_nutricionais | Fonte, licença, versão e atribuição |
| alimentos | Alimentos genéricos ou produtos de marca |
| nutrientes | Catálogo de nutrientes e unidades |
| alimento_nutrientes | Valores de nutrientes por base de referência |
| porcoes_alimentos | Porções e conversões próprias de cada alimento |
| refeicoes | Refeições realmente registradas pelo usuário |
| itens_refeicao | Alimentos e quantidades consumidas, com snapshot |
| objetivos | Objetivos gerais, separados de metas numéricas |
| metas_nutricionais | Metas quantitativas com vigência |

Planejamento alimentar, refeições salvas, itens de plano, lista de compras, hidratação e interações com IA poderão ser adicionados em versões posteriores. Ao modelar planejamento, criar explicitamente uma entidade de refeições do plano (por exemplo, plano_refeicoes) entre plano e itens planejados.

## 3. Relacionamentos essenciais

- Usuário 1:N fichas, sessões, medidas e refeições.
- Usuário N:N papéis.
- Exercício 1:N variações.
- Exercício 1:N variações particulares vinculadas ao exercício oficial também são permitidas.
- Variação N:N grupos musculares, com papel do músculo.
- Variação 1:N mídias.
- Variação N:N equipamentos, distinguindo principal e auxiliar (ou uma FK explícita para o principal mais tabela auxiliar).
- Ficha 1:N dias; dia 1:N exercícios; exercício da ficha 1:N prescrições por série.
- Sessão 1:N exercícios; exercício da sessão 1:N séries executadas.
- Sessão deve manter snapshots da variação e prescrição relevantes.
- Alimento N:N nutrientes via alimento_nutrientes.
- Alimento 1:N porções.
- Refeição 1:N itens; cada item referencia alimento e preserva snapshot nutricional.
- Usuário 1:N metas com períodos de vigência.

As FKs devem refletir propriedade e limites de acesso. A autorização por usuário será verificada no service, mesmo quando o ID relacionado existir.

## 4. Correções obrigatórias antes do primeiro baseline

Os itens abaixo vieram da revisão funcional e estrutural do schema preliminar e devem ser resolvidos antes de considerar a primeira migration aprovada.

### 4.1 Exclusão de usuário e FKs

A exclusão de conta deve considerar a ordem dos registros dependentes, incluindo sessões, fichas, variações particulares e exercícios particulares. A operação deve ocorrer em uma transação, com política explícita de retenção/anonimização.

Não executar um DELETE direto em usuarios sem tratar os relacionamentos. A sequência definitiva deve ser validada por testes de integração com dados dependentes em todas as áreas.

### 4.2 Unicidade do catálogo oficial

No MySQL, NULL em índices UNIQUE permite múltiplas linhas com NULL; portanto, um índice simples envolvendo proprietario_usuario_id não garante unicidade dos registros oficiais.

Adotar uma chave de escopo não nula, por exemplo uma coluna gerada virtual que normalize proprietário nulo para UUID zero reservado:

    COALESCE(proprietario_usuario_id, UUID_ZERO)

Usar essa chave no índice único junto com o identificador normalizado do catálogo. Reservar o UUID zero para o escopo oficial, nunca para usuários reais.

Aplicar a regra tanto para exercícios como para variações, com o escopo adequado.

### 4.3 Duração e distância

Adicionar duracao_segundos e distancia_m às estruturas de prescrição e execução:

- prescricoes_series;
- prescricoes_sessao;
- series_sessao.

Os campos devem ser opcionais quando não fizerem sentido para o tipo de exercício. Validar valores não negativos.

### 4.4 Estimativa de calorias

Adicionar met à variação do exercício e, na sessão, armazenar peso_kg_snapshot e calorias_estimadas.

Preservar o MET e o peso usados no cálculo para que alterações no catálogo ou no perfil não alterem resultados históricos.

### 4.5 Prescrições sem duplicidade

Remover prescricao_snapshot de exercicios_sessao se a prescrição histórica já estiver representada em prescricoes_sessao. Manter uma única fonte canônica para evitar divergência de dados.

### 4.6 Constraints de carga

Aplicar CHECK de valores não negativos para carga_alvo_kg também em prescricoes_sessao, bem como constraints compatíveis em campos de carga, duração, distância e contagens.

### 4.7 Variações particulares de exercícios oficiais

Permitir que um usuário crie uma variação própria vinculada a um exercício oficial. A propriedade da variação deve ser modelada separadamente da propriedade do exercício pai e incluída no índice único.

### 4.8 Reordenação

A alteração de posições que possuem constraint UNIQUE deve ser transacional. O service deverá mover os registros para posições temporárias e, depois, atribuir as novas posições definitivas, evitando colisões intermediárias.

### 4.9 Concorrência de sessões e metas

Impedir mais de uma sessão em andamento por usuário. A validação deverá ser segura sob concorrência, utilizando transação e bloqueio apropriado ou mecanismo equivalente no banco.

Impedir metas com vigências sobrepostas para a mesma dimensão/indicador. Uma validação apenas no controller não é suficiente.

### 4.10 Seeds e DBML

O conjunto inicial deverá incluir papéis, grupos musculares, equipamentos e catálogo oficial mínimo de exercícios/variações necessários ao MVP. A fonte nutricional TACO deve ser identificada em fontes_nutricionais, com atribuição e versão.

O DBML precisa refletir o SQL final, incluindo todas as colunas, constraints, índices e timestamps (criado_em, atualizado_em e demais campos existentes). Não manter o diagrama manualmente divergente do schema.

## 5. Conversão de porções

Cada porção pertence a um alimento. Não existe conversão universal de ml para g.

- Gramas: massa consumida.
- Mililitros: volume consumido.
- Unidade/colher/fatia: equivalência específica daquele alimento.
- Conversão de volume para massa: usar densidade ou equivalência documentada para o alimento.

Não inferir densidade de um alimento a partir de outro.

## 6. Snapshots nutricionais

No registro de consumo, armazenar pelo menos:

- quantidade e unidade informadas;
- massa/volume normalizados quando possível;
- kcal;
- proteína;
- carboidrato;
- gordura;
- fibra;
- fonte nutricional;
- identificador ou versão do registro de referência, quando disponível.

Se a base nutricional for atualizada, itens de refeições já registrados continuam com os valores originais.

## 7. Soft delete e histórico

Definir por tabela se o registro poderá ser excluído, arquivado ou anonimizado. Fichas e variações podem utilizar exclusão lógica quando for necessário preservar referências. Sessões e itens históricos não devem ser apagados como efeito colateral de uma edição de ficha.

A exclusão da conta deve seguir uma política aprovada e testada, conciliando direitos do usuário e eventuais obrigações de retenção.

## 8. Estratégia de migrations

Antes da primeira aplicação em ambiente compartilhado, ajustar o baseline diretamente e validar tudo a partir de um banco vazio. Depois de publicada ou aplicada em ambiente cujos dados precisam ser preservados, não editar uma migration antiga: criar uma nova versão Flyway.

Checklist antes de aceitar o baseline:

- [ ] Todas as correções obrigatórias acima implementadas.
- [ ] FK e índices revisados.
- [ ] Constraints testadas no MySQL 8.4.
- [ ] Seeds repetíveis e sem duplicação.
- [ ] Teste de exclusão de usuário com dados dependentes.
- [ ] Teste de unicidade para catálogo oficial e particular.
- [ ] Testes de carga, duração e distância.
- [ ] Teste de snapshots de treino e nutrição.
- [ ] Testes de concorrência para sessões e metas.
- [ ] DBML reconciliado com o SQL.
- [ ] Migrations executadas em banco vazio por CI.

## 9. Fontes e licenças de dados

- TACO: avaliar a base oficial do NEPA/UNICAMP, registrar atribuição e versão.
- Open Food Facts: avaliar como fonte posterior para produtos e marcas; revisar ODbL e demais licenças aplicáveis antes de redistribuir dados ou imagens.

A aplicação deve guardar a origem de cada informação nutricional e não remover atribuições exigidas pela fonte.
