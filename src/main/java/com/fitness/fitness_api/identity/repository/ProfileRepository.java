package com.fitness.fitness_api.identity.repository;
import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
public class ProfileRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public ProfileRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 public ProfileRow profile(UUID u){
  List<ProfileRow> rows=jdbc.query("""
   SELECT BIN_TO_UUID(u.id) id,u.nome_completo,u.email,u.fuso_horario,p.data_nascimento,p.altura_cm,p.nivel_atividade,
   (SELECT peso_kg FROM medidas_corporais m WHERE m.usuario_id=u.id AND m.peso_kg IS NOT NULL ORDER BY medido_em DESC LIMIT 1) latest_weight
   FROM usuarios u LEFT JOIN perfis p ON p.usuario_id=u.id WHERE u.id=UUID_TO_BIN(:u) AND u.status='ATIVO'
   """,Map.of("u",u.toString()),(rs,n)->new ProfileRow(UUID.fromString(rs.getString("id")),rs.getString("nome_completo"),
   rs.getString("email"),rs.getDate("data_nascimento")==null?null:rs.getDate("data_nascimento").toLocalDate(),
   rs.getBigDecimal("altura_cm"),rs.getString("nivel_atividade"),rs.getString("fuso_horario"),rs.getBigDecimal("latest_weight")));
  return rows.stream().findFirst().orElse(null);
 }
 @Transactional public boolean update(UUID u,ProfileUpdateRequest r){
  if(!lockActiveUser(u))return false;
  jdbc.update("""
   INSERT INTO perfis(usuario_id,data_nascimento,altura_cm,nivel_atividade)
   VALUES(UUID_TO_BIN(:u),:birth,:height,:activity)
   ON DUPLICATE KEY UPDATE data_nascimento=VALUES(data_nascimento),altura_cm=VALUES(altura_cm),nivel_atividade=VALUES(nivel_atividade)
   """,new MapSqlParameterSource().addValue("u",u.toString()).addValue("birth",r.dateOfBirth())
    .addValue("height",r.heightCm()).addValue("activity",r.activityLevel()));
  jdbc.update("UPDATE usuarios SET fuso_horario=:zone WHERE id=UUID_TO_BIN(:u) AND status='ATIVO'",
   new MapSqlParameterSource().addValue("zone",r.timeZone()).addValue("u",u.toString()));
  return true;
 }
 @Transactional public UUID addMeasure(UUID u,MeasureRequest r){
  if(!lockActiveUser(u))return null;
  UUID id=UUID.randomUUID();
  jdbc.update("""
   INSERT INTO medidas_corporais(id,usuario_id,medido_em,peso_kg,percentual_gordura,cintura_cm,quadril_cm,braco_cm,coxa_cm,observacoes)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:at,:weight,:fat,:waist,:hip,:arm,:thigh,:notes)
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("at",Timestamp.from(r.measuredAt()))
   .addValue("weight",r.weightKg()).addValue("fat",r.bodyFatPercent()).addValue("waist",r.waistCm()).addValue("hip",r.hipCm())
   .addValue("arm",r.armCm()).addValue("thigh",r.thighCm()).addValue("notes",r.notes()));
  return id;
 }
 public List<Measure> measures(UUID u,int limit,int offset){
  return jdbc.query("""
   SELECT BIN_TO_UUID(id) id,medido_em,peso_kg,percentual_gordura,cintura_cm,quadril_cm,braco_cm,coxa_cm,observacoes
   FROM medidas_corporais WHERE usuario_id=UUID_TO_BIN(:u) ORDER BY medido_em DESC LIMIT :limit OFFSET :offset
   """,new MapSqlParameterSource().addValue("u",u.toString()).addValue("limit",limit).addValue("offset",offset),
   (rs,n)->new Measure(UUID.fromString(rs.getString("id")),rs.getTimestamp("medido_em").toInstant(),rs.getBigDecimal("peso_kg"),
    rs.getBigDecimal("percentual_gordura"),rs.getBigDecimal("cintura_cm"),rs.getBigDecimal("quadril_cm"),
    rs.getBigDecimal("braco_cm"),rs.getBigDecimal("coxa_cm"),rs.getString("observacoes")));
 }
 public long measureCount(UUID u){return jdbc.queryForObject("SELECT COUNT(*) FROM medidas_corporais WHERE usuario_id=UUID_TO_BIN(:u)",Map.of("u",u.toString()),Long.class);}
 @Transactional public UUID addObjective(UUID u,ObjectiveRequest r){
  if(!lockActiveUser(u))return null;
  UUID id=UUID.randomUUID();
  jdbc.update("INSERT INTO objetivos_usuario(id,usuario_id,categoria,tipo_objetivo,descricao,inicio_em,fim_em,status) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:category,:type,:description,:start,:end,'ATIVO')",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("category",r.category())
    .addValue("type",r.type().trim()).addValue("description",r.description()).addValue("start",r.startsOn()).addValue("end",r.endsOn()));
  return id;
 }
 public List<Objective> objectives(UUID u){return jdbc.query("""
  SELECT BIN_TO_UUID(id) id,categoria,tipo_objetivo,descricao,inicio_em,fim_em,status FROM objetivos_usuario WHERE usuario_id=UUID_TO_BIN(:u) ORDER BY inicio_em DESC
  """,Map.of("u",u.toString()),(rs,n)->new Objective(UUID.fromString(rs.getString("id")),rs.getString("categoria"),rs.getString("tipo_objetivo"),rs.getString("descricao"),rs.getDate("inicio_em").toLocalDate(),rs.getDate("fim_em")==null?null:rs.getDate("fim_em").toLocalDate(),rs.getString("status")));}
 @Transactional public boolean objectiveStatus(UUID u,UUID id,String status){
  if(!lockActiveUser(u))return false;
  return jdbc.update("UPDATE objetivos_usuario SET status=:status WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u)",
  new MapSqlParameterSource().addValue("status",status).addValue("id",id.toString()).addValue("u",u.toString()))==1;}
 @Transactional public UUID addRestriction(UUID u,RestrictionRequest r){
  if(!lockActiveUser(u))return null;
  UUID id=UUID.randomUUID();jdbc.update("INSERT INTO restricoes_alimentares(id,usuario_id,tipo,descricao,observacoes) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:type,:description,:notes)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("type",r.type()).addValue("description",r.description().trim()).addValue("notes",r.notes()));return id;
 }
 public List<Restriction> restrictions(UUID u){return jdbc.query("SELECT BIN_TO_UUID(id) id,tipo,descricao,observacoes,declarada_em FROM restricoes_alimentares WHERE usuario_id=UUID_TO_BIN(:u) ORDER BY declarada_em DESC",
  Map.of("u",u.toString()),(rs,n)->new Restriction(UUID.fromString(rs.getString("id")),rs.getString("tipo"),rs.getString("descricao"),rs.getString("observacoes"),rs.getTimestamp("declarada_em").toInstant()));}
 @Transactional public boolean deleteRestriction(UUID u,UUID id){
  if(!lockActiveUser(u))return false;
  return jdbc.update("DELETE FROM restricoes_alimentares WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u)",
  new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()))==1;}
 @Transactional public UUID recordConsent(UUID u,ConsentRequest r){
  if(!lockActiveUser(u))return null;
  UUID id=UUID.randomUUID();jdbc.update("""
   INSERT INTO consentimentos_usuario(id,usuario_id,tipo_consentimento,versao_termo,finalidade,aceito,aceito_em,revogado_em,origem)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:type,:version,:purpose,:accepted,IF(:accepted=TRUE,CURRENT_TIMESTAMP(6),NULL),IF(:accepted=FALSE,CURRENT_TIMESTAMP(6),NULL),:source)
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("type",r.type())
   .addValue("version",r.termsVersion()).addValue("purpose",r.purpose()).addValue("accepted",r.accepted())
   .addValue("source",r.source()==null?"APLICATIVO":r.source()));return id;
 }
 public List<Consent> consents(UUID u){return jdbc.query("""
  SELECT BIN_TO_UUID(id) id,tipo_consentimento,versao_termo,finalidade,aceito,aceito_em,revogado_em,origem
  FROM consentimentos_usuario WHERE usuario_id=UUID_TO_BIN(:u) ORDER BY criado_em DESC
  """,Map.of("u",u.toString()),(rs,n)->new Consent(UUID.fromString(rs.getString("id")),rs.getString("tipo_consentimento"),
  rs.getString("versao_termo"),rs.getString("finalidade"),rs.getBoolean("aceito"),
  rs.getTimestamp("aceito_em")==null?null:rs.getTimestamp("aceito_em").toInstant(),
  rs.getTimestamp("revogado_em")==null?null:rs.getTimestamp("revogado_em").toInstant(),rs.getString("origem")));}
 @Transactional public boolean revokeConsent(UUID u,UUID id){
  if(!lockActiveUser(u))return false;
  return jdbc.update("UPDATE consentimentos_usuario SET aceito=FALSE,revogado_em=CURRENT_TIMESTAMP(6) WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND aceito=TRUE AND revogado_em IS NULL",
  new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()))==1;}
 private boolean lockActiveUser(UUID userId){
  return !jdbc.query("""
   SELECT 1 FROM usuarios WHERE id=UUID_TO_BIN(:u) AND status='ATIVO' FOR UPDATE
   """,Map.of("u",userId.toString()),(rs,n)->rs.getInt(1)).isEmpty();
 }
 public record ProfileRow(UUID id,String name,String email,java.time.LocalDate birthDate,java.math.BigDecimal height,
  String activity,String timeZone,java.math.BigDecimal latestWeight){}
}
