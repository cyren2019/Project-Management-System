package com.company.pms.project.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.OffsetDateTime;
import lombok.Data;

/** 项目转让申请：负责人发起，目标用户确认后正式转移。 */
@Data
@TableName("project_transfer_requests")
public class ProjectTransferRequest {

    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELED = "CANCELED";

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long projectId;
    private Long fromUserId;
    private Long toUserId;
    private String status;
    private String message;
    private OffsetDateTime resolvedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
