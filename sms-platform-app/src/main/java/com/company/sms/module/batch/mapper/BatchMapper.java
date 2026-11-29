package com.company.sms.module.batch.mapper;

import com.company.sms.module.batch.model.SmsBatch;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface BatchMapper {

    String COLUMNS = "id, batch_id, request_id, app_id, template_id, type, total_count, " +
        "accepted_count, rejected_count, status, create_time, finished_at";

    @Select("SELECT " + COLUMNS + " FROM sms_batch WHERE app_id=#{appId} AND request_id=#{requestId}")
    @Results(id = "batchResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "batch_id", property = "batchId"),
        @Result(column = "request_id", property = "requestId"),
        @Result(column = "app_id", property = "appId"),
        @Result(column = "template_id", property = "templateId"),
        @Result(column = "type", property = "type"),
        @Result(column = "total_count", property = "totalCount"),
        @Result(column = "accepted_count", property = "acceptedCount"),
        @Result(column = "rejected_count", property = "rejectedCount"),
        @Result(column = "status", property = "status"),
        @Result(column = "create_time", property = "createTime"),
        @Result(column = "finished_at", property = "finishedAt")
    })
    SmsBatch findByRequest(@Param("appId") long appId, @Param("requestId") String requestId);

    @Insert("INSERT INTO sms_batch(batch_id, request_id, app_id, template_id, type, total_count, " +
            "accepted_count, rejected_count, status) VALUES(#{batchId}, #{requestId}, #{appId}, " +
            "#{templateId}, #{type}, #{totalCount}, #{acceptedCount}, #{rejectedCount}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsBatch batch);

    @Select("SELECT " + COLUMNS + " FROM sms_batch WHERE batch_id=#{batchId}")
    @ResultMap("batchResult")
    SmsBatch findByBatchId(@Param("batchId") String batchId);

    @Select("SELECT " + COLUMNS + " FROM sms_batch WHERE status IN ('RUNNING','WAITING') ORDER BY id LIMIT 50")
    @ResultMap("batchResult")
    List<SmsBatch> activeBatches();

    @Update("UPDATE sms_batch SET status='FINISHED', finished_at=NOW(), update_time=NOW() WHERE id=#{id}")
    int finish(@Param("id") long id);

    @Update("UPDATE sms_batch SET accepted_count=#{accepted}, rejected_count=#{rejected}, " +
            "update_time=NOW() WHERE id=#{id}")
    int updateCounts(@Param("id") long id, @Param("accepted") int accepted, @Param("rejected") int rejected);

    @Update("UPDATE sms_batch SET status='RUNNING', update_time=NOW() " +
            "WHERE id=#{id} AND status='WAITING'")
    int start(@Param("id") long id);
}
