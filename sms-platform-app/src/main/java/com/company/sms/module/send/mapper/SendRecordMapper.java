package com.company.sms.module.send.mapper;

import com.company.sms.module.send.model.SendStatusTotals;
import com.company.sms.module.send.model.SmsSendRecord;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SendRecordMapper {

    String COLUMNS = "id, message_id, request_id, app_id, batch_id, template_id, type, phone_enc, "
        + "phone_mask, phone_hash, params, channel_id, provider_msg_id, status, segment_count, "
        + "error_code, error_msg, retry_count, request_ip, callback_status, callback_retries, "
        + "callback_next_at, create_time, accepted_at, callback_at";

    @Insert("INSERT INTO sms_send_record(message_id, request_id, app_id, batch_id, template_id, type, " +
            "phone_enc, phone_mask, phone_hash, params, status, request_ip, callback_status) VALUES(" +
            "#{messageId}, #{requestId}, #{appId}, #{batchId}, #{templateId}, #{type}, #{phoneEnc}, " +
            "#{phoneMask}, #{phoneHash}, #{params}, #{status}, #{requestIp}, 'PENDING')")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsSendRecord record);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE app_id=#{appId} AND request_id=#{requestId}")
    @Results(id = "sendRecordResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "message_id", property = "messageId"),
        @Result(column = "request_id", property = "requestId"),
        @Result(column = "app_id", property = "appId"),
        @Result(column = "batch_id", property = "batchId"),
        @Result(column = "template_id", property = "templateId"),
        @Result(column = "type", property = "type"),
        @Result(column = "phone_enc", property = "phoneEnc"),
        @Result(column = "phone_mask", property = "phoneMask"),
        @Result(column = "phone_hash", property = "phoneHash"),
        @Result(column = "params", property = "params"),
        @Result(column = "channel_id", property = "channelId"),
        @Result(column = "provider_msg_id", property = "providerMsgId"),
        @Result(column = "status", property = "status"),
        @Result(column = "segment_count", property = "segmentCount"),
        @Result(column = "error_code", property = "errorCode"),
        @Result(column = "error_msg", property = "errorMsg"),
        @Result(column = "retry_count", property = "retryCount"),
        @Result(column = "request_ip", property = "requestIp"),
        @Result(column = "callback_status", property = "callbackStatus"),
        @Result(column = "callback_retries", property = "callbackRetries"),
        @Result(column = "callback_next_at", property = "callbackNextAt"),
        @Result(column = "create_time", property = "createTime"),
        @Result(column = "accepted_at", property = "acceptedAt"),
        @Result(column = "callback_at", property = "callbackAt")
    })
    SmsSendRecord findByRequest(@Param("appId") long appId, @Param("requestId") String requestId);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE app_id=#{appId} AND message_id=#{messageId}")
    @ResultMap("sendRecordResult")
    SmsSendRecord findByMessageId(@Param("appId") long appId, @Param("messageId") String messageId);

    @Update("UPDATE sms_send_record SET status='ACCEPTED', channel_id=#{channelId}, " +
            "provider_msg_id=#{providerMsgId}, accepted_at=NOW(), update_time=NOW() WHERE id=#{id}")
    int markAccepted(@Param("id") long id, @Param("channelId") long channelId,
                     @Param("providerMsgId") String providerMsgId);

    @Update("UPDATE sms_send_record SET status='FAILED', error_code=#{errorCode}, " +
            "error_msg=#{errorMsg}, callback_status='PENDING', callback_next_at=NOW(), " +
            "update_time=NOW() WHERE id=#{id}")
    int markFailed(@Param("id") long id, @Param("errorCode") String errorCode,
                   @Param("errorMsg") String errorMsg);

    @Update("UPDATE sms_send_record SET status=#{status}, error_code=#{errorCode}, error_msg=#{errorMsg}, " +
            "callback_status='PENDING', callback_next_at=NOW(), update_time=NOW() WHERE id=#{id}")
    int markTerminal(@Param("id") long id, @Param("status") String status,
                     @Param("errorCode") String errorCode, @Param("errorMsg") String errorMsg);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE status IN ('ACCEPTED','PENDING') " +
            "AND channel_id IS NOT NULL AND provider_msg_id IS NOT NULL " +
            "AND create_time < #{olderThan} ORDER BY id LIMIT #{limit}")
    @ResultMap("sendRecordResult")
    List<SmsSendRecord> reconcileCandidates(@Param("olderThan") LocalDateTime olderThan,
                                            @Param("limit") int limit);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE callback_status='PENDING' " +
            "AND callback_next_at IS NOT NULL AND callback_next_at <= NOW() " +
            "AND batch_id IS NULL ORDER BY id LIMIT #{limit}")
    @ResultMap("sendRecordResult")
    List<SmsSendRecord> dueCallbacks(@Param("limit") int limit);

    @Update("UPDATE sms_send_record SET callback_status=#{status}, callback_retries=#{retries}, " +
            "callback_next_at=#{nextAt}, callback_at=#{calledAt}, update_time=NOW() WHERE id=#{id}")
    int updateCallback(@Param("id") long id, @Param("status") String status,
                       @Param("retries") int retries, @Param("nextAt") LocalDateTime nextAt,
                       @Param("calledAt") LocalDateTime calledAt);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE batch_id=#{batchId} AND status='PENDING' " +
            "ORDER BY id LIMIT #{limit}")
    @ResultMap("sendRecordResult")
    List<SmsSendRecord> batchPending(@Param("batchId") String batchId, @Param("limit") int limit);

    @Update("UPDATE sms_send_record SET status='SENDING', update_time=NOW() " +
            "WHERE id=#{id} AND status='PENDING'")
    int claim(@Param("id") long id);

    @Update("UPDATE sms_send_record SET status='PENDING', update_time=NOW() WHERE id=#{id}")
    int unclaim(@Param("id") long id);

    @Delete("DELETE FROM sms_send_record WHERE create_time < #{cutoff} ORDER BY id LIMIT #{limit}")
    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    @Select({"<script>",
        "SELECT " + COLUMNS + " FROM sms_send_record",
        "<where>",
        "<if test='appId != null'> AND app_id = #{appId}</if>",
        "<if test='status != null and status != \"\"'> AND status = #{status}</if>",
        "<if test='from != null'> AND create_time &gt;= #{from}</if>",
        "<if test='to != null'> AND create_time &lt; #{to}</if>",
        "</where>",
        "ORDER BY id DESC LIMIT #{offset}, #{size}",
        "</script>"})
    @ResultMap("sendRecordResult")
    List<SmsSendRecord> search(@Param("appId") Long appId, @Param("status") String status,
                               @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                               @Param("offset") int offset, @Param("size") int size);

    @Select({"<script>",
        "SELECT COUNT(*) FROM sms_send_record",
        "<where>",
        "<if test='appId != null'> AND app_id = #{appId}</if>",
        "<if test='status != null and status != \"\"'> AND status = #{status}</if>",
        "<if test='from != null'> AND create_time &gt;= #{from}</if>",
        "<if test='to != null'> AND create_time &lt; #{to}</if>",
        "</where>",
        "</script>"})
    long countSearch(@Param("appId") Long appId, @Param("status") String status,
                     @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT " + COLUMNS + " FROM sms_send_record WHERE batch_id=#{batchId} " +
            "ORDER BY id LIMIT #{offset}, #{size}")
    @ResultMap("sendRecordResult")
    List<SmsSendRecord> pageByBatch(@Param("batchId") String batchId,
                                    @Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM sms_send_record WHERE batch_id=#{batchId} " +
            "AND status IN ('PENDING','SENDING')")
    int countPendingByBatch(@Param("batchId") String batchId);

    @Select("SELECT COALESCE(SUM(status='SUCCESS'),0) AS success, " +
            "COALESCE(SUM(status='FAILED'),0) AS failed, " +
            "COALESCE(SUM(status='EXPIRED'),0) AS expired " +
            "FROM sms_send_record WHERE batch_id=#{batchId}")
    @Results(id = "statusTotalsResult", value = {
        @Result(column = "success", property = "success"),
        @Result(column = "failed", property = "failed"),
        @Result(column = "expired", property = "expired")
    })
    SendStatusTotals statusTotals(@Param("batchId") String batchId);
}
