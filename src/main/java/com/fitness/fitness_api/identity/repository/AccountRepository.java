package com.fitness.fitness_api.identity.repository;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Repository
public class AccountRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public AccountRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 public Map<String,Object> export(UUID u){
  Map<String,Object> data=new LinkedHashMap<>();
  data.put("user",rows("SELECT BIN_TO_UUID(id) id,nome_completo,email,status,fuso_horario,email_verificado_em,criado_em,atualizado_em FROM usuarios WHERE id=UUID_TO_BIN(:u)",u));
  data.put("roles",rows("SELECT p.codigo,p.descricao FROM usuario_papeis up JOIN papeis p ON p.id=up.papel_id WHERE up.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("profile",rows("SELECT data_nascimento,altura_cm,nivel_atividade,preferencias,criado_em,atualizado_em FROM perfis WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("objectives",rows("SELECT BIN_TO_UUID(id) id,categoria,tipo_objetivo,descricao,inicio_em,fim_em,status,criado_em FROM objetivos_usuario WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("bodyMeasurements",rows("SELECT BIN_TO_UUID(id) id,medido_em,peso_kg,percentual_gordura,cintura_cm,quadril_cm,braco_cm,coxa_cm,observacoes,criado_em FROM medidas_corporais WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("dietaryRestrictions",rows("SELECT BIN_TO_UUID(id) id,tipo,descricao,observacoes,declarada_em FROM restricoes_alimentares WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("consents",rows("SELECT BIN_TO_UUID(id) id,tipo_consentimento,versao_termo,finalidade,aceito,aceito_em,revogado_em,origem,criado_em FROM consentimentos_usuario WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("workouts",rows("SELECT BIN_TO_UUID(id) id,nome,descricao,ativa,versao,criado_em,atualizado_em,excluido_em FROM fichas_treino WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("workoutDays",rows("SELECT BIN_TO_UUID(d.id) id,BIN_TO_UUID(d.ficha_treino_id) workout_id,d.nome,d.ordem,d.observacoes FROM dias_treino d JOIN fichas_treino w ON w.id=d.ficha_treino_id WHERE w.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("workoutExercises",rows("SELECT BIN_TO_UUID(e.id) id,BIN_TO_UUID(e.dia_treino_id) day_id,BIN_TO_UUID(e.variacao_exercicio_id) variation_id,e.ordem,e.descanso_padrao_segundos,e.observacoes FROM exercicios_treino e JOIN dias_treino d ON d.id=e.dia_treino_id JOIN fichas_treino w ON w.id=d.ficha_treino_id WHERE w.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("workoutPrescriptions",rows("SELECT BIN_TO_UUID(p.id) id,BIN_TO_UUID(p.exercicio_treino_id) workout_exercise_id,p.ordem,p.repeticoes_min,p.repeticoes_max,p.carga_alvo_kg,p.descanso_segundos,p.duracao_segundos,p.distancia_m,p.rpe_alvo,p.observacoes FROM prescricoes_series p JOIN exercicios_treino e ON e.id=p.exercicio_treino_id JOIN dias_treino d ON d.id=e.dia_treino_id JOIN fichas_treino w ON w.id=d.ficha_treino_id WHERE w.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("trainingSessions",rows("SELECT BIN_TO_UUID(id) id,BIN_TO_UUID(ficha_treino_id) workout_id,BIN_TO_UUID(dia_treino_id) day_id,nome_ficha_snapshot,nome_dia_snapshot,fuso_horario_snapshot,status,iniciada_em,finalizada_em,observacoes,percepcao_esforco,peso_kg_snapshot,calorias_estimadas,criado_em FROM sessoes_treino WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("sessionExercises",rows("SELECT BIN_TO_UUID(e.id) id,BIN_TO_UUID(e.sessao_treino_id) session_id,BIN_TO_UUID(e.variacao_exercicio_id) variation_id,e.ordem,e.nome_exercicio_snapshot,e.nome_variacao_snapshot,e.equipamento_principal_snapshot,e.grupos_musculares_snapshot,e.instrucoes_snapshot,e.met_snapshot,e.iniciado_em,e.finalizado_em,e.observacoes FROM exercicios_sessao e JOIN sessoes_treino s ON s.id=e.sessao_treino_id WHERE s.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("sessionPrescriptions",rows("SELECT BIN_TO_UUID(p.id) id,BIN_TO_UUID(p.exercicio_sessao_id) exercise_session_id,p.ordem,p.repeticoes_min,p.repeticoes_max,p.carga_alvo_kg,p.descanso_segundos,p.duracao_segundos,p.distancia_m,p.rpe_alvo FROM prescricoes_sessao p JOIN exercicios_sessao e ON e.id=p.exercicio_sessao_id JOIN sessoes_treino s ON s.id=e.sessao_treino_id WHERE s.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("sessionSets",rows("SELECT BIN_TO_UUID(ss.id) id,BIN_TO_UUID(ss.exercicio_sessao_id) exercise_session_id,ss.ordem,ss.tipo_serie,ss.repeticoes,ss.carga_kg,ss.descanso_segundos,ss.duracao_segundos,ss.distancia_m,ss.rpe,ss.rir,ss.concluida_em,ss.observacoes FROM series_sessao ss JOIN exercicios_sessao e ON e.id=ss.exercicio_sessao_id JOIN sessoes_treino s ON s.id=e.sessao_treino_id WHERE s.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateExercises",rows("SELECT BIN_TO_UUID(id) id,nome,slug,descricao,categoria,nivel_dificuldade,status,criado_em,atualizado_em,excluido_em FROM exercicios WHERE proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateVariations",rows("SELECT BIN_TO_UUID(id) id,BIN_TO_UUID(exercicio_id) exercise_id,nome,slug,descricao,instrucoes_execucao,nivel_dificuldade,BIN_TO_UUID(equipamento_principal_id) main_equipment_id,met,status,criado_em,atualizado_em,excluido_em FROM variacoes_exercicios WHERE proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateVariationMuscles",rows("SELECT BIN_TO_UUID(m.variacao_id) variation_id,BIN_TO_UUID(m.grupo_muscular_id) muscle_group_id,m.papel,m.prioridade,m.nivel_ativacao FROM variacao_grupos_musculares m JOIN variacoes_exercicios v ON v.id=m.variacao_id WHERE v.proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateVariationAccessories",rows("SELECT BIN_TO_UUID(a.variacao_id) variation_id,BIN_TO_UUID(a.equipamento_id) equipment_id FROM variacao_equipamentos_auxiliares a JOIN variacoes_exercicios v ON v.id=a.variacao_id WHERE v.proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateVariationMedia",rows("SELECT BIN_TO_UUID(m.id) id,BIN_TO_UUID(m.variacao_id) variation_id,m.tipo,m.provedor_armazenamento,m.chave_arquivo,m.chave_preview,m.formato,m.mime_type,m.duracao_segundos,m.principal,m.status,m.ordem,m.criado_em FROM midias_variacao m JOIN variacoes_exercicios v ON v.id=m.variacao_id WHERE v.proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateFoods",rows("SELECT BIN_TO_UUID(id) id,nome,marca,categoria,preparacao,base_medida,densidade_g_ml,status,criado_em,atualizado_em,excluido_em FROM alimentos WHERE proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateFoodNutrients",rows("SELECT BIN_TO_UUID(an.alimento_id) food_id,BIN_TO_UUID(an.nutriente_id) nutrient_id,an.quantidade_por_100 FROM alimento_nutrientes an JOIN alimentos a ON a.id=an.alimento_id WHERE a.proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("privateFoodPortions",rows("SELECT BIN_TO_UUID(p.id) id,BIN_TO_UUID(p.alimento_id) food_id,p.nome,p.quantidade_referencia,p.unidade_referencia,p.equivalente_gramas,p.equivalente_ml,p.padrao FROM porcoes_alimentos p JOIN alimentos a ON a.id=p.alimento_id WHERE a.proprietario_usuario_id=UUID_TO_BIN(:u)",u));
  data.put("meals",rows("SELECT BIN_TO_UUID(id) id,nome,tipo,consumida_em,fuso_horario_snapshot,observacoes,criado_em,atualizado_em,excluido_em FROM refeicoes WHERE usuario_id=UUID_TO_BIN(:u)",u));
  data.put("mealItems",rows("SELECT BIN_TO_UUID(i.id) id,BIN_TO_UUID(i.refeicao_id) meal_id,BIN_TO_UUID(i.alimento_id) food_id,i.nome_alimento_snapshot,i.marca_snapshot,i.quantidade_informada,i.unidade_informada,i.gramas_consumidas,i.mililitros_consumidos,i.calorias_kcal_snapshot,i.proteinas_g_snapshot,i.carboidratos_g_snapshot,i.gorduras_g_snapshot,i.fibras_g_snapshot,i.sodio_mg_snapshot,i.outros_nutrientes_snapshot,i.nutrientes_ausentes_snapshot,i.fonte_nome_snapshot,i.fonte_versao_snapshot,i.referencia_nutricional_snapshot FROM itens_refeicao i JOIN refeicoes r ON r.id=i.refeicao_id WHERE r.usuario_id=UUID_TO_BIN(:u)",u));
  data.put("nutritionGoals",rows("SELECT BIN_TO_UUID(id) id,calorias_kcal,proteinas_g,carboidratos_g,gorduras_g,fibras_g,origem,vigencia_inicio,vigencia_fim,observacoes,criado_em FROM metas_nutricionais WHERE usuario_id=UUID_TO_BIN(:u)",u));
  return data;
 }
 private List<Map<String,Object>> rows(String sql,UUID u){return jdbc.queryForList(sql,Map.of("u",u.toString()));}
 public String passwordHash(UUID u){
  List<String> rows=jdbc.query("""
   SELECT senha_hash FROM usuarios
   WHERE id=UUID_TO_BIN(:u) AND status='ATIVO' AND email_verificado_em IS NOT NULL
   """,Map.of("u",u.toString()),(rs,n)->rs.getString(1));
  return rows.stream().findFirst().orElse(null);
 }
 @Transactional public boolean delete(UUID u){
  if(!lockActiveUser(u))return false;
  jdbc.update("INSERT INTO solicitacoes_exclusao_conta(id,usuario_id,status) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),'SOLICITADA')",
   new MapSqlParameterSource().addValue("id",UUID.randomUUID().toString()).addValue("u",u.toString()));
  jdbc.update("UPDATE solicitacoes_exclusao_conta SET status='CONCLUIDA',concluida_em=CURRENT_TIMESTAMP(6) WHERE usuario_id=UUID_TO_BIN(:u) AND status='SOLICITADA'",
   Map.of("u",u.toString()));
  jdbc.update("DELETE FROM sessoes_treino WHERE usuario_id=UUID_TO_BIN(:u)",Map.of("u",u.toString()));
  jdbc.update("DELETE FROM fichas_treino WHERE usuario_id=UUID_TO_BIN(:u)",Map.of("u",u.toString()));
  jdbc.update("DELETE FROM variacoes_exercicios WHERE proprietario_usuario_id=UUID_TO_BIN(:u) OR exercicio_id IN (SELECT id FROM exercicios WHERE proprietario_usuario_id=UUID_TO_BIN(:u))",
   Map.of("u",u.toString()));
  jdbc.update("DELETE FROM exercicios WHERE proprietario_usuario_id=UUID_TO_BIN(:u)",Map.of("u",u.toString()));
  return jdbc.update("DELETE FROM usuarios WHERE id=UUID_TO_BIN(:u) AND status='ATIVO'",
   Map.of("u",u.toString()))==1;
 }
 private boolean lockActiveUser(UUID userId){
  return !jdbc.query("""
   SELECT 1 FROM usuarios
   WHERE id=UUID_TO_BIN(:u) AND status='ATIVO' AND email_verificado_em IS NOT NULL
   FOR UPDATE
   """,Map.of("u",userId.toString()),(rs,n)->rs.getInt(1)).isEmpty();
 }
}
