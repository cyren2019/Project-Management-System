package com.company.pms.audit.mapper;

import com.company.pms.audit.dto.LogRow;
import java.time.OffsetDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/** 日志中心的统一查询（审计表 + 项目可见性）。 */
public interface AuditLogQueryMapper {

    List<LogRow> selectLogs(@Param("userId") Long userId,
                            @Param("sysAdmin") boolean sysAdmin,
                            @Param("globalAdmin") boolean globalAdmin,
                            @Param("categories") List<String> categories,
                            @Param("projectId") Long projectId,
                            @Param("actorId") Long actorId,
                            @Param("from") OffsetDateTime from,
                            @Param("to") OffsetDateTime to,
                            @Param("keyword") String keyword,
                            @Param("offset") int offset,
                            @Param("limit") int limit);

    long countLogs(@Param("userId") Long userId,
                   @Param("sysAdmin") boolean sysAdmin,
                   @Param("globalAdmin") boolean globalAdmin,
                   @Param("categories") List<String> categories,
                   @Param("projectId") Long projectId,
                   @Param("actorId") Long actorId,
                   @Param("from") OffsetDateTime from,
                   @Param("to") OffsetDateTime to,
                   @Param("keyword") String keyword);
}
