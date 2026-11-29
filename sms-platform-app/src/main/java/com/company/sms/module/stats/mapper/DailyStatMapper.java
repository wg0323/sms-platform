package com.company.sms.module.stats.mapper;

import com.company.sms.module.stats.model.SmsDailyStat;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DailyStatMapper {

    String COLUMNS = "id, stat_date, app_id, type, channel_id, total, accepted, success, failed, expired";

    @Select("SELECT app_id, type, COALESCE(channel_id,0) AS channel_id, COUNT(*) AS total, " +
            "SUM(status IN ('ACCEPTED','SUCCESS','FAILED','EXPIRED')) AS accepted, " +
            "SUM(status='SUCCESS') AS success, SUM(status='FAILED') AS failed, " +
            "SUM(status='EXPIRED') AS expired FROM sms_send_record " +
            "WHERE create_time >= #{from} AND create_time < #{to} GROUP BY app_id, type, channel_id")
    @Results(id = "dailyStatAggregateResult", value = {
        @Result(column = "app_id", property = "appId"),
        @Result(column = "type", property = "type"),
        @Result(column = "channel_id", property = "channelId"),
        @Result(column = "total", property = "total"),
        @Result(column = "accepted", property = "accepted"),
        @Result(column = "success", property = "success"),
        @Result(column = "failed", property = "failed"),
        @Result(column = "expired", property = "expired")
    })
    List<SmsDailyStat> aggregate(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Delete("DELETE FROM sms_daily_stat WHERE stat_date = #{date}")
    int deleteByDate(@Param("date") LocalDate date);

    @Insert("<script>INSERT INTO sms_daily_stat(stat_date, app_id, type, channel_id, total, accepted, " +
            "success, failed, expired) VALUES " +
            "<foreach collection='rows' item='r' separator=','>" +
            "(#{r.statDate}, #{r.appId}, #{r.type}, #{r.channelId}, #{r.total}, #{r.accepted}, " +
            "#{r.success}, #{r.failed}, #{r.expired})</foreach></script>")
    int insertBatch(@Param("rows") List<SmsDailyStat> rows);

    @Select({"<script>",
        "SELECT " + COLUMNS + " FROM sms_daily_stat WHERE stat_date BETWEEN #{from} AND #{to}",
        "<if test='appId != null'> AND app_id = #{appId}</if>",
        "ORDER BY stat_date",
        "</script>"})
    @Results(id = "dailyStatResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "stat_date", property = "statDate"),
        @Result(column = "app_id", property = "appId"),
        @Result(column = "type", property = "type"),
        @Result(column = "channel_id", property = "channelId"),
        @Result(column = "total", property = "total"),
        @Result(column = "accepted", property = "accepted"),
        @Result(column = "success", property = "success"),
        @Result(column = "failed", property = "failed"),
        @Result(column = "expired", property = "expired")
    })
    List<SmsDailyStat> range(@Param("from") LocalDate from, @Param("to") LocalDate to,
                             @Param("appId") Long appId);
}
